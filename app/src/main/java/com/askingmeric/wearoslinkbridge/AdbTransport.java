package com.askingmeric.wearoslinkbridge;

import android.content.Context;

import io.github.muntashirakon.adb.AdbConnection;
import io.github.muntashirakon.adb.AdbStream;

import java.io.ByteArrayOutputStream;
import java.io.Closeable;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/** Classic TCP ADB only. Call from worker threads; commands must be application constants. */
public final class AdbTransport implements Closeable {
    private static final int TIMEOUT_MS = 10_000;
    private static final int PUSH_TIMEOUT_MS = 120_000;
    private static final int MAX_WRITE_BYTES = 64 * 1024;
    private final Context context;
    private final AtomicBoolean closed = new AtomicBoolean();
    private final Set<Closeable> resources = ConcurrentHashMap.newKeySet();
    private final ExecutorService workers = Executors.newCachedThreadPool(r -> {
        Thread thread = new Thread(r, "wear-adb-io");
        thread.setDaemon(true);
        return thread;
    });
    private final ScheduledExecutorService deadlines = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread thread = new Thread(r, "wear-adb-deadline");
        thread.setDaemon(true);
        return thread;
    });
    private volatile AdbConnection connection;
    private boolean attempted;

    public AdbTransport(Context context) {
        this.context = context.getApplicationContext();
    }

    /** One connection attempt per instance; accept the normal ADB authorization prompt within 10s. */
    public synchronized void connect(String host, int port) throws Exception {
        if (attempted || closed.get()) throw new IOException("ADB transport already used");
        attempted = true;
        if (host == null || host.isEmpty() || port < 1 || port > 65535) {
            throw new IllegalArgumentException("Invalid ADB endpoint");
        }
        AdbIdentity identity = AdbIdentity.load(context);
        ScheduledFuture<?> deadline = deadline();
        try {
            // 3.1.1 cannot accept a Socket or bound its constructor's TCP connect. A byte relay
            // supplies a closeable, timeout-controlled real socket without modifying its protocol.
            Socket remote = track(new Socket());
            Future<?> dial = workers.submit(() -> {
                remote.connect(new InetSocketAddress(host, port), TIMEOUT_MS);
                remote.setTcpNoDelay(true);
                remote.setKeepAlive(true);
                return null;
            });
            await(dial);
            ServerSocket listener = track(new ServerSocket());
            listener.bind(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0), 1);
            listener.setSoTimeout(TIMEOUT_MS);
            Future<Socket> accepted = workers.submit(() -> track(listener.accept()));
            AdbConnection adb = new AdbConnection.Builder("127.0.0.1", listener.getLocalPort())
                    // API 28 advertises 1 MiB CNXN capacity; STLS is only a reply to peer STLS.
                    .setApi(28)
                    .setDeviceName("Wear OS Link Bridge")
                    .setPrivateKey(identity.privateKey).setCertificate(identity.certificate).build();
            connection = adb;
            if (closed.get()) {
                quietClose(adb);
                throw new SocketTimeoutException("ADB connection timed out");
            }
            Socket local = await(accepted);
            listener.close();
            resources.remove(listener);
            workers.execute(() -> relay(remote, local));
            workers.execute(() -> relay(local, remote));
            if (!adb.connect(TIMEOUT_MS, TimeUnit.MILLISECONDS, false)) {
                throw new SocketTimeoutException("ADB authorization timed out; accept the target prompt and retry");
            }
            if (closed.get()) throw new SocketTimeoutException("ADB connection timed out");
        } catch (Exception e) {
            close();
            throw e;
        } finally {
            deadline.cancel(false);
        }
    }

    /** Opening is bounded; returned long-lived tunnels are owned and closed by their caller. */
    public Duplex open(String service) throws Exception {
        if (service == null || service.indexOf('\0') >= 0 || service.length() > 4096) {
            throw new IllegalArgumentException("Invalid ADB service");
        }
        AdbConnection adb = connection;
        if (closed.get() || adb == null) throw new IOException("ADB is not connected");
        ScheduledFuture<?> deadline = deadline();
        try {
            int maxWriteBytes = Math.min(MAX_WRITE_BYTES, adb.getMaxData());
            // libadb's local stream ID allocation is not atomic.
            AdbStream stream;
            synchronized (adb) {
                stream = adb.open(service);
            }
            Duplex duplex = track(new Duplex(stream, maxWriteBytes));
            if (closed.get()) throw new SocketTimeoutException("ADB open timed out");
            return duplex;
        } catch (Exception e) {
            closeIfDisconnected();
            throw e;
        } finally {
            deadline.cancel(false);
        }
    }

    /** Uses shell v2 for stdin EOF and reliable exit status; stdout and stderr share the output cap. */
    public byte[] shell(String fixedCommand, byte[] stdin, int maxOutputBytes) throws Exception {
        if (fixedCommand == null || fixedCommand.indexOf('\0') >= 0 || maxOutputBytes < 0) {
            throw new IllegalArgumentException("Invalid shell request");
        }
        ScheduledFuture<?> deadline = deadline();
        Future<?> writer = null;
        try (Duplex duplex = open("shell,v2,raw:" + fixedCommand)) {
            writer = workers.submit(() -> {
                byte[] frame = new byte[5 + (stdin == null ? 0
                        : Math.min(stdin.length, duplex.maxWriteBytes - 5))];
                if (stdin != null) {
                    for (int offset = 0; offset < stdin.length;) {
                        int count = Math.min(frame.length - 5, stdin.length - offset);
                        System.arraycopy(stdin, offset, frame, 5, count);
                        shellFrame(duplex.out, 0, frame, count);
                        offset += count;
                    }
                }
                try { shellFrame(duplex.out, 4, frame, 0); } // CLOSE_STDIN, not ADB CLSE
                catch (IOException failure) {
                    // A command can exit before this control frame is sent. The reader
                    // must still validate its exit frame/status; stdin data errors above propagate.
                    if (!duplex.stream.isClosed()) throw failure;
                }
                return null;
            });
            ByteArrayOutputStream result = new ByteArrayOutputStream(Math.min(maxOutputBytes, 8192));
            DataInputStream in = new DataInputStream(duplex.in);
            byte[] buffer = new byte[4096];
            while (true) {
                int id = in.readUnsignedByte();
                int length = readLe(in);
                if (length < 0) throw new IOException("Invalid shell frame size");
                if (id == 3) {
                    if (length != 1) throw new IOException("Invalid shell exit frame");
                    int status = in.readUnsignedByte();
                    await(writer);
                    if (status != 0) throw new IOException("ADB shell exited with status " + status);
                    if (closed.get()) throw new SocketTimeoutException("ADB shell timed out");
                    return result.toByteArray();
                }
                if (id != 1 && id != 2) throw new IOException("Unexpected shell frame");
                if (length > maxOutputBytes - result.size()) throw new IOException("ADB shell output limit exceeded");
                while (length > 0) {
                    int count = Math.min(length, buffer.length);
                    in.readFully(buffer, 0, count);
                    result.write(buffer, 0, count);
                    length -= count;
                }
            }
        } catch (Exception e) {
            closeIfDisconnected();
            throw e;
        } finally {
            if (writer != null) writer.cancel(true);
            deadline.cancel(false);
        }
    }

    /** Upload a private regular file. Caller retains ownership of bytes. */
    public void push(InputStream bytes, String fixedAbsolutePath) throws Exception {
        push(bytes, fixedAbsolutePath, 0600);
    }

    /** Permissions only (e.g. 0700 for executables); regular-file type is supplied by sync SEND. */
    public void push(InputStream bytes, String fixedAbsolutePath, int permissions) throws Exception {
        await(workers.submit(() -> {
            pushInternal(bytes, fixedAbsolutePath, permissions);
            return null;
        }), PUSH_TIMEOUT_MS);
    }

    private void pushInternal(InputStream bytes, String fixedAbsolutePath, int permissions) throws Exception {
        if (bytes == null || fixedAbsolutePath == null || !fixedAbsolutePath.startsWith("/")
                || fixedAbsolutePath.indexOf('\0') >= 0 || fixedAbsolutePath.indexOf(',') >= 0
                || (permissions & ~0777) != 0) throw new IllegalArgumentException("Invalid sync destination");
        byte[] destination = (fixedAbsolutePath + "," + (0100000 | permissions)).getBytes(StandardCharsets.UTF_8);
        if (destination.length > 1024) throw new IllegalArgumentException("Sync destination too long");
        ScheduledFuture<?> deadline = deadline(PUSH_TIMEOUT_MS);
        try (Duplex duplex = open("sync:")) {
            byte[] sendFrame = new byte[8 + destination.length];
            System.arraycopy(destination, 0, sendFrame, 8, destination.length);
            syncFrame(duplex.out, "SEND", sendFrame, destination.length, destination.length);
            // Reserve the sync header so every DATA frame fits in one negotiated ADB WRTE.
            byte[] buffer = new byte[duplex.maxWriteBytes];
            int count;
            while ((count = bytes.read(buffer, 8, buffer.length - 8)) != -1) {
                if (closed.get()) throw new SocketTimeoutException("ADB push timed out");
                if (count == 0) continue;
                syncFrame(duplex.out, "DATA", buffer, count, count);
            }
            syncFrame(duplex.out, "DONE", buffer, (int) (System.currentTimeMillis() / 1000), 0);
            DataInputStream in = new DataInputStream(duplex.in);
            byte[] status = new byte[4];
            in.readFully(status);
            String tag = new String(status, StandardCharsets.US_ASCII);
            int length = readLe(in);
            if (tag.equals("OKAY") && length == 0) return;
            if (tag.equals("FAIL") && length >= 0 && length <= 65536) {
                // Consume bounded failure text, but do not expose target paths/secrets in diagnostics.
                while (length > 0) {
                    int n = Math.min(length, buffer.length);
                    in.readFully(buffer, 0, n);
                    length -= n;
                }
                throw new IOException("ADB sync rejected upload");
            }
            throw new IOException("Invalid ADB sync response");
        } catch (Exception e) {
            closeIfDisconnected();
            throw e;
        } finally {
            deadline.cancel(false);
        }
    }

    public final class Duplex implements Closeable {
        public final InputStream in;
        public final OutputStream out;
        private final AdbStream stream;
        private final int maxWriteBytes;
        private final AtomicBoolean done = new AtomicBoolean();
        private Duplex(AdbStream stream, int maxWriteBytes) throws IOException {
            this.stream = stream;
            this.maxWriteBytes = maxWriteBytes;
            in = new AdbStreamInput(stream);
            OutputStream raw = stream.openOutputStream();
            out = new OutputStream() {
                @Override public void write(int value) throws IOException { raw.write(value); }
                @Override public void write(byte[] data, int offset, int length) throws IOException {
                    if (offset < 0 || length < 0 || offset > data.length - length) {
                        throw new IndexOutOfBoundsException();
                    }
                    while (length > 0) {
                        // libadb waits for READY once per call, not once per internal split.
                        int count = Math.min(length, maxWriteBytes);
                        raw.write(data, offset, count);
                        offset += count;
                        length -= count;
                    }
                }
                @Override public void flush() throws IOException { raw.flush(); }
                @Override public void close() { Duplex.this.close(); }
            };
        }
        @Override public void close() {
            if (!done.compareAndSet(false, true)) return;
            resources.remove(this);
            // Socket close must not wait behind a blocked libadb sendPacket lock.
            if (!closed.get()) {
                try {
                    workers.execute(() -> quietClose(stream));
                } catch (java.util.concurrent.RejectedExecutionException ignored) {
                    // Concurrent transport close already shut down the physical sockets.
                }
            }
        }
    }

    private void closeIfDisconnected() {
        AdbConnection adb = connection;
        if (adb != null && !adb.isConnectionEstablished()) close();
    }

    private <T extends Closeable> T track(T resource) throws IOException {
        resources.add(resource);
        if (closed.get()) {
            resources.remove(resource);
            quietClose(resource);
            throw new IOException("ADB transport closed");
        }
        return resource;
    }

    private ScheduledFuture<?> deadline() throws IOException {
        return deadline(TIMEOUT_MS);
    }

    private ScheduledFuture<?> deadline(int timeoutMs) throws IOException {
        if (closed.get()) throw new IOException("ADB transport closed");
        return deadlines.schedule(this::close, timeoutMs, TimeUnit.MILLISECONDS);
    }

    private void relay(Socket source, Socket destination) {
        try {
            byte[] buffer = new byte[8192];
            InputStream in = source.getInputStream();
            OutputStream out = destination.getOutputStream();
            int count;
            while ((count = in.read(buffer)) != -1) out.write(buffer, 0, count);
        } catch (IOException ignored) {
            // The caller sees the original operation failure; no endpoint or payload logging.
        } finally {
            close();
        }
    }

    @Override public void close() {
        if (!closed.compareAndSet(false, true)) return;
        // Close physical sockets first: this unblocks library reads AND writes before its join.
        for (Closeable resource : resources) if (resource instanceof Socket || resource instanceof ServerSocket) quietClose(resource);
        for (Closeable resource : resources) if (!(resource instanceof Socket) && !(resource instanceof ServerSocket)) quietClose(resource);
        resources.clear();
        AdbConnection adb = connection;
        if (adb != null) {
            Thread cleanup = new Thread(() -> quietClose(adb), "wear-adb-close");
            cleanup.setDaemon(true);
            cleanup.start();
        }
        deadlines.shutdownNow();
        workers.shutdownNow();
    }

    private <T> T await(Future<T> future) throws Exception {
        return await(future, TIMEOUT_MS);
    }

    private <T> T await(Future<T> future, int timeoutMs) throws Exception {
        try {
            return future.get(timeoutMs, TimeUnit.MILLISECONDS);
        } catch (ExecutionException e) {
            Throwable cause = e.getCause();
            if (cause instanceof Exception) throw (Exception) cause;
            throw new IOException("ADB worker failed", cause);
        } catch (java.util.concurrent.TimeoutException e) {
            close();
            throw new SocketTimeoutException("ADB operation timed out");
        } catch (InterruptedException e) {
            close();
            Thread.currentThread().interrupt();
            throw e;
        }
    }

    private static void shellFrame(OutputStream out, int id, byte[] frame, int length) throws IOException {
        frame[0] = (byte) id;
        writeLe(frame, 1, length);
        out.write(frame, 0, 5 + length);
        out.flush();
    }

    private static void syncFrame(OutputStream out, String id, byte[] frame, int value, int length) throws IOException {
        for (int i = 0; i < 4; i++) frame[i] = (byte) id.charAt(i);
        writeLe(frame, 4, value);
        out.write(frame, 0, 8 + length);
        out.flush();
    }

    private static int readLe(DataInputStream in) throws IOException {
        return Integer.reverseBytes(in.readInt());
    }

    private static void writeLe(byte[] data, int offset, int value) {
        data[offset] = (byte) value;
        data[offset + 1] = (byte) (value >>> 8);
        data[offset + 2] = (byte) (value >>> 16);
        data[offset + 3] = (byte) (value >>> 24);
    }

    private static void quietClose(Closeable resource) {
        try { resource.close(); } catch (IOException ignored) { }
    }
}

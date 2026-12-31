package com.askingmeric.wearoslinkbridge;

import android.util.Base64;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/** Context-free app_process socket broker; authenticated hooks run in GMS and WhatsApp. */
public final class RootTarget {
    public static final int PORT = 39194;
    private static final String REQUEST = "/crscv3PairingRequest";
    private static final String RESPONSE = "/crscv3PairingResponse";
    private static final int TIMEOUT_SECONDS = 10;
    private final String token;
    private final CountDownLatch closed = new CountDownLatch(1);
    private final AtomicBoolean stopped = new AtomicBoolean();
    private final AtomicInteger sequence = new AtomicInteger();
    private final ThreadPoolExecutor clients = new ThreadPoolExecutor(4, 4, 0, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(4));
    private final ThreadPoolExecutor deliveries = new ThreadPoolExecutor(1, 1, 0, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(16));
    private final ScheduledExecutorService deadlines = Executors.newSingleThreadScheduledExecutor();
    private final Map<Integer, ReturnDelivery> returns = new ConcurrentHashMap<>();
    private final Map<Integer, CompletableFuture<Boolean>> configurations = new ConcurrentHashMap<>();
    private final Map<Integer, CompletableFuture<JSONObject>> incoming = new ConcurrentHashMap<>();
    private final java.util.Set<Socket> sockets = ConcurrentHashMap.newKeySet();
    private volatile ServerSocket server;
    private volatile Peer source;
    private volatile Peer injection;
    private volatile Peer gms;
    private volatile boolean listenerReady;
    private volatile boolean hookReady;
    private volatile String watchNode;
    private RootTarget(String token) {
        this.token = token;
    }

    public static void main(String[] args) {
        RootTarget helper = null;
        int exitCode = 1;
        try {
            if (args.length != 0) throw new IllegalArgumentException("Configuration must arrive on stdin");
            JSONObject config = new JSONObject(readConfig(System.in));
            String token = config.getString("token");
            if (!token.matches("[0-9a-f]{64}")) throw new IllegalArgumentException("Invalid session token");
            if (!"root".equals(config.optString("mode", "root"))) throw new IllegalArgumentException("ROOT helper only");
            helper = new RootTarget(token);
            RootTarget running = helper;
            Runtime.getRuntime().addShutdownHook(new Thread(running::close, "wear-root-cleanup"));
            helper.start();
            System.out.println("WearLink ROOT listening");
            System.out.flush();
            helper.closed.await();
            exitCode = 0;
        } catch (Throwable error) {
            // Never print config, message payloads, account data, or throwable messages.
            System.err.println("WearLink ROOT failed: " + error.getClass().getSimpleName());
            Throwable cause = error;
            for (int depth = 0; cause != null && depth < 4; depth++, cause = cause.getCause()) {
                System.err.println("WearLink ROOT cause: " + cause.getClass().getName());
                StackTraceElement[] frames = cause.getStackTrace();
                for (int index = 0; index < Math.min(frames.length, 8); index++) {
                    StackTraceElement frame = frames[index];
                    System.err.println("WearLink ROOT frame: " + frame.getClassName() + "."
                            + frame.getMethodName() + ":" + frame.getLineNumber());
                }
            }
        } finally {
            if (helper != null) helper.close();
        }
        System.exit(exitCode);
    }

    private static String readConfig(InputStream input) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream(128);
        int value;
        while ((value = input.read()) != -1 && value != '\n') {
            if (bytes.size() >= 1024) throw new IOException("Oversized config");
            bytes.write(value);
        }
        if (value != '\n') throw new IOException("Expected newline-terminated config");
        return bytes.toString(StandardCharsets.UTF_8.name());
    }

    private void start() throws Exception {
        server = new ServerSocket(PORT, 4, InetAddress.getByName("127.0.0.1"));
        new Thread(() -> {
            try {
                while (!stopped.get()) {
                    Socket socket = server.accept();
                    socket.setTcpNoDelay(true);
                    socket.setSoTimeout(5000);
                    sockets.add(socket);
                    try { clients.execute(() -> serve(socket)); }
                    catch (java.util.concurrent.RejectedExecutionException full) { sockets.remove(socket); closeSocket(socket); }
                }
            } catch (IOException error) {
                if (!stopped.get()) close();
            }
        }, "wear-root-accept").start();
        deadlines.schedule(() -> { if (source == null) close(); }, 60, TimeUnit.SECONDS);
    }

    private void serve(Socket socket) {
        Peer peer = null;
        String role = "";
        try {
            Wire.Frame hello = Wire.read(socket.getInputStream());
            if (hello.op != Wire.HELLO) throw new IOException("Expected HELLO");
            JSONObject auth = hello.json();
            String supplied = auth.optString("token", "");
            if (supplied.length() != 64 || !MessageDigest.isEqual(token.getBytes(StandardCharsets.US_ASCII),
                    supplied.getBytes(StandardCharsets.US_ASCII))) throw new SecurityException();
            role = auth.getString("role");
            peer = new Peer(socket);
            synchronized (this) {
                if ("source".equals(role) && source == null) source = peer;
                else if ("inject".equals(role) && injection == null) injection = peer;
                else if ("gms".equals(role) && gms == null) gms = peer;
                else throw new IOException("Role already connected or invalid");
            }
            socket.setSoTimeout(0);
            peer.send(Wire.Frame.json(Wire.STATUS, hello.id, new JSONObject().put("state", "authenticated").put("role", role)));
            publishStatus();
            while (!stopped.get()) {
                Wire.Frame frame = Wire.read(socket.getInputStream());
                if ("source".equals(role)) fromSource(peer, frame);
                else if ("gms".equals(role)) fromGms(frame);
                else fromInjection(peer, frame);
            }
        } catch (Exception error) {
            // EOF, auth failure and malformed frames all close only that peer.
        } finally {
            sockets.remove(socket);
            closeSocket(socket);
            boolean lostSource = false;
            boolean lostInjection = false;
            boolean lostGms = false;
            synchronized (this) {
                if (peer != null && source == peer) { source = null; lostSource = true; }
                if (peer != null && injection == peer) { injection = null; hookReady = false; lostInjection = true; }
                if (peer != null && gms == peer) { gms = null; listenerReady = false; lostGms = true; }
            }
            if (lostSource) close();
            else if (lostInjection) {
                for (CompletableFuture<Boolean> future : configurations.values()) future.complete(false);
                configurations.clear();
                // The injected hook already fails its callbacks on disconnect. Do
                // not send stale results into a newly authenticated hook session.
                returns.clear();
                publishStatus();
            } else if (lostGms) {
                for (CompletableFuture<JSONObject> future : incoming.values()) future.completeExceptionally(new IOException("GMS disconnected"));
                incoming.clear();
                publishStatus();
            }
        }
    }

    private void fromSource(Peer peer, Wire.Frame frame) throws Exception {
        if (frame.op == Wire.STOP) { close(); return; }
        if (frame.op == Wire.RESULT) {
            JSONObject result = frame.json();
            int status = result.getInt("status");
            int requestId = result.getInt("requestId");
            if ((status != 0 && status != 8 && status != 4000) || (status == 0 && requestId < 0)) {
                throw new IOException("Invalid source result");
            }
            ReturnDelivery pending = returns.remove(frame.id);
            if (pending != null) pending.peer.send(Wire.Frame.json(Wire.RESULT, pending.id, result));
            return;
        }
        if (frame.op != Wire.WATCH_MESSAGE) throw new IOException("Unexpected source opcode");
        JSONObject message = frame.json();
        validateMessage(message, REQUEST);
        String node = message.getString("node");
        synchronized (this) {
            if (watchNode == null) watchNode = node;
            else if (!watchNode.equals(node)) throw new SecurityException("Different watch in session");
        }
        try {
            deliveries.execute(() -> deliver(peer, frame.id, message));
        } catch (java.util.concurrent.RejectedExecutionException full) {
            result(peer, frame.id, 8, message.getInt("requestId"));
        }
    }

    private void deliver(Peer peer, int id, JSONObject message) {
        int requestId = message.optInt("requestId", -1);
        int status = 8;
        try {
            Peer hook = injection;
            Peer receiver = gms;
            if (hook == null || !hookReady || receiver == null || !listenerReady) throw new IOException("Target not ready");
            int configId = sequence.incrementAndGet();
            CompletableFuture<Boolean> configured = new CompletableFuture<>();
            configurations.put(configId, configured);
            try {
                hook.send(Wire.Frame.json(Wire.STATUS, configId,
                        new JSONObject().put("state", "watch-node").put("node", message.getString("node"))));
                if (!configured.get(5, TimeUnit.SECONDS)) throw new IOException("Hook configuration refused");
            } finally { configurations.remove(configId); }
            int deliveryId = sequence.incrementAndGet();
            CompletableFuture<JSONObject> accepted = new CompletableFuture<>();
            incoming.put(deliveryId, accepted);
            try {
                receiver.send(Wire.Frame.json(Wire.WATCH_MESSAGE, deliveryId, message));
                JSONObject outcome = accepted.get(5, TimeUnit.SECONDS);
                if (outcome.getInt("requestId") != requestId) throw new IOException("Mismatched listener result");
                status = outcome.getInt("status");
            } finally { incoming.remove(deliveryId); }
        } catch (Exception error) {
            status = 8;
        }
        result(peer, id, status, requestId);
    }

    private void fromGms(Wire.Frame frame) throws Exception {
        if (frame.op == Wire.STATUS) {
            String state = frame.json().getString("state");
            if ("listener-ready".equals(state)) listenerReady = true;
            else if ("listener-error".equals(state)) listenerReady = false;
            else throw new IOException("Invalid GMS status");
            publishStatus();
            return;
        }
        if (frame.op != Wire.RESULT) throw new IOException("Unexpected GMS opcode");
        JSONObject outcome = frame.json();
        int status = outcome.getInt("status");
        if (status != 0 && status != 8 && status != 4000) throw new IOException("Invalid GMS result");
        CompletableFuture<JSONObject> accepted = incoming.remove(frame.id);
        if (accepted != null) accepted.complete(outcome);
    }

    private void fromInjection(Peer peer, Wire.Frame frame) throws Exception {
        if (frame.op == Wire.STATUS) {
            String state = frame.json().getString("state");
            if ("hook-ready".equals(state)) hookReady = true;
            else if ("hook-error".equals(state)) hookReady = false;
            else throw new IOException("Invalid injection status");
            publishStatus();
            return;
        }
        if (frame.op == Wire.RESULT) {
            CompletableFuture<Boolean> configured = configurations.remove(frame.id);
            if (configured != null) configured.complete(frame.json().getInt("status") == 0);
            return;
        }
        if (frame.op != Wire.PHONE_MESSAGE) throw new IOException("Unexpected injection opcode");
        JSONObject message = frame.json();
        validateMessage(message, RESPONSE);
        if (watchNode == null || !watchNode.equals(message.getString("node"))) throw new SecurityException();
        Peer phone = source;
        if (phone == null || !hookReady || returns.size() >= 32) { result(peer, frame.id, 8, -1); return; }
        int relayId = sequence.incrementAndGet();
        ReturnDelivery pending = new ReturnDelivery(peer, frame.id);
        returns.put(relayId, pending);
        deadlines.schedule(() -> {
            if (returns.remove(relayId, pending)) pending.fail();
        }, TIMEOUT_SECONDS, TimeUnit.SECONDS);
        try { phone.send(Wire.Frame.json(Wire.PHONE_MESSAGE, relayId, message)); }
        catch (IOException error) { if (returns.remove(relayId, pending)) pending.fail(); throw error; }
    }

    private static void validateMessage(JSONObject message, String path) throws Exception {
        String node = message.getString("node");
        if (!node.matches("[A-Za-z0-9_-]{1,128}") || !path.equals(message.getString("path"))) throw new SecurityException();
        Object requestId = message.get("requestId");
        if (!(requestId instanceof Integer)) throw new IOException("Expected request ID int");
        String encoded = message.getString("data");
        byte[] bytes = Base64.decode(encoded, Base64.NO_WRAP);
        if (bytes.length > Wire.MAX_PAYLOAD || !encoded.equals(Base64.encodeToString(bytes, Base64.NO_WRAP))) {
            throw new IOException("Invalid bounded canonical base64");
        }
    }

    private void publishStatus() {
        Peer phone = source;
        if (phone == null || stopped.get()) return;
        try {
            phone.send(Wire.Frame.json(Wire.STATUS, 0, new JSONObject()
                    .put("state", listenerReady && hookReady ? "ready" : "waiting")
                    .put("listener", listenerReady).put("hook", hookReady)));
        } catch (Exception error) { closeSocket(phone.socket); }
    }

    private static void result(Peer peer, int id, int status, int requestId) {
        try { peer.send(Wire.Frame.json(Wire.RESULT, id, new JSONObject().put("status", status).put("requestId", requestId))); }
        catch (Exception error) { closeSocket(peer.socket); }
    }

    private void close() {
        if (!stopped.compareAndSet(false, true)) return;
        Peer hook = injection;
        if (hook != null) {
            try { hook.send(Wire.Frame.json(Wire.STOP, 0, new JSONObject())); } catch (Exception ignored) { }
        }
        Peer receiver = gms;
        if (receiver != null) {
            try { receiver.send(Wire.Frame.json(Wire.STOP, 0, new JSONObject())); } catch (Exception ignored) { }
        }
        for (CompletableFuture<Boolean> future : configurations.values()) future.complete(false);
        for (CompletableFuture<JSONObject> future : incoming.values()) future.completeExceptionally(new IOException("Stopped"));
        for (Socket socket : sockets) closeSocket(socket);
        try { if (server != null) server.close(); } catch (IOException ignored) { }
        deliveries.shutdownNow();
        clients.shutdownNow();
        deadlines.shutdownNow();
        closed.countDown();
    }

    private static void closeSocket(Socket socket) {
        try { socket.close(); } catch (IOException ignored) { }
    }

    private static final class Peer {
        final Socket socket;
        Peer(Socket socket) { this.socket = socket; }
        synchronized void send(Wire.Frame frame) throws IOException {
            Wire.write(socket.getOutputStream(), frame);
        }
    }

    private static final class ReturnDelivery {
        final Peer peer;
        final int id;
        ReturnDelivery(Peer peer, int id) { this.peer = peer; this.id = id; }
        void fail() { result(peer, id, 8, -1); }
    }
}

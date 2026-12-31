package com.askingmeric.wearoslinkbridge;

import io.github.muntashirakon.adb.AdbStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.util.Queue;

/**
 * Input adapter for pinned libadb 3.1.1. Its public reader can discard buffered data
 * on CLSE, sign-extend single bytes, and wait forever after a queued remote close.
 * Consume its incoming packet queue directly until it is drained, then return EOF.
 * The field contract is deliberately covered by tests using the actual dependency.
 */
final class AdbStreamInput extends InputStream {
    private final AdbStream stream;
    private final Queue<byte[]> queue;
    private final Field pendingClose;
    private byte[] packet;
    private int offset;

    @SuppressWarnings("unchecked")
    AdbStreamInput(AdbStream stream) throws IOException {
        this.stream = stream;
        try {
            Field incoming = AdbStream.class.getDeclaredField("mReadQueue");
            incoming.setAccessible(true);
            queue = (Queue<byte[]>) incoming.get(stream);
            pendingClose = AdbStream.class.getDeclaredField("mPendingClose");
            pendingClose.setAccessible(true);
        } catch (ReflectiveOperationException | RuntimeException error) {
            throw new IOException("Unsupported libadb stream layout", error);
        }
    }

    @Override public int read() throws IOException {
        if (!nextPacket()) return -1;
        return packet[offset++] & 0xff;
    }

    @Override public int read(byte[] bytes, int start, int length) throws IOException {
        if (bytes == null) throw new NullPointerException("bytes");
        if (start < 0 || length < 0 || start > bytes.length - length) throw new IndexOutOfBoundsException();
        if (length == 0) return 0;
        if (!nextPacket()) return -1;
        int count = Math.min(length, packet.length - offset);
        System.arraycopy(packet, offset, bytes, start, count);
        offset += count;
        return count;
    }

    private boolean nextPacket() throws IOException {
        if (packet != null && offset < packet.length) return true;
        synchronized (queue) {
            while (true) {
                packet = queue.poll();
                offset = 0;
                if (packet != null && packet.length > 0) return true;
                try {
                    if (stream.isClosed() || pendingClose.getBoolean(stream)) return false;
                    queue.wait(); // libadb notifies this same monitor for packets and close.
                } catch (IllegalAccessException error) {
                    throw new IOException("Unsupported libadb stream layout", error);
                } catch (InterruptedException error) {
                    Thread.currentThread().interrupt();
                    throw new IOException("ADB read interrupted", error);
                }
            }
        }
    }
}

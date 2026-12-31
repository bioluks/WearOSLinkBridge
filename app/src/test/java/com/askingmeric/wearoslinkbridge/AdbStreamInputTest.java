package com.askingmeric.wearoslinkbridge;

import static org.junit.Assert.*;
import io.github.muntashirakon.adb.AdbConnection;
import io.github.muntashirakon.adb.AdbStream;
import java.io.*;
import java.lang.reflect.*;
import java.net.*;
import org.junit.Test;

/** Exercise the pinned library's real buffer/close behavior, not a mocked InputStream. */
public class AdbStreamInputTest {
    private static final class Fixture implements AutoCloseable {
        final ServerSocket listener = new ServerSocket(0, 1, InetAddress.getLoopbackAddress());
        final AdbConnection connection;
        final Socket peer;
        final AdbStream stream;
        Fixture() throws Exception {
            Class<?> keyPair = Class.forName("io.github.muntashirakon.adb.KeyPair");
            Constructor<AdbConnection> constructor = AdbConnection.class.getDeclaredConstructor(String.class, int.class, keyPair, int.class);
            constructor.setAccessible(true);
            Constructor<?> keyConstructor = keyPair.getDeclaredConstructor(java.security.PrivateKey.class, java.security.cert.Certificate.class);
            keyConstructor.setAccessible(true);
            connection = constructor.newInstance("127.0.0.1", listener.getLocalPort(), keyConstructor.newInstance(null, null), 28);
            peer = listener.accept();
            // Only exercise stream buffering; no ADB authentication or crypto in this fixture.
            Field attempted = AdbConnection.class.getDeclaredField("mConnectAttempted");
            attempted.setAccessible(true); attempted.setBoolean(connection, true);
            Field established = AdbConnection.class.getDeclaredField("mConnectionEstablished");
            established.setAccessible(true); established.setBoolean(connection, true);
            Field maxData = AdbConnection.class.getDeclaredField("mMaxData");
            maxData.setAccessible(true); maxData.setInt(connection, 65536);
            Constructor<AdbStream> streamConstructor = AdbStream.class.getDeclaredConstructor(AdbConnection.class, int.class);
            streamConstructor.setAccessible(true); stream = streamConstructor.newInstance(connection, 1);
        }
        void payload(byte[] bytes) throws Exception {
            Method add = AdbStream.class.getDeclaredMethod("addPayload", byte[].class);
            add.setAccessible(true); add.invoke(stream, (Object) bytes);
        }
        void remoteClose() throws Exception {
            Method close = AdbStream.class.getDeclaredMethod("notifyClose", boolean.class);
            close.setAccessible(true); close.invoke(stream, true);
        }
        @Override public void close() throws Exception {
            Field socket = AdbConnection.class.getDeclaredField("mSocket");
            socket.setAccessible(true);
            ((Socket) socket.get(connection)).close();
            peer.close(); listener.close();
        }
    }
    @Test(timeout = 2000) public void closeDoesNotDiscardPartiallyReadExitFrame() throws Exception {
        try (Fixture f = new Fixture()) {
            f.payload(new byte[]{3, 1, 0, 0, 0, 0});
            InputStream in = new AdbStreamInput(f.stream);
            assertEquals(3, in.read());
            f.remoteClose();
            assertArrayEquals(new byte[]{1, 0, 0, 0, 0}, in.readAllBytes());
            assertEquals(-1, in.read());
        }
    }
    @Test(timeout = 2000) public void singleByteReadsAreUnsignedIncludingFf() throws Exception {
        try (Fixture f = new Fixture()) {
            f.payload(new byte[]{(byte) 128, (byte) 255});
            InputStream in = new AdbStreamInput(f.stream);
            assertEquals(128, in.read());
            assertEquals(255, in.read());
            f.remoteClose();
            assertEquals(-1, in.read());
        }
    }
    @Test(timeout = 2000) public void queuedPayloadDrainsAfterRemoteClose() throws Exception {
        try (Fixture f = new Fixture()) {
            f.payload(new byte[]{1, 2, 3});
            f.remoteClose();
            InputStream in = new AdbStreamInput(f.stream);
            assertArrayEquals(new byte[]{1, 2, 3}, in.readAllBytes());
            assertEquals(-1, in.read());
            assertEquals(0, in.read(new byte[1], 0, 0));
        }
    }
}

package com.askingmeric.wearoslinkbridge;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import org.json.JSONException;
import org.json.JSONObject;

public final class Wire {
    public static final int HELLO=1, WATCH_MESSAGE=2, PHONE_MESSAGE=3, RESULT=4, STOP=5, STATUS=6;
    public static final int MAX_PAYLOAD=65536;
    private static final int MAGIC=0x574c4231;
    private Wire() {}
    public static final class Frame {
        public final int op, id;
        public final byte[] payload;
        public Frame(int op,int id,byte[] payload) { this.op=op;this.id=id;this.payload=payload; }
        public JSONObject json() throws JSONException { return new JSONObject(new String(payload,StandardCharsets.UTF_8)); }
        public static Frame json(int op,int id,JSONObject value) { return new Frame(op,id,value.toString().getBytes(StandardCharsets.UTF_8)); }
    }
    public static Frame read(InputStream stream) throws IOException {
        DataInputStream in=new DataInputStream(stream);
        if(in.readInt()!=MAGIC) throw new IOException("Invalid bridge protocol");
        int op=in.readInt(),id=in.readInt(),length=in.readInt();
        if(op<HELLO || op>STATUS || length<0 || length>MAX_PAYLOAD) throw new IOException("Invalid bridge frame");
        byte[] bytes=new byte[length]; in.readFully(bytes);
        return new Frame(op,id,bytes);
    }
    public static void write(OutputStream stream,Frame frame) throws IOException {
        if(frame==null || frame.payload==null || frame.payload.length>MAX_PAYLOAD || frame.op<HELLO || frame.op>STATUS) throw new IOException("Invalid bridge frame");
        synchronized(stream) {
            DataOutputStream out=new DataOutputStream(stream);
            out.writeInt(MAGIC);out.writeInt(frame.op);out.writeInt(frame.id);out.writeInt(frame.payload.length);out.write(frame.payload);out.flush();
        }
    }
}

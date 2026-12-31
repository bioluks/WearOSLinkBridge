package com.askingmeric.wearoslinkbridge;

import org.json.JSONObject;
import java.util.regex.Pattern;

public final class Policy {
    public static final String PACKAGE="com.whatsapp", REQUEST="/crscv3PairingRequest", RESPONSE="/crscv3PairingResponse";
    private static final Pattern HOST=Pattern.compile("(?:[A-Za-z0-9](?:[A-Za-z0-9.-]{0,251}[A-Za-z0-9])?|\\[[0-9a-fA-F:]+\\])");
    private static final Pattern NODE=Pattern.compile("[A-Za-z0-9_-]{1,128}");
    private Policy() {}
    public static String host(String raw) {
        String host=raw==null?"":raw.trim();
        if(!HOST.matcher(host).matches() || host.contains("..")) throw new IllegalArgumentException("Enter a host or IP address without a scheme or port");
        return host;
    }
    public static int port(String raw) {
        try { int p=Integer.parseInt(raw);if(p>0&&p<=65535)return p; } catch(NumberFormatException ignored) {}
        throw new IllegalArgumentException("ADB port must be 1–65535");
    }
    public static void message(JSONObject value,boolean fromWatch,String expectedNode) throws Exception {
        String node=value.getString("node"),path=value.getString("path");
        if(!NODE.matcher(node).matches() || (expectedNode!=null&&!expectedNode.equals(node))) throw new IllegalArgumentException("Unexpected watch node");
        if(!(fromWatch?REQUEST:RESPONSE).equals(path)) throw new IllegalArgumentException("Unsupported message path");
        String data=value.getString("data");
        if(data.length()>60000 || !data.matches("[A-Za-z0-9+/]*={0,2}") || data.length()%4!=0) throw new IllegalArgumentException("Invalid message data");
    }
    public static void result(JSONObject value) throws Exception {
        int status=value.getInt("status");
        long id=value.getLong("requestId");
        if((status!=0&&status!=8&&status!=4000)||id<Integer.MIN_VALUE||id>Integer.MAX_VALUE||(status==0&&id<0))
            throw new IllegalArgumentException("Invalid delivery result");
    }
    public static String quote(String value) { return "'"+value.replace("'","'\\''")+"'"; }
}

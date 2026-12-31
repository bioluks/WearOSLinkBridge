package com.askingmeric.wearoslinkbridge;
import static org.junit.Assert.*;
import org.junit.Test;
import org.json.JSONObject;
import java.io.*;

public class ProtocolTest {
 @Test public void roundTripPreservesBinaryPayload() throws Exception {
  byte[] bytes={0,-1,13,10,42}; ByteArrayOutputStream out=new ByteArrayOutputStream();
  Wire.write(out,new Wire.Frame(Wire.WATCH_MESSAGE,71,bytes));
  Wire.Frame frame=Wire.read(new ByteArrayInputStream(out.toByteArray()));
  assertEquals(71,frame.id);assertEquals(Wire.WATCH_MESSAGE,frame.op);assertArrayEquals(bytes,frame.payload);
 }
 @Test public void oversizedAndNegativeFramesRejectedBeforeAllocation() throws Exception {
  for(int length:new int[]{-1,65537,Integer.MAX_VALUE}) {
   ByteArrayOutputStream bytes=new ByteArrayOutputStream();DataOutputStream out=new DataOutputStream(bytes);
   out.writeInt(0x574c4231);out.writeInt(2);out.writeInt(1);out.writeInt(length);
   assertThrows(IOException.class,()->Wire.read(new ByteArrayInputStream(bytes.toByteArray())));
  }
 }
 @Test public void truncatedAndUnknownFramesRejected() throws Exception {
  assertThrows(IOException.class,()->Wire.read(new ByteArrayInputStream(new byte[]{0,1,2})));
  assertThrows(IOException.class,()->Wire.write(new ByteArrayOutputStream(),new Wire.Frame(99,1,new byte[0])));
 }
 @Test public void exactPathsAndWatchNodeRequired() throws Exception {
  JSONObject request=new JSONObject().put("node","watch-1").put("path",Policy.REQUEST).put("data","AA==");
  Policy.message(request,true,null);
  assertThrows(IllegalArgumentException.class,()->Policy.message(request,false,"watch-1"));
  assertThrows(IllegalArgumentException.class,()->Policy.message(request,true,"other-watch"));
  request.put("path",Policy.REQUEST+"/extra");
  assertThrows(IllegalArgumentException.class,()->Policy.message(request,true,"watch-1"));
 }
 @Test public void malformedPayloadRejected() throws Exception {
  for(String data:new String[]{"abc", "A===" , "AA;="}) {
   JSONObject request=new JSONObject().put("node","watch-1").put("path",Policy.REQUEST).put("data",data);
   assertThrows(IllegalArgumentException.class,()->Policy.message(request,true,null));
  }
 }
 @Test public void fabricatedOrOutOfRangeResultsRejected() throws Exception {
  Policy.result(new JSONObject().put("status",0).put("requestId",72));
  Policy.result(new JSONObject().put("status",4000).put("requestId",-1));
  assertThrows(IllegalArgumentException.class,()->Policy.result(new JSONObject().put("status",0).put("requestId",-1)));
  assertThrows(IllegalArgumentException.class,()->Policy.result(new JSONObject().put("status",77).put("requestId",1)));
  assertThrows(IllegalArgumentException.class,()->Policy.result(new JSONObject().put("status",8).put("requestId",2147483648L)));
 }
 @Test public void endpointCannotInjectShellArguments() {
  for(String host:new String[]{"127.0.0.1;id","http://host","host:5555","a..b","a b","-x"})
   assertThrows(IllegalArgumentException.class,()->Policy.host(host));
  assertEquals("192.168.1.106",Policy.host("192.168.1.106"));assertEquals(5555,Policy.port("5555"));
  assertThrows(IllegalArgumentException.class,()->Policy.port("65536"));
  assertThrows(IllegalArgumentException.class,()->Policy.port("0"));
 }
}

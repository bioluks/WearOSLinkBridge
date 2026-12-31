package com.askingmeric.wearoslinkbridge;

import android.app.*;
import android.content.*;
import android.os.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.json.JSONObject;

public final class BridgeService extends Service {
    static volatile BridgeService current;
    static final String ENDPOINT="com.askingmeric.wearoslinkbridge.Endpoint",HOOK="com.askingmeric.wearoslinkbridge.Hook",RESULT="com.askingmeric.wearoslinkbridge.Result";
    private final ExecutorService workers=new ThreadPoolExecutor(4,4,0,TimeUnit.SECONDS,new ArrayBlockingQueue<>(32));
    private final ExecutorService transportIo=Executors.newFixedThreadPool(4);
    private final Object lifecycle=new Object();
    private final ConcurrentHashMap<Integer,CompletableFuture<Wire.Frame>> pending=new ConcurrentHashMap<>();
    private final AtomicInteger ids=new AtomicInteger();
    private volatile boolean active;
    private volatile IBinder hook;
    private volatile InputStream input;
    private volatile OutputStream output;
    private volatile Closeable peer;
    private volatile ServerSocket server;
    private volatile AdbTransport adb;
    private volatile AdbTransport.Duplex helper,injector,gmsInjector;
    private volatile String role,mode,session,token,node,deployDir,stageDir,targetHost;
    private volatile int targetPort;
    private volatile int sent,returned;
    private volatile String status="Stopped";
    private volatile String connectionFailure;
    private static final class ProvisioningUnavailable extends IOException {
        ProvisioningUnavailable() { super("Start the updated bridge app on the target in Target / Vector mode, then retry."); }
    }
    private final Binder endpoint=new Binder(){
        @Override protected boolean onTransact(int code,Parcel data,Parcel reply,int flags)throws RemoteException {
            if(!BridgeProvider.callerAllowed(BridgeService.this))throw new SecurityException("Untrusted caller");
            data.enforceInterface(ENDPOINT);
            if(code==1){
                IBinder registered=data.readStrongBinder();String incomingRole=data.readString();
                if(!active||!Objects.equals(role,incomingRole)||registered==null)throw new SecurityException("Inactive role");
                String[] names=getPackageManager().getPackagesForUid(Binder.getCallingUid());
                if(names==null||!Arrays.asList(names).contains("com.google.android.gms"))throw new SecurityException("Only Services can register transport");
                hook=registered;registered.linkToDeath(()->{hook=null;setStatus("Services hook disconnected");},0);
                setStatus("Hook connected; "+status);
                reply.writeNoException();return true;
            }
            if(code==2){
                String json=data.readString();IBinder callback=data.readStrongBinder();
                if(!active||json==null||json.length()>Wire.MAX_PAYLOAD||callback==null)throw new SecurityException("Inactive or invalid request");
                String[] callers=getPackageManager().getPackagesForUid(Binder.getCallingUid());
                String expected="source".equals(role)?"com.google.android.gms":Policy.PACKAGE;
                if(callers==null||!Arrays.asList(callers).contains(expected))throw new SecurityException("Wrong message origin");
                if(pending.size()>=32){callback(callback,8,-1);reply.writeNoException();return true;}
                try{workers.execute(()->submit(json,callback));}catch(RejectedExecutionException full){callback(callback,8,-1);}
                reply.writeNoException();return true;
            }
            return super.onTransact(code,data,reply,flags);
        }
    };
    Bundle endpoint(){Bundle b=new Bundle();if(active){b.putBinder("endpoint",endpoint);b.putString("role",role);b.putString("targetMode",mode);b.putString("session",session);b.putString("node",node==null?"":node);}return b;}
    Bundle provision(){
        if(!active||!"target".equals(role)||!"vector".equals(mode)||server==null||server.isClosed())
            throw new IllegalStateException("Start Vector target mode first");
        Bundle result=new Bundle();result.putString("token",token);return result;
    }
    @Override public IBinder onBind(Intent intent){return null;}
    @Override public int onStartCommand(Intent intent,int flags,int id){
        if(intent==null||"stop".equals(intent.getAction())){stopSelf();return START_NOT_STICKY;}
        if(active)return START_NOT_STICKY;
        role=intent.getStringExtra("role");mode=intent.getStringExtra("mode");
        if(!"source".equals(role)&&!"target".equals(role)){stopSelf();return START_NOT_STICKY;}
        mode="vector".equals(mode)?"vector":"root";
        session=UUID.randomUUID().toString();
        token="target".equals(role)||"root".equals(mode)?randomToken():null;
        active=true;current=this;startForeground(10,notification("Starting"));
        final String host=intent.getStringExtra("host");final int port=intent.getIntExtra("port",5555);
        transportIo.execute(()->{try{if("source".equals(role))connectSource(host,port);else listenTarget();}catch(Exception error){if(active){connectionFailure=error instanceof ProvisioningUnavailable?error.getMessage():"Connection failed during "+status+": "+error.getClass().getSimpleName();setStatus(connectionFailure);active=false;current=null;closePeer();stopSelf();}}});
        return START_NOT_STICKY;
    }
    private static String randomToken(){byte[] b=new byte[32];new SecureRandom().nextBytes(b);StringBuilder s=new StringBuilder();for(byte v:b)s.append(String.format(Locale.ROOT,"%02x",v&255));return s.toString();}
    private void submit(String json,IBinder callback){
        try{
            JSONObject message=new JSONObject(json);boolean fromWatch="source".equals(role);
            Policy.message(message,fromWatch,node);
            if(fromWatch&&node==null)node=message.getString("node");
            if(output==null)throw new IOException("Target not connected");
            Wire.Frame result=exchange(fromWatch?Wire.WATCH_MESSAGE:Wire.PHONE_MESSAGE,message);
            JSONObject outcome=result.json();Policy.result(outcome);int status=outcome.getInt("status"),request=outcome.getInt("requestId");
            callback(callback,status,request);
            if(status==0){if(fromWatch)sent++;else returned++;setStatus("Connected");}
        }catch(Exception error){callback(callback,8,-1);setStatus("Delivery failed: "+safe(error));}
    }
    private Wire.Frame exchange(int op,JSONObject message)throws Exception{
        if(pending.size()>=32)throw new IOException("Too many pending requests");
        int id=ids.incrementAndGet();CompletableFuture<Wire.Frame> result=new CompletableFuture<>();pending.put(id,result);
        try{Wire.write(output,Wire.Frame.json(op,id,message));return result.get(12,TimeUnit.SECONDS);}finally{pending.remove(id);}
    }
    private void connectSource(String host,int port)throws Exception{
        targetHost=Policy.host(host);targetPort=port;
        adb=new AdbTransport(this);setStatus("Authorize this app's ADB key on the target");adb.connect(targetHost,port);
        if(!active)return;
        synchronized(lifecycle){if(!active)return;if("root".equals(mode))deployRoot();}
        if("vector".equals(mode)){
            setStatus("Provisioning Vector authentication over authorized ADB");
            String response=new String(adb.shell("content call --uri content://com.askingmeric.wearoslinkbridge.control --method provision",null,2048),StandardCharsets.UTF_8);
            java.util.regex.Matcher match=java.util.regex.Pattern.compile("(?:^|[\\s{,])token=([0-9a-f]{64})(?=[\\s},]|$)").matcher(response);
            if(!match.find())throw new ProvisioningUnavailable();
            token=match.group(1);
        }
        setStatus("Connecting target helper");
        AdbTransport.Duplex connection=null;Exception failure=null;
        for(int i=0;i<8&&active;i++){try{connection=adb.open("tcp:39194");break;}catch(Exception e){failure=e;Thread.sleep(350);}}
        if(connection==null)throw new IOException("Target helper unavailable. For Vector, start Target mode on that device.",failure);
        peer=connection;input=connection.in;output=connection.out;
        Wire.write(output,Wire.Frame.json(Wire.HELLO,0,new JSONObject().put("token",token).put("role","source")));
        setStatus("Connected to target; waiting for Vector source hook");readLoop();
    }
    private void deployRoot()throws Exception{
        setStatus("Checking target root and packages");
        String info=new String(adb.shell("su -c 'id; pm list packages -U com.google.android.gms; pidof com.whatsapp; getprop ro.product.cpu.abi'",null,8192),StandardCharsets.UTF_8);
        if(!info.contains("uid=0"))throw new IOException("Target su permission not granted");
        java.util.regex.Matcher uid=java.util.regex.Pattern.compile("package:com\\.google\\.android\\.gms uid:(\\d+)").matcher(info);
        if(!uid.find())throw new IOException("Target Services package missing");
        Integer.parseInt(uid.group(1));
        String abi=info.contains("x86_64")?"x86_64":info.contains("arm64-v8a")?"arm64-v8a":null;
        if(abi==null)throw new IOException("Root helper supports arm64 and x86_64 targets");
        String dir="/data/local/tmp/wear-link-"+session;deployDir=dir;
        String stage="/data/local/tmp/wear-stage-"+session;stageDir=stage;
        String decoder=new String(adb.shell("su -c 'if [ -x /data/adb/magisk/busybox ] && /data/adb/magisk/busybox --list | grep -qx xz; then echo /data/adb/magisk/busybox; elif command -v xz >/dev/null 2>&1; then echo xz; else exit 1; fi'",null,256),StandardCharsets.UTF_8).trim();
        if(!decoder.equals("/data/adb/magisk/busybox")&&!decoder.equals("xz"))throw new IOException("Target needs xz or Magisk BusyBox xz");
        String decompress=decoder.equals("xz")?"xz -dc":"/data/adb/magisk/busybox xz -dc";
        adb.shell("mkdir -m 700 "+stage+" && su -c 'mkdir -m 700 "+dir+" && chown 0:0 "+dir+"'",null,4096);
        setStatus("Uploading root broker");
        try(InputStream apk=getAssets().open("root-helper.jar")){adb.push(apk,stage+"/bridge.apk");}
        setStatus("Uploading compressed root injector");
        try(InputStream binary=getAssets().open("injectors/"+abi+".xz")){adb.push(binary,stage+"/inject.xz");}
        setStatus("Expanding target root injector");
        adb.shell("su -c 'umask 077; cp "+stage+"/bridge.apk "+dir+"/bridge.apk && "+decompress+" "+stage+"/inject.xz > "+dir+"/inject && chmod 700 "+dir+"/inject'",null,4096);
        setStatus("Starting root broker");
        String prelude=asset("java-bridge.js")+"\nglobalThis.Java=bridge;globalThis.WEAR_LINK_CONFIG="+new JSONObject().put("token",token).put("port",39194)+";\n";
        adb.shell("su -c 'umask 077; cat > "+dir+"/target.js'",(prelude+asset("target-inject.js")).getBytes(StandardCharsets.UTF_8),4096);
        adb.shell("su -c 'umask 077; cat > "+dir+"/target-gms.js'",(prelude+asset("target-gms.js")).getBytes(StandardCharsets.UTF_8),4096);
        adb.shell("su -c 'umask 077; cat > "+dir+"/config.json'",(new JSONObject().put("token",token).put("mode","root").toString()+"\n").getBytes(StandardCharsets.UTF_8),4096);
        helper=adb.open("shell:su -c "+Policy.quote("CLASSPATH="+dir+"/bridge.apk app_process /system/bin com.askingmeric.wearoslinkbridge.RootTarget < "+dir+"/config.json"));
        waitForHelper();
        transportIo.execute(()->drain(helper));
        String pid=new String(adb.shell("pidof com.whatsapp || true",null,256),StandardCharsets.UTF_8).trim();
        if(!pid.matches("[0-9]+"))throw new IOException("Open WhatsApp on the target before starting");
        String gmsPid=new String(adb.shell("pidof com.google.android.gms || true",null,256),StandardCharsets.UTF_8).trim();
        if(!gmsPid.matches("[0-9]+"))throw new IOException("Open Wear OS companion on the target to initialize Services");
        setStatus("Starting target Services injector");
        gmsInjector=adb.open("shell:su -c "+Policy.quote(dir+"/inject -p "+gmsPid+" -s "+dir+"/target-gms.js"));
        transportIo.execute(()->drain(gmsInjector));
        setStatus("Starting target WhatsApp injector");
        injector=adb.open("shell:su -c "+Policy.quote(dir+"/inject -p "+pid+" -s "+dir+"/target.js"));
        transportIo.execute(()->drain(injector));
    }
    private void waitForHelper()throws Exception{
        Future<Boolean> ready=transportIo.submit(()->{ByteArrayOutputStream line=new ByteArrayOutputStream();int value;while((value=helper.in.read())!=-1){if(value=='\n'){String text=line.toString("UTF-8");if(text.trim().equals("WearLink ROOT listening"))return true;if(text.startsWith("WearLink ROOT failed:"))return false;line.reset();}else if(line.size()<1024)line.write(value);}return false;});
        try{if(!ready.get(15,TimeUnit.SECONDS))throw new IOException("Root helper failed to start under Services UID");}catch(Exception error){helper.close();throw error;}
    }
    private void drain(AdbTransport.Duplex stream){try{byte[] b=new byte[4096];while(active&&stream.in.read(b)!=-1){/* Never surface runtime output that may contain payloads. */}}catch(IOException ignored){}}
    private String asset(String name)throws IOException{try(InputStream in=getAssets().open(name)){ByteArrayOutputStream b=new ByteArrayOutputStream();byte[] block=new byte[8192];int n;while((n=in.read(block))!=-1)b.write(block,0,n);return b.toString("UTF-8");}}
    private void listenTarget()throws Exception{
        server=new ServerSocket(39194,2,InetAddress.getByName("127.0.0.1"));setStatus("Target ready; start the source and approve its ADB key");
        while(active){Socket socket=server.accept();socket.setSoTimeout(10000);try{
            Wire.Frame hello=Wire.read(socket.getInputStream());JSONObject auth=hello.json();
            if(hello.op!=Wire.HELLO||!java.security.MessageDigest.isEqual(token.getBytes(StandardCharsets.US_ASCII),auth.optString("token").getBytes(StandardCharsets.US_ASCII))||!"source".equals(auth.optString("role"))){socket.close();continue;}
            socket.setSoTimeout(0);peer=socket;input=socket.getInputStream();output=socket.getOutputStream();setStatus("Source connected");readLoop();
        }finally{socket.close();closePeer();}}
    }
    private void readLoop()throws Exception{
        while(active){Wire.Frame frame=Wire.read(input);
            if(frame.op==Wire.RESULT){Policy.result(frame.json());CompletableFuture<Wire.Frame> future=pending.get(frame.id);if(future!=null)future.complete(frame);continue;}
            if(frame.op==Wire.STATUS){setStatus("Target: "+frame.json().optString("state","connected"));continue;}
            if(frame.op==Wire.STOP){active=false;current=null;stopSelf();break;}
            if(frame.op!=Wire.WATCH_MESSAGE&&frame.op!=Wire.PHONE_MESSAGE)throw new IOException("Unexpected bridge operation");
            workers.execute(()->deliver(frame));
        }
    }
    private void deliver(Wire.Frame frame){int status=8,request=-1;try{
        boolean toSource="source".equals(role);if(frame.op!=(toSource?Wire.PHONE_MESSAGE:Wire.WATCH_MESSAGE))throw new IOException("Wrong direction");
        JSONObject json=frame.json();Policy.message(json,!toSource,node);if(!toSource&&node==null)node=json.getString("node");
        IBinder target=hook;if(target==null)throw new IOException("Vector hook not connected; restart the scoped app");
        Parcel data=Parcel.obtain(),reply=Parcel.obtain();try{data.writeInterfaceToken(HOOK);data.writeString(json.toString());if(!target.transact(1,data,reply,0))throw new IOException("Hook refused delivery");reply.readException();status=reply.readInt();request=reply.readInt();}finally{data.recycle();reply.recycle();}
        if(status==0){if(toSource)returned++;else sent++;setStatus("Connected");}
    }catch(Exception e){setStatus("Delivery failed: "+safe(e));}
        try{Wire.write(output,Wire.Frame.json(Wire.RESULT,frame.id,new JSONObject().put("status",status).put("requestId",request)));}catch(Exception e){setStatus("Result delivery failed");}
    }
    private static void callback(IBinder callback,int status,int request){Parcel data=Parcel.obtain();try{data.writeInterfaceToken(RESULT);data.writeInt(status);data.writeInt(request);callback.transact(1,data,null,IBinder.FLAG_ONEWAY);}catch(RemoteException ignored){}finally{data.recycle();}}
    private void setStatus(String value){status=value;getSharedPreferences("state",0).edit().putString("status",value).putInt("sent",sent).putInt("returned",returned).apply();if(active)((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).notify(10,notification(value));}
    private Notification notification(String value){NotificationManager manager=(NotificationManager)getSystemService(NOTIFICATION_SERVICE);manager.createNotificationChannel(new NotificationChannel("bridge","Link bridge",NotificationManager.IMPORTANCE_LOW));Intent stop=new Intent(this,BridgeService.class).setAction("stop");return new Notification.Builder(this,"bridge").setContentTitle("Wear OS Link Bridge").setContentText(value).setSmallIcon(android.R.drawable.stat_sys_upload).setOngoing(true).addAction(new Notification.Action.Builder(null,"Stop",PendingIntent.getService(this,1,stop,PendingIntent.FLAG_IMMUTABLE)).build()).build();}
    private static String safe(Exception error){return error instanceof TimeoutException?"Timed out":error.getMessage()==null?error.getClass().getSimpleName():error.getMessage();}
    private void closePeer(){output=null;input=null;Closeable p=peer;peer=null;if(p!=null)try{p.close();}catch(IOException ignored){}for(CompletableFuture<Wire.Frame> f:pending.values())f.completeExceptionally(new IOException("Disconnected"));pending.clear();}
    @Override public void onDestroy(){
        active=false;current=null;IBinder registered=hook;hook=null;
        getSharedPreferences("state",0).edit().putString("status",connectionFailure==null?"Stopped":connectionFailure).apply();
        new Thread(()->cleanup(registered),"WearLink-cleanup").start();
        super.onDestroy();
    }
    private void cleanup(IBinder registered){
        if(registered!=null){Parcel p=Parcel.obtain();try{p.writeInterfaceToken(HOOK);registered.transact(2,p,null,IBinder.FLAG_ONEWAY);}catch(RemoteException ignored){}finally{p.recycle();}}
        // Distinguish intentional shutdown from a broken transport on the peer.
        OutputStream connected=output;
        if(connectionFailure==null&&connected!=null)try{Wire.write(connected,new Wire.Frame(Wire.STOP,0,new byte[0]));}catch(IOException ignored){}
        closePeer();if(server!=null)try{server.close();}catch(IOException ignored){}
        if(helper!=null)helper.close();if(injector!=null)injector.close();if(gmsInjector!=null)gmsInjector.close();
        workers.shutdownNow();
        if(adb!=null)adb.close(); // Unblock an in-flight bounded bulk upload before waiting for deployment.
        synchronized(lifecycle){
            if(targetHost!=null&&deployDir!=null&&deployDir.matches("/data/local/tmp/wear-link-[0-9a-f-]{36}")&&stageDir!=null&&stageDir.matches("/data/local/tmp/wear-stage-[0-9a-f-]{36}")){
                try(AdbTransport cleaner=new AdbTransport(this)){
                    cleaner.connect(targetHost,targetPort);
                    cleaner.shell("result=0; su -c 'rm -f "+deployDir+"/target.js "+deployDir+"/target-gms.js "+deployDir+"/config.json "+deployDir+"/bridge.apk "+deployDir+"/inject && rmdir "+deployDir+"' || result=$?; { rm -f "+stageDir+"/bridge.apk "+stageDir+"/inject.xz && rmdir "+stageDir+"; } || result=$?; exit $result",null,1024);
                }catch(Exception failure){getSharedPreferences("state",0).edit().putString("status",(connectionFailure==null?"Stopped":connectionFailure)+"; target cleanup could not be confirmed").apply();}
                deployDir=null;stageDir=null;
            }
        }
        transportIo.shutdownNow();token=null;
        Intent refreshed=new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_SINGLE_TOP);
        if(!active)startActivity(refreshed);
    }
}

package com.askingmeric.wearoslinkbridge;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ProviderInfo;
import android.content.pm.Signature;
import android.net.Uri;
import android.os.Binder;
import android.os.Bundle;
import android.os.IBinder;
import android.os.Parcel;
import android.os.RemoteException;
import android.os.SystemClock;
import android.util.Base64;
import android.util.Log;
import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/** Local Binder protocol only; the foreground service owns the network session. */
final class HookTransport {
    static final String APP = "com.askingmeric.wearoslinkbridge";
    static final String GMS = "com.google.android.gms";
    static final String WHATSAPP = "com.whatsapp";
    static final String REQUEST = "/crscv3PairingRequest";
    static final String RESPONSE = "/crscv3PairingResponse";
    static final String ENDPOINT = APP + ".Endpoint";
    static final String HOOK = APP + ".Hook";
    static final String RESULT = APP + ".Result";
    static final String LISTENER = "com.google.android.gms.wearable.internal.IWearableListener";
    static final String CALLBACKS = "com.google.android.gms.wearable.internal.IWearableCallbacks";
    static final String SERVICE = "com.google.android.gms.wearable.internal.IWearableService";
    static final int MAX_FRAME = 65536;
    static final long TIMEOUT_MS = 15000;
    private static final long LEASE_MS = 2500;
    private Uri control() { return Uri.parse("content://" + module.packageName + ".control"); }

    interface Delivery { Outcome deliver(Message message) throws Exception; }
    interface Completion { void complete(int status, int requestId); }
    interface Lifecycle { void changed(Config config); }

    static final class Outcome {
        final int status;
        final int requestId;
        Outcome(int status, int requestId) { this.status = status; this.requestId = requestId; }
    }

    static final class Message {
        final String node;
        final String path;
        final int requestId;
        final byte[] data;
        Message(String node, String path, int requestId, byte[] data) {
            if (node == null || node.isEmpty() || node.length() > 256
                    || (!REQUEST.equals(path) && !RESPONSE.equals(path))
                    || data == null || data.length > MAX_FRAME) {
                throw new IllegalArgumentException("Invalid pairing message");
            }
            this.node = node; this.path = path; this.requestId = requestId; this.data = data;
        }
        String json() throws Exception {
            String json = new JSONObject().put("node", node).put("path", path)
                    .put("requestId", requestId).put("data", Base64.encodeToString(data, Base64.NO_WRAP)).toString();
            if (json.getBytes(StandardCharsets.UTF_8).length > MAX_FRAME) {
                throw new IllegalArgumentException("Pairing frame too large");
            }
            return json;
        }
        static Message parse(String json) throws Exception {
            if (json == null || json.length() > MAX_FRAME
                    || json.getBytes(StandardCharsets.UTF_8).length > MAX_FRAME) {
                throw new IllegalArgumentException("Pairing frame too large");
            }
            JSONObject object = new JSONObject(json);
            String encoded = object.getString("data");
            long id = object.getLong("requestId");
            if (id < Integer.MIN_VALUE || id > Integer.MAX_VALUE) throw new IllegalArgumentException("Invalid id");
            return new Message(object.getString("node"), object.getString("path"), (int) id,
                    Base64.decode(encoded, Base64.NO_WRAP));
        }
    }

    static final class Config {
        final IBinder endpoint;
        final int uid;
        final String role;
        final String mode;
        final String session;
        final String node;
        final long checkedAt;
        Config(IBinder endpoint, int uid, String role, String mode, String session, String node) {
            this.endpoint = endpoint; this.uid = uid; this.role = role; this.mode = mode;
            this.session = session; this.node = node; checkedAt = SystemClock.elapsedRealtime();
        }
        boolean sameSession(Config other) {
            return other != null && endpoint.equals(other.endpoint) && session.equals(other.session)
                    && role.equals(other.role) && mode.equals(other.mode);
        }
    }

    final Context context;
    final ScheduledThreadPoolExecutor control = new ScheduledThreadPoolExecutor(1, runnable -> {
        Thread thread = new Thread(runnable, "WearLink-control"); thread.setDaemon(true); return thread;
    });
    private final ThreadPoolExecutor work = new ThreadPoolExecutor(2, 2, 30, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(32), runnable -> {
                Thread thread = new Thread(runnable, "WearLink-hook"); thread.setDaemon(true); return thread;
            });
    private final Set<Pending> pending = new HashSet<>();
    private final ApplicationInfo module;
    private final Delivery delivery;
    private final Lifecycle lifecycle;
    private final boolean registrar;
    private volatile Config config;
    private String blockedSession;
    private IBinder.DeathRecipient endpointDeath;
    private volatile String whatsappDigest;
    private long whatsappUpdate = Long.MIN_VALUE;

    HookTransport(Context context, ApplicationInfo module, boolean registrar, Delivery delivery, Lifecycle lifecycle) {
        Context application = context.getApplicationContext();
        this.context = application == null ? context : application; this.module = module;
        this.registrar = registrar; this.delivery = delivery; this.lifecycle = lifecycle;
        control.setRemoveOnCancelPolicy(true);
        work.allowCoreThreadTimeOut(true);
        control.scheduleWithFixedDelay(this::refresh, 0, 1, TimeUnit.SECONDS);
    }

    Config active() {
        Config current = config;
        return current != null && current.endpoint.isBinderAlive()
                && SystemClock.elapsedRealtime() - current.checkedAt <= LEASE_MS ? current : null;
    }

    String whatsappDigest() { return whatsappDigest; }

    /** Only called by the WhatsApp Binder hook, never by the watch network thread. */
    Config refreshForReply() { refresh(); return active(); }

    private final Binder local = new Binder() {
        @Override protected boolean onTransact(int code, Parcel data, Parcel reply, int flags) throws RemoteException {
            if (code == INTERFACE_TRANSACTION) { if (reply != null) reply.writeString(HOOK); return true; }
            if (code != 1 && code != 2) return super.onTransact(code, data, reply, flags);
            Config current = active();
            if (current == null || Binder.getCallingUid() != current.uid) throw new SecurityException("Inactive hook endpoint");
            data.enforceInterface(HOOK);
            if (code == 2) {
                if (data.dataAvail() != 0) throw new SecurityException("Unexpected hook arguments");
                synchronized (HookTransport.this) { blockedSession = current.session; clear(current); }
                if (reply != null) reply.writeNoException();
                return true;
            }
            String json = data.readString();
            if (data.dataAvail() != 0) throw new SecurityException("Unexpected hook arguments");
            Outcome outcome;
            long identity = Binder.clearCallingIdentity();
            try {
                // Service records the authenticated node immediately before delivery.
                // Refresh here instead of waiting for the next off-thread poll.
                refresh();
                Message message = Message.parse(json);
                if (delivery == null || !current.sameSession(active())) outcome = new Outcome(8, -1);
                else outcome = delivery.deliver(message);
            } catch (Exception error) {
                metadata("delivery_failed", error);
                outcome = new Outcome(8, -1);
            } finally { Binder.restoreCallingIdentity(identity); }
            if (reply != null) {
                reply.writeNoException(); reply.writeInt(outcome.status); reply.writeInt(outcome.requestId);
            }
            return true;
        }
    };

    private void updateWhatsapp(PackageManager pm) throws Exception {
        PackageInfo info = pm.getPackageInfo(WHATSAPP, PackageManager.GET_SIGNATURES);
        if (info.lastUpdateTime == whatsappUpdate && whatsappDigest != null) return;
        if (info.signatures == null || info.signatures.length == 0) throw new SecurityException("Unsigned WhatsApp package");
        byte[] hash = MessageDigest.getInstance("SHA-1").digest(info.signatures[0].toByteArray());
        char[] hex = new char[hash.length * 2];
        final char[] digits = "0123456789abcdef".toCharArray();
        for (int i = 0; i < hash.length; i++) { hex[i * 2] = digits[(hash[i] & 255) >>> 4]; hex[i * 2 + 1] = digits[hash[i] & 15]; }
        whatsappDigest = new String(hex); whatsappUpdate = info.lastUpdateTime;
    }

    private void verifyProvider(PackageManager pm, ProviderInfo provider) throws Exception {
        String packageName = module.packageName;
        if (provider == null || !packageName.equals(provider.packageName)) throw new SecurityException("Wrong control provider");
        PackageInfo installed = pm.getPackageInfo(packageName, PackageManager.GET_SIGNATURES);
        PackageInfo loaded = pm.getPackageArchiveInfo(module.sourceDir, PackageManager.GET_SIGNATURES);
        if (loaded == null || installed.signatures == null || loaded.signatures == null
                || installed.signatures.length == 0 || installed.signatures.length != loaded.signatures.length) {
            throw new SecurityException("Missing control signer");
        }
        Set<Signature> expected = new HashSet<>(Arrays.asList(loaded.signatures));
        if (!expected.equals(new HashSet<>(Arrays.asList(installed.signatures)))) throw new SecurityException("Control signer changed");
        if (installed.applicationInfo == null || installed.applicationInfo.uid != provider.applicationInfo.uid) {
            throw new SecurityException("Wrong control UID");
        }
    }

    private synchronized void refresh() {
        Config before = config;
        try {
            PackageManager pm = context.getPackageManager();
            updateWhatsapp(pm);
            ProviderInfo provider = pm.resolveContentProvider(module.packageName + ".control", 0);
            verifyProvider(pm, provider);
            Bundle bundle = context.getContentResolver().call(control(), "endpoint", null, null);
            IBinder endpoint = bundle == null ? null : bundle.getBinder("endpoint");
            String role = bundle == null ? null : bundle.getString("role");
            String mode = bundle == null ? null : bundle.getString("targetMode");
            String session = bundle == null ? null : bundle.getString("session");
            String node = bundle == null ? "" : bundle.getString("node", "");
            if (endpoint == null || !endpoint.isBinderAlive() || session == null || session.isEmpty()
                    || session.equals(blockedSession) || (!"source".equals(role) && !"target".equals(role))
                    || (!"root".equals(mode) && !"vector".equals(mode))
                    || ("target".equals(role) && !"vector".equals(mode))) {
                clear(before); return;
            }
            if (node.length() > 256) throw new SecurityException("Invalid watch node");
            Config next = new Config(endpoint, provider.applicationInfo.uid, role, mode, session, node);
            if (!next.sameSession(before)) {
                clear(before);
                IBinder.DeathRecipient death = () -> { synchronized (HookTransport.this) { clear(next); } };
                endpoint.linkToDeath(death, 0);
                config = next; endpointDeath = death;
                if (registrar) {
                    Parcel request = Parcel.obtain(); Parcel reply = Parcel.obtain();
                    try {
                        request.writeInterfaceToken(ENDPOINT); request.writeStrongBinder(local); request.writeString(role);
                        if (!endpoint.transact(1, request, reply, 0)) throw new RemoteException("Registration rejected");
                        reply.readException();
                    } finally { request.recycle(); reply.recycle(); }
                }
                if (lifecycle != null) lifecycle.changed(next);
                metadata("endpoint_registered", null);
            } else { config = next; if (lifecycle != null) lifecycle.changed(next); }
        } catch (Exception error) {
            whatsappDigest = null;
            clear(config);
        }
    }

    private synchronized void clear(Config expected) {
        Config current = config;
        if (current == null || (expected != null && !current.sameSession(expected))) return;
        config = null;
        if (endpointDeath != null) current.endpoint.unlinkToDeath(endpointDeath, 0);
        endpointDeath = null;
        ArrayList<Pending> abandoned = new ArrayList<>();
        synchronized (pending) {
            for (Pending item : pending) if (item.owner.sameSession(current)) abandoned.add(item);
        }
        for (Pending item : abandoned) item.finish(8, -1);
        if (lifecycle != null) lifecycle.changed(null);
        metadata("endpoint_inactive", null);
    }

    /** Reserves before returning: false means the caller must proceed unchanged. */
    boolean submit(Message message, Config owner, Completion completion) {
        if (owner == null || !owner.sameSession(active())) return false;
        final String json;
        try { json = message.json(); } catch (Exception error) { return false; }
        Pending item = new Pending(owner, completion);
        synchronized (pending) {
            if (pending.size() >= 32 || !owner.sameSession(active())) return false;
            pending.add(item);
        }
        item.timeout = control.schedule(() -> item.finish(8, -1), TIMEOUT_MS, TimeUnit.MILLISECONDS);
        if (!item.live()) item.timeout.cancel(false);
        try {
            work.execute(() -> {
                if (!item.live()) return;
                Parcel request = Parcel.obtain(); Parcel reply = Parcel.obtain();
                try {
                    if (!owner.sameSession(active())) { item.finish(8, -1); return; }
                    request.writeInterfaceToken(ENDPOINT); request.writeString(json); request.writeStrongBinder(item.callback);
                    if (!owner.endpoint.transact(2, request, reply, 0)) throw new RemoteException("Submission rejected");
                    reply.readException();
                } catch (Exception error) { item.finish(8, -1); }
                finally { request.recycle(); reply.recycle(); }
            });
            return true;
        } catch (RejectedExecutionException error) {
            synchronized (pending) { pending.remove(item); }
            item.timeout.cancel(false);
            return false;
        }
    }

    private final class Pending {
        final Config owner;
        final Completion completion;
        volatile ScheduledFuture<?> timeout;
        Pending(Config owner, Completion completion) { this.owner = owner; this.completion = completion; }
        boolean live() { synchronized (pending) { return pending.contains(this); } }
        void finish(int status, int requestId) {
            synchronized (pending) { if (!pending.remove(this)) return; }
            if (timeout != null) timeout.cancel(false);
            try { completion.complete(status == 0 || status == 4000 ? status : 8, requestId); }
            catch (RuntimeException error) { metadata("completion_failed", error); }
        }
        final Binder callback = new Binder() {
            @Override protected boolean onTransact(int code, Parcel data, Parcel reply, int flags) throws RemoteException {
                if (code == INTERFACE_TRANSACTION) { if (reply != null) reply.writeString(RESULT); return true; }
                if (code != 1) return super.onTransact(code, data, reply, flags);
                if (Binder.getCallingUid() != owner.uid) throw new SecurityException("Wrong result UID");
                data.enforceInterface(RESULT);
                int status = data.readInt(); int id = data.readInt();
                if (data.dataAvail() != 0) throw new SecurityException("Unexpected result arguments");
                long identity = Binder.clearCallingIdentity();
                try { finish(owner.sameSession(active()) ? status : 8, id); }
                finally { Binder.restoreCallingIdentity(identity); }
                if (reply != null) reply.writeNoException();
                return true;
            }
        };
    }

    static void sendResult(IBinder callback, int status, int id) {
        Parcel parcel = Parcel.obtain();
        Parcel reply = Parcel.obtain();
        try {
            parcel.writeInterfaceToken(CALLBACKS); parcel.writeInt(1);
            int start = beginObject(parcel);
            integer(parcel, 1, 1); integer(parcel, 2, status); integer(parcel, 3, id);
            finishField(parcel, start);
            if (!callback.transact(7, parcel, reply, 0)) {
                metadata("whatsapp_callback_rejected", null);
                return;
            }
            reply.readException();
        } catch (RemoteException error) { metadata("whatsapp_callback_failed", error); }
        finally { reply.recycle(); parcel.recycle(); }
    }

    static int beginObject(Parcel parcel) { parcel.writeInt(0xffff4f45); parcel.writeInt(0); return parcel.dataPosition(); }
    static int beginField(Parcel parcel, int field) { parcel.writeInt(0xffff0000 | field); parcel.writeInt(0); return parcel.dataPosition(); }
    static void finishField(Parcel parcel, int start) {
        int end = parcel.dataPosition(); parcel.setDataPosition(start - 4); parcel.writeInt(end - start); parcel.setDataPosition(end);
    }
    static void integer(Parcel parcel, int field, int value) { parcel.writeInt(0x40000 | field); parcel.writeInt(value); }
    static void string(Parcel parcel, int field, String value) { int start = beginField(parcel, field); parcel.writeString(value); finishField(parcel, start); }
    static void metadata(String event, Throwable error) {
        Log.i("WearLinkHook", event + (error == null ? "" : " " + error.getClass().getSimpleName()));
    }
}

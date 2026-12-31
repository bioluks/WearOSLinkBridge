package com.askingmeric.wearoslinkbridge;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.pm.ServiceInfo;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Parcel;
import android.os.Process;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** Binds from the actual GMS UID so WearableListenerService's caller check stays intact. */
final class TargetVector {
    private static final String BIND_LISTENER = "com.google.android.gms.wearable.BIND_LISTENER";
    private final Context context;
    private final Handler main = new Handler(Looper.getMainLooper());
    private Binding binding;

    TargetVector(Context context) { this.context = context; }

    synchronized void changed(HookTransport.Config config) {
        boolean target = config != null && "target".equals(config.role) && "vector".equals(config.mode);
        if (target && binding != null && !binding.closed && binding.owner.sameSession(config)) return;
        Binding old = binding;
        binding = target ? new Binding(config) : null;
        Binding next = binding;
        if (old != null) {
            old.ready.countDown();
            main.post(() -> old.close());
        }
        if (next != null) main.post(() -> next.bind());
    }

    HookTransport.Outcome deliver(HookTransport transport, HookTransport.Message message) throws Exception {
        HookTransport.Config config = transport.active();
        if (config == null || !"target".equals(config.role) || !"vector".equals(config.mode)
                || !HookTransport.REQUEST.equals(message.path) || !message.node.equals(config.node)) {
            throw new SecurityException("Unauthorized target delivery");
        }
        Binding current;
        synchronized (this) { current = binding; }
        if (current == null || !current.owner.sameSession(config)) return new HookTransport.Outcome(8, -1);
        if (!current.ready.await(5, TimeUnit.SECONDS)) return new HookTransport.Outcome(8, -1);
        IBinder listener = current.listener;
        if (listener == null || !listener.isBinderAlive() || !config.sameSession(transport.active())) {
            return new HookTransport.Outcome(8, -1);
        }
        Parcel data = Parcel.obtain();
        try {
            data.writeInterfaceToken(HookTransport.LISTENER);
            data.writeInt(1);
            int object = HookTransport.beginObject(data);
            HookTransport.integer(data, 1, 1);
            HookTransport.integer(data, 2, message.requestId);
            HookTransport.string(data, 3, message.path);
            int bytes = HookTransport.beginField(data, 4);
            data.writeByteArray(message.data);
            HookTransport.finishField(data, bytes);
            HookTransport.string(data, 5, message.node);
            HookTransport.finishField(data, object);
            // Listener AIDL is one-way. Success means the real Binder accepted the
            // message, not that WhatsApp processed it or pairing completed.
            boolean accepted = listener.transact(2, data, null, IBinder.FLAG_ONEWAY);
            return new HookTransport.Outcome(accepted ? 0 : 8, accepted ? message.requestId : -1);
        } finally { data.recycle(); }
    }

    private final class Binding implements ServiceConnection {
        final HookTransport.Config owner;
        final CountDownLatch ready = new CountDownLatch(1);
        volatile IBinder listener;
        IBinder.DeathRecipient death;
        boolean bound;
        volatile boolean closed;
        Binding(HookTransport.Config owner) { this.owner = owner; }

        void bind() {
            synchronized (TargetVector.this) { if (binding != this || closed) return; }
            try {
                PackageManager pm = context.getPackageManager();
                if (pm.getApplicationInfo(HookTransport.GMS, 0).uid != Process.myUid()) {
                    throw new SecurityException("Listener binding must originate in GMS");
                }
                PackageInfo whatsapp = pm.getPackageInfo(HookTransport.WHATSAPP, PackageManager.GET_SIGNATURES);
                if (whatsapp.signatures == null || whatsapp.signatures.length == 0 || whatsapp.applicationInfo == null) {
                    throw new SecurityException("Unsigned listener package");
                }
                Intent query = new Intent(BIND_LISTENER).setPackage(HookTransport.WHATSAPP);
                List<ResolveInfo> services = pm.queryIntentServices(query, 0);
                ComponentName component = null;
                for (ResolveInfo resolve : services) {
                    ServiceInfo service = resolve.serviceInfo;
                    if (service == null || !service.enabled || !service.exported
                            || !HookTransport.WHATSAPP.equals(service.packageName)
                            || service.applicationInfo.uid != whatsapp.applicationInfo.uid) continue;
                    if (component != null) throw new SecurityException("Ambiguous WhatsApp listener");
                    component = new ComponentName(service.packageName, service.name);
                }
                if (component == null) throw new IllegalStateException("WhatsApp listener unavailable");
                bound = context.bindService(new Intent(BIND_LISTENER).setComponent(component), this, Context.BIND_AUTO_CREATE);
                if (!bound) ready.countDown();
            } catch (Exception error) {
                HookTransport.metadata("target_listener_bind_failed", error);
                ready.countDown();
            }
        }

        @Override public void onServiceConnected(ComponentName name, IBinder service) {
            synchronized (TargetVector.this) { if (binding != this || closed) return; }
            try {
                if (!HookTransport.WHATSAPP.equals(name.getPackageName())
                        || !HookTransport.LISTENER.equals(service.getInterfaceDescriptor())) {
                    throw new SecurityException("Unexpected wearable listener");
                }
                death = () -> { listener = null; ready.countDown(); main.post(this::close); };
                service.linkToDeath(death, 0);
                listener = service;
                HookTransport.metadata("target_listener_ready", null);
            } catch (Exception error) { HookTransport.metadata("target_listener_rejected", error); }
            finally { ready.countDown(); }
        }

        @Override public void onServiceDisconnected(ComponentName name) { listener = null; }
        @Override public void onNullBinding(ComponentName name) { ready.countDown(); close(); }
        @Override public void onBindingDied(ComponentName name) { ready.countDown(); close(); }

        void close() {
            closed = true;
            IBinder old = listener; listener = null;
            if (old != null && death != null) old.unlinkToDeath(death, 0);
            if (bound) { context.unbindService(this); bound = false; }
            ready.countDown();
        }
    }
}

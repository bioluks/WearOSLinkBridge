package com.askingmeric.wearoslinkbridge;

import android.app.Application;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.os.IBinder;
import android.os.Parcel;
import android.os.Process;
import android.util.Log;
import dalvik.system.BaseDexClassLoader;
import io.github.libxposed.api.XposedModule;
import io.github.libxposed.api.XposedModuleInterface;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.Set;

/** Modern API102 entry point. Inactive sessions always preserve the original call. */
public final class ModuleHook extends XposedModule {
    private static final String IMPL = "org.microg.gms.wearable.WearableImpl";
    private static final String HANDLER = "org.microg.gms.wearable.MessageHandler";
    private final Set<Class<?>> installed = new HashSet<>();
    private final ThreadLocal<Object> incoming = new ThreadLocal<>();
    private volatile HookTransport transport;
    private volatile Object wearable;
    private volatile Method send;
    private volatile Method connected;
    private volatile Method connection;
    private volatile Context context;
    private String process;
    private ApplicationInfo module;
    private boolean whatsappHooked;
    private boolean gmsHost;
    private boolean whatsappHost;
    private TargetVector target;

    @Override public void onModuleLoaded(XposedModuleInterface.ModuleLoadedParam param) {
        process = param.getProcessName();
        module = getModuleApplicationInfo();
        gmsHost = HookTransport.GMS.equals(process) || process.startsWith(HookTransport.GMS + ":");
        whatsappHost = HookTransport.WHATSAPP.equals(process) || process.startsWith(HookTransport.WHATSAPP + ":");
        if (!gmsHost && !whatsappHost) return;
        log(Log.INFO, "WearLinkHook", "module_loaded api=" + getApiVersion() + " process=" + process);
        if (getApiVersion() < 102) { gmsHost = false; whatsappHost = false; return; }
        try {
            // Application.onCreate can be overridden; attach is inherited and runs before app code.
            Method attach = Application.class.getDeclaredMethod("attach", Context.class);
            deoptimize(attach);
            hook(attach).intercept(chain -> {
                Object result = chain.proceed();
                try { initialize((Context) chain.getThisObject()); }
                catch (Exception error) { report("application_context_not_ready", error); }
                return result;
            });
            if (gmsHost) {
                Method find = BaseDexClassLoader.class.getDeclaredMethod("findClass", String.class);
                hook(find).intercept(chain -> {
                    Object result = chain.proceed();
                    String name = (String) chain.getArg(0);
                    if (IMPL.equals(name) || HANDLER.equals(name)) {
                        try { install((Class<?>) result); }
                        catch (Exception error) { report("class_hook_failed", error); }
                    }
                    return result;
                });
            }
        } catch (Exception error) { report("initialization_hook_failed", error); }
    }

    @Override public void onPackageReady(XposedModuleInterface.PackageReadyParam param) {
        if (!gmsHost && !whatsappHost) return;
        String expected = gmsHost ? HookTransport.GMS : HookTransport.WHATSAPP;
        if (!expected.equals(param.getPackageName())) return;
        try {
            Context current = (Context) Class.forName("android.app.ActivityThread")
                    .getDeclaredMethod("currentApplication").invoke(null);
            if (current != null) initialize(current);
        } catch (Exception error) { report("application_fallback_unavailable", error); }
        try {
            if (whatsappHost) installWhatsapp();
            if (gmsHost) {
                for (String name : new String[]{HANDLER, IMPL}) {
                    try { install(Class.forName(name, false, param.getClassLoader())); }
                    catch (ClassNotFoundException ignored) { /* Stock GMS target has no microG classes. */ }
                }
            }
        } catch (Exception error) { report("package_hook_failed", error); }
    }

    private synchronized void initialize(Context candidate) throws Exception {
        if (transport != null) return;
        String expected = gmsHost ? HookTransport.GMS : HookTransport.WHATSAPP;
        if (!expected.equals(candidate.getPackageName())) return;
        if (candidate.getPackageManager().getApplicationInfo(expected, 0).uid != Process.myUid()) {
            throw new SecurityException("Wrong host UID");
        }
        // Do not let auxiliary GMS processes replace the main process's registered
        // target endpoint. A source host outside main initializes on WearableImpl.
        if (gmsHost && !HookTransport.GMS.equals(process) && wearable == null) return;
        context = candidate.getApplicationContext();
        if (context == null) context = candidate;
        if (gmsHost) {
            target = new TargetVector(context);
            transport = new HookTransport(context, module, true, message -> {
                HookTransport.Config config = transport.active();
                if (config == null) return new HookTransport.Outcome(8, -1);
                return "source".equals(config.role) ? deliverSource(message) : target.deliver(transport, message);
            }, config -> target.changed(config));
        } else {
            transport = new HookTransport(context, module, false, null, null);
        }
        report("local_transport_ready", null);
    }

    private synchronized void install(Class<?> type) throws Exception {
        if (!installed.add(type)) return;
        if (HANDLER.equals(type.getName())) {
            for (Method method : type.getDeclaredMethods()) {
                if (!"onRpcRequest".equals(method.getName()) || method.getParameterCount() != 1) continue;
                // ART may inline sendMessageReceived into this exact caller. Deoptimize
                // it before replacing the callee, and retain raw signature provenance.
                boolean deoptimized = deoptimize(method);
                hook(method).intercept(chain -> {
                    Object prior = incoming.get(); incoming.set(chain.getArg(0));
                    try { return chain.proceed(); }
                    finally { if (prior == null) incoming.remove(); else incoming.set(prior); }
                });
                log(Log.INFO, "WearLinkHook", "rpc_caller_hooked deoptimized=" + deoptimized);
            }
            return;
        }
        if (!IMPL.equals(type.getName())) return;
        Method outgoing = type.getDeclaredMethod("sendMessage", String.class, String.class, String.class, byte[].class);
        outgoing.setAccessible(true);
        Method activeConnection = type.getDeclaredMethod("getActiveConnection", String.class);
        activeConnection.setAccessible(true);
        Method isConnected = type.getDeclaredMethod("isConnected", String.class);
        isConnected.setAccessible(true);
        send = outgoing; connection = activeConnection; connected = isConnected;
        for (Constructor<?> constructor : type.getDeclaredConstructors()) {
            hook(constructor).intercept(chain -> {
                Object result = chain.proceed();
                Object instance = chain.getThisObject();
                wearable = instance;
                Field field = type.getDeclaredField("context"); field.setAccessible(true);
                initialize((Context) field.get(instance));
                return result;
            });
        }
        for (Method method : type.getDeclaredMethods()) {
            if (!"sendMessageReceived".equals(method.getName()) || method.getReturnType() != void.class) continue;
            Class<?>[] args = method.getParameterTypes();
            if ((args.length != 2 && args.length != 3) || args[0] != String.class
                    || (args.length == 3 && args[1] != String.class)) continue;
            deoptimize(method);
            hook(method).intercept(chain -> {
                boolean intercepted = false;
                try {
                    wearable = chain.getThisObject();
                    HookTransport local = transport;
                    HookTransport.Config config = local == null ? null : local.active();
                    if (config != null && "source".equals(config.role)
                            && HookTransport.WHATSAPP.equals(chain.getArg(0))) {
                        Object event = chain.getArg(args.length - 1);
                        Object raw = incoming.get();
                        String signature = args.length == 3 ? (String) chain.getArg(1)
                                : raw == null ? null : (String) field(raw, "signatureDigest");
                        String expected = local.whatsappDigest();
                        if (signature != null && expected != null && expected.equals(signature)) {
                            HookTransport.Message message = event(event);
                            if (HookTransport.REQUEST.equals(message.path) && live(wearable, message.node)) {
                                // Raw caller provenance also rules out redirects, other packages,
                                // and response-style RPCs reaching an obsolete microG callee.
                                boolean validRaw = raw == null ? args.length == 3
                                        : HookTransport.WHATSAPP.equals(field(raw, "packageName"))
                                        && expected.equals(field(raw, "signatureDigest"))
                                        && HookTransport.REQUEST.equals(field(raw, "path"));
                                if (validRaw) intercepted = local.submit(message, config,
                                        (status, id) -> report("source_request_result status=" + status, null));
                            }
                        }
                    }
                } catch (Exception error) { report("source_validation_failed", error); }
                if (!intercepted) return chain.proceed();
                report("source_request_intercepted", null);
                return null;
            });
            log(Log.INFO, "WearLinkHook", "source_delivery_hooked arity=" + args.length);
        }
    }

    private HookTransport.Message event(Object event) throws Exception {
        Class<?> type = event.getClass();
        String path = (String) type.getMethod("getPath").invoke(event);
        String node = (String) type.getMethod("getSourceNodeId").invoke(event);
        int id = (Integer) type.getMethod("getRequestId").invoke(event);
        byte[] data = (byte[]) type.getMethod("getData").invoke(event);
        return new HookTransport.Message(node, path, id, data == null ? new byte[0] : data.clone());
    }

    private boolean live(Object impl, String node) throws Exception {
        return impl != null && Boolean.TRUE.equals(connected.invoke(impl, node))
                && connection.invoke(impl, node) != null;
    }

    private HookTransport.Outcome deliverSource(HookTransport.Message message) throws Exception {
        if (!HookTransport.RESPONSE.equals(message.path)) throw new SecurityException("Wrong source path");
        Object impl = wearable;
        HookTransport.Config config = transport.refreshForReply();
        if (config == null || !"source".equals(config.role) || !message.node.equals(config.node)
                || !live(impl, message.node)) return new HookTransport.Outcome(4000, -1);
        int id = (Integer) send.invoke(impl, HookTransport.WHATSAPP, message.node, message.path, message.data);
        // microG returns -1 on unavailable link or actual write failure, never fake success.
        return new HookTransport.Outcome(id == -1 ? 4000 : 0, id);
    }

    private synchronized void installWhatsapp() throws Exception {
        if (whatsappHooked) return;
        Class<?> proxy = Class.forName("android.os.BinderProxy");
        Method transact = proxy.getDeclaredMethod("transact", int.class, Parcel.class, Parcel.class, int.class);
        deoptimize(transact);
        hook(transact).intercept(chain -> {
            if ((Integer) chain.getArg(0) != 12 || transport == null) return chain.proceed();
            Parcel original = (Parcel) chain.getArg(1);
            if (original == null || original.dataSize() > HookTransport.MAX_FRAME + 4096) return chain.proceed();
            Parcel copy = Parcel.obtain();
            IBinder callback = null;
            HookTransport.Message message = null;
            HookTransport.Config config = null;
            try {
                copy.appendFrom(original, 0, original.dataSize()); copy.setDataPosition(0);
                copy.enforceInterface(HookTransport.SERVICE);
                callback = copy.readStrongBinder();
                String node = copy.readString(); String path = copy.readString();
                if (HookTransport.RESPONSE.equals(path)) {
                    byte[] bytes = copy.createByteArray();
                    if (copy.dataAvail() == 0 && callback != null) {
                        config = transport.refreshForReply();
                        if (config != null && "target".equals(config.role) && "vector".equals(config.mode)
                                && node != null && node.equals(config.node)) {
                            message = new HookTransport.Message(node, path, -1, bytes == null ? new byte[0] : bytes);
                        }
                    }
                }
            } catch (Exception ignored) { /* Different descriptor or unrelated/malformed call: untouched. */ }
            finally { copy.recycle(); }
            if (message == null) return chain.proceed();
            Parcel reply = (Parcel) chain.getArg(2);
            int flags = (Integer) chain.getArg(3);
            if (reply == null && (flags & IBinder.FLAG_ONEWAY) == 0) return chain.proceed();
            final IBinder destination = callback;
            if (!transport.submit(message, config, (status, id) -> HookTransport.sendResult(destination, status, id))) {
                return chain.proceed();
            }
            if (reply != null) { reply.setDataPosition(0); reply.setDataSize(0); reply.writeNoException(); }
            report("target_reply_intercepted", null);
            return true;
        });
        whatsappHooked = true;
        report("whatsapp_binder_hooked", null);
    }

    private static Object field(Object object, String name) throws Exception {
        Field field = object.getClass().getField(name); return field.get(object);
    }

    private void report(String event, Throwable error) {
        log(Log.INFO, "WearLinkHook", event + (error == null ? "" : " " + error.getClass().getSimpleName()));
    }
}

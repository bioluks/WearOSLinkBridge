'use strict';

// Load after java-bridge.js, globalThis.Java=bridge, and root-only session config.
(function () {
    const config = globalThis.WEAR_LINK_CONFIG;
    delete globalThis.WEAR_LINK_CONFIG;
    if (!config || !/^[0-9a-f]{64}$/.test(config.token) || config.port !== 39194) {
        throw new Error('Invalid WearLink session configuration');
    }
    const MAGIC = 0x574c4231;
    const HELLO = 1, WATCH_MESSAGE = 2, RESULT = 4, STOP = 5, STATUS = 6;
    const LISTENER = 'com.google.android.gms.wearable.internal.IWearableListener';
    let socket = null;
    let stopping = false;
    let context = null;
    let connection = null;
    let listener = null;
    let bound = false;
    let writeChain = Promise.resolve();
    let Parcel, Base64;

    function write(op, id, value) {
        const json = JSON.stringify(value);
        if (json.length > 65536 || /[^\x00-\x7f]/.test(json)) return Promise.reject(new Error('Invalid frame'));
        const buffer = new ArrayBuffer(16 + json.length);
        const view = new DataView(buffer);
        view.setInt32(0, MAGIC); view.setInt32(4, op); view.setInt32(8, id); view.setInt32(12, json.length);
        const bytes = new Uint8Array(buffer, 16);
        for (let i = 0; i < json.length; i++) bytes[i] = json.charCodeAt(i);
        writeChain = writeChain.then(function () {
            if (stopping || socket === null) throw new Error('Transport unavailable');
            return socket.output.writeAll(buffer);
        });
        return writeChain;
    }

    async function read() {
        const header = await socket.input.readAll(16);
        if (header.byteLength !== 16) throw new Error('Truncated header');
        const view = new DataView(header);
        const length = view.getInt32(12);
        if (view.getInt32(0) !== MAGIC || length < 0 || length > 65536) throw new Error('Invalid frame');
        const bytes = new Uint8Array(await socket.input.readAll(length));
        if (bytes.length !== length) throw new Error('Truncated payload');
        let json = '';
        for (let i = 0; i < bytes.length; i++) {
            if (bytes[i] > 127) throw new Error('Non-ASCII message');
            json += String.fromCharCode(bytes[i]);
        }
        return { op: view.getInt32(4), id: view.getInt32(8), value: JSON.parse(json) };
    }

    function status(ready) {
        write(STATUS, 0, { state: ready ? 'listener-ready' : 'listener-error' }).catch(stop);
    }

    function stop() {
        if (stopping) return;
        stopping = true;
        Java.perform(function () {
            if (bound) {
                try { context.unbindService(connection); } catch (_) { }
                bound = false;
            }
            if (listener !== null) { listener.$dispose(); listener = null; }
            if (connection !== null) { connection.$dispose(); connection = null; }
            if (context !== null) { context.$dispose(); context = null; }
        });
        if (socket !== null) socket.close().catch(function () {});
    }

    function beginField(parcel, field) {
        parcel.writeInt(-65536 | field);
        parcel.writeInt(0);
        return parcel.dataPosition();
    }

    function endField(parcel, start) {
        const end = parcel.dataPosition();
        parcel.setDataPosition(start - 4);
        parcel.writeInt(end - start);
        parcel.setDataPosition(end);
    }

    function deliver(frame) {
        return new Promise(function (resolve, reject) {
            Java.perform(function () {
                const message = frame.value;
                let data = null;
                let code = 8;
                try {
                    if (stopping || listener === null) throw new Error('Listener unavailable');
                    if (typeof message.node !== 'string' || !/^[A-Za-z0-9_-]{1,128}$/.test(message.node) ||
                            message.path !== '/crscv3PairingRequest' || !Number.isInteger(message.requestId) ||
                            message.requestId < -2147483648 || message.requestId > 2147483647 ||
                            typeof message.data !== 'string') throw new Error('Invalid message');
                    const bytes = Base64.decode(message.data, 2);
                    if (bytes.length > 65536 || Base64.encodeToString(bytes, 2).toString() !== message.data) {
                        throw new Error('Invalid payload encoding');
                    }
                    data = Parcel.obtain();
                    data.writeInterfaceToken(LISTENER);
                    data.writeInt(1);
                    const object = beginField(data, 20293);
                    data.writeInt(262145); data.writeInt(1);
                    data.writeInt(262146); data.writeInt(message.requestId);
                    let field = beginField(data, 3); data.writeString(message.path); endField(data, field);
                    field = beginField(data, 4); data.writeByteArray(bytes); endField(data, field);
                    field = beginField(data, 5); data.writeString(message.node); endField(data, field);
                    endField(data, object);
                    // Wearable listener AIDL is one-way, as in TargetVector.
                    if (!listener.transact(2, data, null, 1)) throw new Error('Listener rejected event');
                    code = 0;
                } catch (_) {
                    code = 8;
                } finally {
                    if (data !== null) data.recycle();
                }
                write(RESULT, frame.id, { status: code, requestId: message.requestId }).then(resolve, reject);
            });
        });
    }

    function bind() {
        return new Promise(function (resolve, reject) {
            Java.perform(function () {
                try {
                    Parcel = Java.use('android.os.Parcel');
                    Base64 = Java.use('android.util.Base64');
                    const ActivityThread = Java.use('android.app.ActivityThread');
                    const app = ActivityThread.currentApplication();
                    if (app === null || app.getPackageName().toString() !== 'com.google.android.gms') {
                        throw new Error('Inject into the GMS main application process');
                    }
                    context = Java.retain(app.getApplicationContext());
                    const Connection = Java.registerClass({
                        name: 'com.askingmeric.wearoslinkbridge.GmsConnection' + Date.now(),
                        implements: [Java.use('android.content.ServiceConnection')],
                        methods: {
                            onServiceConnected: function (name, binder) {
                                if (stopping) return;
                                if (binder.getInterfaceDescriptor().toString() !== LISTENER) { status(false); return; }
                                if (listener !== null) listener.$dispose();
                                listener = Java.retain(binder);
                                status(true);
                            },
                            onServiceDisconnected: function () {
                                if (listener !== null) { listener.$dispose(); listener = null; }
                                status(false);
                            },
                            onNullBinding: function () { status(false); },
                            onBindingDied: function () {
                                if (listener !== null) { listener.$dispose(); listener = null; }
                                status(false);
                            }
                        }
                    });
                    connection = Java.retain(Connection.$new());
                    const intent = Java.use('android.content.Intent').$new('com.google.android.gms.wearable.BIND_LISTENER');
                    intent.setComponent(Java.use('android.content.ComponentName').$new('com.whatsapp',
                        'com.whatsapp.companiondevice.wearos.WearOsListenerService'));
                    bound = context.bindService(intent, connection, 1);
                    if (!bound) throw new Error('Listener binding refused');
                    resolve();
                } catch (error) { reject(error); }
            });
        });
    }

    async function run() {
        try {
            socket = await Socket.connect({ family: 'ipv4', host: '127.0.0.1', port: 39194 });
            await write(HELLO, 0, { token: config.token, role: 'gms' });
            config.token = '';
            const hello = await read();
            if (hello.op !== STATUS || hello.value.state !== 'authenticated' || hello.value.role !== 'gms') {
                throw new Error('Helper authentication failed');
            }
            await bind();
            while (!stopping) {
                const frame = await read();
                if (frame.op === STOP) { stop(); break; }
                if (frame.op !== WATCH_MESSAGE) throw new Error('Unexpected helper opcode');
                await deliver(frame);
            }
        } catch (_) { stop(); }
    }
    setImmediate(run);
}());

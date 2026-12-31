'use strict';

// Prepend java-bridge.js, `globalThis.Java = bridge;`, and a root-only generated
// `globalThis.WEAR_LINK_CONFIG = {token: <hex64>, port: 39194};` before loading.
// No payloads, account material, tokens or node identifiers are logged.
(function () {
    const config = globalThis.WEAR_LINK_CONFIG;
    delete globalThis.WEAR_LINK_CONFIG;
    if (!config || !/^[0-9a-f]{64}$/.test(config.token) || config.port !== 39194) {
        throw new Error('Invalid WearLink session configuration');
    }
    const MAGIC = 0x574c4231;
    const HELLO = 1, PHONE_MESSAGE = 3, RESULT = 4, STOP = 5, STATUS = 6;
    const RESPONSE_PATH = '/crscv3PairingResponse';
    const SERVICE = 'com.google.android.gms.wearable.internal.IWearableService';
    let connection = null;
    let active = false;
    let stopping = false;
    let watchNode = null;
    let nextId = 0;
    let original = null;
    let writeChain = Promise.resolve();
    const pending = new Map();
    let Parcel, Base64;

    function write(op, id, object) {
        // All accepted fields are ASCII: canonical base64, fixed paths and node IDs.
        const json = JSON.stringify(object);
        if (json.length > 65536 || /[^\x00-\x7f]/.test(json)) return Promise.reject(new Error('Invalid frame'));
        const buffer = new ArrayBuffer(16 + json.length);
        const view = new DataView(buffer);
        view.setInt32(0, MAGIC); view.setInt32(4, op); view.setInt32(8, id); view.setInt32(12, json.length);
        const bytes = new Uint8Array(buffer, 16);
        for (let i = 0; i < json.length; i++) bytes[i] = json.charCodeAt(i);
        writeChain = writeChain.then(function () {
            if (!connection || stopping) throw new Error('Transport unavailable');
            return connection.output.writeAll(buffer);
        });
        return writeChain;
    }

    async function read() {
        const header = await connection.input.readAll(16);
        if (header.byteLength !== 16) throw new Error('Truncated header');
        const view = new DataView(header);
        const length = view.getInt32(12);
        if (view.getInt32(0) !== MAGIC || length < 0 || length > 65536) throw new Error('Invalid frame');
        const body = new Uint8Array(await connection.input.readAll(length));
        if (body.length !== length) throw new Error('Truncated payload');
        let json = '';
        for (let i = 0; i < body.length; i++) {
            if (body[i] > 127) throw new Error('Non-ASCII control frame');
            json += String.fromCharCode(body[i]);
        }
        return { op: view.getInt32(4), id: view.getInt32(8), value: JSON.parse(json) };
    }

    function callbackResult(callback, status, requestId) {
        const data = Parcel.obtain();
        const reply = Parcel.obtain();
        try {
            data.writeInterfaceToken('com.google.android.gms.wearable.internal.IWearableCallbacks');
            data.writeInt(1);
            data.writeInt(-45243); // SafeParcelable object header 0xffff4f45.
            data.writeInt(24);
            data.writeInt(262145); data.writeInt(1);
            data.writeInt(262146); data.writeInt(status);
            data.writeInt(262147); data.writeInt(requestId);
            data.setDataPosition(0);
            if (!callback.transact(7, data, reply, 0)) throw new Error('Callback rejected result');
            reply.readException();
        } finally { reply.recycle(); data.recycle(); }
    }

    function finish(id, status, requestId) {
        const item = pending.get(id);
        if (!item) return;
        pending.delete(id);
        clearTimeout(item.timeout);
        Java.perform(function () {
            try { callbackResult(item.callback, status, requestId); }
            catch (_) { /* A caller may die while a delivery is in flight. */ }
            finally { item.callback.$dispose(); }
        });
    }

    function stop() {
        if (stopping) return;
        stopping = true;
        active = false;
        watchNode = null;
        for (const id of Array.from(pending.keys())) finish(id, 8, -1);
        Java.perform(function () { if (original !== null) original.implementation = null; });
        if (connection !== null) connection.close().catch(function () {});
    }

    async function transport() {
        try {
            connection = await Socket.connect({ family: 'ipv4', host: '127.0.0.1', port: 39194 });
            await write(HELLO, 0, { token: config.token, role: 'inject' });
            config.token = '';
            const hello = await read();
            if (hello.op !== STATUS || hello.value.state !== 'authenticated' || hello.value.role !== 'inject') {
                throw new Error('Helper authentication failed');
            }
            active = true;
            await write(STATUS, 0, { state: 'hook-ready' });
            while (!stopping) {
                const frame = await read();
                if (frame.op === STOP) { stop(); break; }
                if (frame.op === STATUS && frame.value.state === 'watch-node') {
                    const node = frame.value.node;
                    if (typeof node !== 'string' || !/^[A-Za-z0-9_-]{1,128}$/.test(node) ||
                            (watchNode !== null && watchNode !== node)) throw new Error('Invalid watch configuration');
                    watchNode = node;
                    await write(RESULT, frame.id, { status: 0, requestId: -1 });
                } else if (frame.op === RESULT) {
                    const status = frame.value.status;
                    const requestId = frame.value.requestId;
                    if (![0, 8, 4000].includes(status) || !Number.isInteger(requestId) ||
                            requestId < -2147483648 || requestId > 2147483647 || (status === 0 && requestId < 0)) {
                        throw new Error('Invalid delivery result');
                    }
                    finish(frame.id, status, requestId);
                } else throw new Error('Unexpected helper opcode');
            }
        } catch (_) {
            stop();
        }
    }

    Java.perform(function () {
        Parcel = Java.use('android.os.Parcel');
        Base64 = Java.use('android.util.Base64');
        const Proxy = Java.use('android.os.BinderProxy');
        original = Proxy.transact.overload('int', 'android.os.Parcel', 'android.os.Parcel', 'int');
        original.implementation = function (code, data, reply, flags) {
            if (!active || watchNode === null || code !== 12) return original.call(this, code, data, reply, flags);
            let descriptor;
            try { descriptor = this.getInterfaceDescriptor(); }
            catch (_) { return original.call(this, code, data, reply, flags); }
            if (descriptor === null || descriptor.toString() !== SERVICE) return original.call(this, code, data, reply, flags);
            const copy = Parcel.obtain();
            let callback = null, node = null, path = null, bytes = null;
            try {
                copy.appendFrom(data, 0, data.dataSize());
                copy.setDataPosition(0);
                copy.enforceInterface(SERVICE);
                callback = copy.readStrongBinder();
                node = copy.readString();
                path = copy.readString();
                bytes = copy.createByteArray();
            } catch (_) {
                return original.call(this, code, data, reply, flags);
            } finally { copy.recycle(); }
            if (node === null || node.toString() !== watchNode || path === null || path.toString() !== RESPONSE_PATH ||
                    callback === null || bytes === null) return original.call(this, code, data, reply, flags);

            // Retain only the callback, never caller Parcel references. Do not wait for
            // network I/O on the application's Binder thread or fabricate success.
            const retained = Java.retain(callback);
            const id = ++nextId;
            const message = bytes.length <= 65536 && pending.size < 32 ? {
                node: watchNode, path: RESPONSE_PATH, requestId: -1,
                data: Base64.encodeToString(bytes, 2).toString()
            } : null;
            if (reply !== null) {
                reply.setDataPosition(0);
                reply.writeNoException();
                reply.setDataPosition(0);
            }
            pending.set(id, { callback: retained, timeout: setTimeout(function () { finish(id, 8, -1); }, 11000) });
            setImmediate(function () {
                if (message === null || stopping) { finish(id, 8, -1); return; }
                write(PHONE_MESSAGE, id, message).catch(function () { finish(id, 8, -1); stop(); });
            });
            return true;
        };
        setImmediate(transport);
    });
}());

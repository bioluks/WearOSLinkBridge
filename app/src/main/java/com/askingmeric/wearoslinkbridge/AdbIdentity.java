package com.askingmeric.wearoslinkbridge;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.util.AtomicFile;

import org.bouncycastle.asn1.x500.X500Name;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.math.BigInteger;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.SecureRandom;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.Arrays;
import java.util.Date;

/** One locally generated ADB identity, never exported or backed up. */
final class AdbIdentity {
    final PrivateKey privateKey;
    final X509Certificate certificate;
    private static final int MAGIC = 0x574C4B31;

    private AdbIdentity(PrivateKey key, X509Certificate cert) {
        privateKey = key;
        certificate = cert;
    }

    static synchronized AdbIdentity load(Context context) throws Exception {
        if ((context.getApplicationInfo().flags & ApplicationInfo.FLAG_ALLOW_BACKUP) != 0) {
            throw new IOException("ADB identity requires allowBackup=false");
        }
        AtomicFile file = new AtomicFile(new File(context.getNoBackupFilesDir(), "adb-identity.bin"));
        if (file.getBaseFile().exists() || new File(file.getBaseFile() + ".bak").exists()) {
            try (DataInputStream in = new DataInputStream(file.openRead())) {
                if (in.readInt() != MAGIC) throw new IOException("Invalid ADB identity");
                byte[] encoded = readBlob(in);
                try {
                    PrivateKey key = KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(encoded));
                    X509Certificate cert = (X509Certificate) CertificateFactory.getInstance("X.509")
                            .generateCertificate(new java.io.ByteArrayInputStream(readBlob(in)));
                    if (in.read() != -1) throw new IOException("Trailing ADB identity data");
                    // Validate the pair with the standard signature implementation, not custom RSA.
                    java.security.Signature signature = java.security.Signature.getInstance("SHA256withRSA");
                    byte[] challenge = new byte[32];
                    new SecureRandom().nextBytes(challenge);
                    signature.initSign(key);
                    signature.update(challenge);
                    byte[] signed = signature.sign();
                    signature.initVerify(cert);
                    signature.update(challenge);
                    if (!signature.verify(signed)) throw new IOException("ADB identity key mismatch");
                    return new AdbIdentity(key, cert);
                } finally {
                    Arrays.fill(encoded, (byte) 0);
                }
            }
        }
        SecureRandom random = new SecureRandom();
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048, random);
        KeyPair pair = generator.generateKeyPair();
        X500Name name = new X500Name("CN=Wear OS Link Bridge");
        long now = System.currentTimeMillis();
        BouncyCastleProvider provider = new BouncyCastleProvider();
        X509Certificate cert = new JcaX509CertificateConverter().setProvider(provider).getCertificate(
                new JcaX509v3CertificateBuilder(name, new BigInteger(159, random).add(BigInteger.ONE),
                        new Date(now - 300_000L), new Date(now + 10L * 365 * 24 * 60 * 60 * 1000),
                        name, pair.getPublic()).build(new JcaContentSignerBuilder("SHA256withRSA")
                        .setProvider(provider).build(pair.getPrivate())));
        byte[] encoded = pair.getPrivate().getEncoded();
        FileOutputStream output = null;
        try {
            output = file.startWrite();
            android.system.Os.fchmod(output.getFD(), 0600);
            DataOutputStream out = new DataOutputStream(output);
            out.writeInt(MAGIC);
            out.writeInt(encoded.length);
            out.write(encoded);
            byte[] certificate = cert.getEncoded();
            out.writeInt(certificate.length);
            out.write(certificate);
            out.flush();
            file.finishWrite(output);
        } catch (Exception e) {
            if (output != null) file.failWrite(output);
            throw e;
        } finally {
            Arrays.fill(encoded, (byte) 0);
        }
        return new AdbIdentity(pair.getPrivate(), cert);
    }

    private static byte[] readBlob(DataInputStream in) throws IOException {
        int length = in.readInt();
        if (length < 1 || length > 16384) throw new IOException("Invalid ADB identity size");
        byte[] data = new byte[length];
        in.readFully(data);
        return data;
    }
}

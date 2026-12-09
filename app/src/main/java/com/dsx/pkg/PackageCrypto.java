package com.dsx.pkg;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import java.security.SecureRandom;

/** AES-256-GCM for package payloads: a random 96-bit nonce per package, and a tag that fails loudly if touched. */
public final class PackageCrypto {

    private static final int NONCE = 12;
    private static final int TAG_BITS = 128;

    private PackageCrypto() { }

    public static byte[] encrypt(byte[] plain, SecretKey key) throws PackageException {
        try {
            byte[] nonce = new byte[NONCE];
            new SecureRandom().nextBytes(nonce);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, nonce));
            byte[] body = c.doFinal(plain);
            byte[] out = new byte[NONCE + body.length];
            System.arraycopy(nonce, 0, out, 0, NONCE);
            System.arraycopy(body, 0, out, NONCE, body.length);
            return out;
        } catch (Exception e) {
            throw new PackageException(PackageException.Reason.IO, e);
        }
    }

    /** The same format as encrypt, written as a stream so a payload larger than memory can be sealed. */
    public static void encryptTo(java.io.InputStream plain, java.io.OutputStream out, SecretKey key)
            throws PackageException {
        try {
            byte[] nonce = new byte[NONCE];
            new SecureRandom().nextBytes(nonce);
            out.write(nonce);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, nonce));
            javax.crypto.CipherOutputStream cos = new javax.crypto.CipherOutputStream(new NonClosing(out), c);
            plain.transferTo(cos);
            cos.close();
        } catch (Exception e) {
            throw new PackageException(PackageException.Reason.IO, e);
        }
    }

    /** Leaves the stream underneath open, so a cipher can end without closing the file it writes into. */
    private static final class NonClosing extends java.io.FilterOutputStream {
        NonClosing(java.io.OutputStream out) { super(out); }
        @Override public void write(byte[] b, int off, int len) throws java.io.IOException { out.write(b, off, len); }
        @Override public void close() throws java.io.IOException { flush(); }
    }

    /** The same format as decrypt, read and written as streams so a large payload never sits in memory. */
    public static void decryptTo(java.io.InputStream blob, java.io.OutputStream out, SecretKey key)
            throws PackageException {
        try {
            byte[] nonce = new byte[NONCE];
            int got = blob.readNBytes(nonce, 0, NONCE);
            if (got != NONCE) throw new PackageException(PackageException.Reason.BAD_FORMAT);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, nonce));
            javax.crypto.CipherOutputStream cos = new javax.crypto.CipherOutputStream(new NonClosing(out), c);
            blob.transferTo(cos);
            cos.close();
        } catch (PackageException e) {
            throw e;
        } catch (Exception e) {
            throw new PackageException(PackageException.Reason.WRONG_KEY, e);
        }
    }

    public static byte[] decrypt(byte[] blob, SecretKey key) throws PackageException {
        if (blob == null || blob.length <= NONCE) throw new PackageException(PackageException.Reason.BAD_FORMAT);
        try {
            byte[] nonce = new byte[NONCE];
            System.arraycopy(blob, 0, nonce, 0, NONCE);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, nonce));
            return c.doFinal(blob, NONCE, blob.length - NONCE);
        } catch (javax.crypto.AEADBadTagException e) {
            // either the wrong key or a payload that was changed after it was written; both are refusals
            throw new PackageException(PackageException.Reason.WRONG_KEY, e);
        } catch (Exception e) {
            throw new PackageException(PackageException.Reason.IO, e);
        }
    }
}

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

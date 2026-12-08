package com.dsx.pkg;

import java.security.PublicKey;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

/**
 * The publisher keys this build trusts when it opens a package.
 *
 * Only public keys live here. The matching private keys are never in this source tree and never on a user's
 * machine: they belong to the publisher and are used by the packaging tool, not by RYXO at run time.
 */
public final class PublisherKeys {

    /**
     * RYXO official, Ed25519, 32-byte key, X.509 SubjectPublicKeyInfo.
     * Fingerprint: ceecfe14df63ea2c (first 16 hex of SHA-256 over the encoded key).
     */
    private static final String[] OFFICIAL = {
            "MCowBQYDK2VwAyEAmmB5oSDEnsh/ks9fYpS2KZCy9s87w54R5x3Tmf9Xo6w="
    };

    private PublisherKeys() { }

    private static List<PublicKey> cache;

    public static synchronized List<PublicKey> trusted() {
        if (cache != null) return cache;
        List<PublicKey> keys = new ArrayList<>();
        for (String b64 : OFFICIAL) {
            try {
                keys.add(RyxoPackage.publicKey(Base64.getDecoder().decode(b64)));
            } catch (Exception e) {
                // a key that cannot be read is not trusted; it must never widen access
            }
        }
        cache = List.copyOf(keys);
        return cache;
    }

    /** Short human-readable identifier for the official key, shown in the interface next to a verified package. */
    public static String officialFingerprint() {
        List<PublicKey> keys = trusted();
        return keys.isEmpty() ? "" : RyxoPackage.fingerprint(keys.get(0));
    }
}

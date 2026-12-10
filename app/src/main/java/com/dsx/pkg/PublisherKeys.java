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

    /**
     * SHA-256 fingerprints of publisher certificates this build trusts, as build-time constants.
     *
     * <p>A signed build record carries a certificate and is checked against the key inside it; trusting the
     * certificate's fingerprint is how a record signed by the release key is recognised with no property, no
     * environment variable and no file read at run time. Empty here means this build trusts no certificate by
     * fingerprint, and only the packaged keys below.
     */
    private static final String[] OFFICIAL_CERT_FINGERPRINTS = {
            // filled by the packaging step from the release certificate the publisher signs with
    };

    private PublisherKeys() { }

    private static List<PublicKey> cache;

    /**
     * Extra publisher keys, one base64 X.509 SubjectPublicKeyInfo per line, from the file named by
     * {@code -Ddsx.trustedKeysFile}.
     *
     * <p>This is how a test, or an operator with their own signing key, adds a key without editing the build. It is
     * read once and never from anywhere the peer can write: a process that can start this application with an extra
     * property can already replace its jar, so this widens nothing a same-user attacker did not already have.
     */
    private static final String EXTRA_PROPERTY = "dsx.trustedKeysFile";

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
        fingerprints = new ArrayList<>();
        String extra = System.getProperty(EXTRA_PROPERTY, "");
        if (!extra.isBlank() && harnessPresent()) {
            try {
                for (String line : java.nio.file.Files.readAllLines(java.nio.file.Path.of(extra.trim()))) {
                    String value = line.trim();
                    if (value.isBlank() || value.startsWith("#")) continue;
                    if (value.matches("[0-9a-fA-F]{64}")) {
                        // a fingerprint of an identity certificate: the form a record signed with its own key uses,
                        // where the key inside the certificate is what the fingerprint names
                        fingerprints.add(value.toLowerCase(java.util.Locale.ROOT));
                        continue;
                    }
                    keys.add(RyxoPackage.publicKey(Base64.getDecoder().decode(value)));
                }
            } catch (Exception e) {
                // a file that cannot be read adds nothing; it must never widen access
            }
        }
        cache = List.copyOf(keys);
        return List.copyOf(keys);
    }

    private static List<String> fingerprints = new ArrayList<>();

    /**
     * SHA-256 fingerprints of identity certificates this build trusts, from the same extra file.
     *
     * <p>A signed build record carries an X.509 certificate and is checked against the key inside it. Trusting the
     * fingerprint of that certificate is how an identity that is not one of the packaged publisher keys can still be
     * recognised as published: the fingerprint is over the certificate, so it pins the key and the certificate together.
     */
    public static synchronized List<String> trustedFingerprints() {
        if (cache == null) trusted();
        List<String> all = new ArrayList<>(List.of(OFFICIAL_CERT_FINGERPRINTS));
        all.addAll(fingerprints);
        return List.copyOf(all);
    }

    /** The pinned release key's SHA-256 over its SubjectPublicKeyInfo, 64 lowercase hex, as a build-time constant. */
    public static String pinnedFingerprint() {
        try {
            List<PublicKey> keys = trusted();
            return keys.isEmpty() ? "" : com.dsx.integration.BuildRecord.sha256(keys.get(0).getEncoded());
        } catch (Exception e) {
            return "";
        }
    }

    /** Whether a record's key fingerprint is one this build publishes: by the pinned key or a compiled-in pin. */
    public static boolean trustsFingerprint(String fingerprint) {
        if (fingerprint == null || fingerprint.isBlank()) return false;
        if (fingerprint.equalsIgnoreCase(pinnedFingerprint())) return true;
        for (String trusted : trustedFingerprints()) {
            if (trusted.equalsIgnoreCase(fingerprint)) return true;
        }
        return false;
    }

    /** Whether this build publishes this key, by its encoded bytes. The one predicate the trust half rests on. */
    public static boolean trustsKey(byte[] encoded) {
        for (PublicKey key : trusted()) {
            if (java.util.Arrays.equals(key.getEncoded(), encoded)) return true;
        }
        return false;
    }

    /**
     * Whether this run carries a test harness.
     *
     * <p>The extra keys are honoured only when it does. A shipped package has no harness class - the build leaves every
     * harness out of the jar - so a shipped build ignores the property entirely and trusts only the official key. A
     * property set by a local process can therefore add a key only to a run that is already a test run, which is the
     * only place the extra keys exist for.
     */
    private static boolean harnessPresent() {
        // The build-time flag, and nothing else. The previous version asked whether a test class could be loaded,
        // which is a question a shipped jar answers by containing the class - and it did, because this file named it,
        // and the exclusion step kept any class the product named. A name in shipped code is what put the harness in
        // the package. BuildFlags.TEST_BUILD is compiled in: a package built without DSX_TEST_BUILD has it false and
        // nothing a local process can do changes that.
        return com.dsx.core.BuildFlags.TEST_BUILD;
    }

    /** Forgets the cache, so a test can change {@code dsx.trustedKeysFile} and ask again. */
    public static synchronized void reload() {
        cache = null;
        fingerprints = new ArrayList<>();
    }

    /** Short human-readable identifier for the official key, shown in the interface next to a verified package. */
    public static String officialFingerprint() {
        List<PublicKey> keys = trusted();
        return keys.isEmpty() ? "" : RyxoPackage.fingerprint(keys.get(0));
    }
}

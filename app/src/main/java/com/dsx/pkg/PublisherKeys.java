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
     *
     * <p>Fingerprint: d065e95e3e648bc941e94c3a78c48c2adba4e6b8d529998be1b55d7a6003bc8d, SHA-256 over the encoded key.
     * Certificate fingerprint: e8d42c369ce83b14156a9649644afbac50bdacdd337e1e2157b8b96fd71aca68.
     * This is the one anchor. A record is trusted when the key it carries is these bytes, so there is no second
     * mechanism and no array a build step has to fill.
     *
     * <p>Second identity, cut with 2.5.4 on 23 December 2026. The first one (key fingerprint ae85471a..., certificate
     * a9e3e0ba..., valid from 10 December 2026) signed 2.5.3 and everything before it; its private half was destroyed
     * on the publisher's instruction after that cut, so no later package could present it again. Packages carrying the
     * old identity are still what the published 2.5.3 is, and a build carrying only this key does not recognise them
     * as published. That is the documented cost of a new identity, not an accident: docs/RELEASE-KEY-LIFECYCLE.md has
     * both fingerprints and what each one signed.
     */
    private static final String[] OFFICIAL = {
            "MCowBQYDK2VwAyEA/RwhQjeFb4ly5aj47EhEjZVMTcO47LLULCiJuTRj8fY="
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
     * SHA-256 fingerprints of identity certificates a test build was told to trust, from the extra file.
     *
     * <p>A signed build record carries an X.509 certificate and is checked against the key inside it. Trusting the
     * fingerprint of that certificate is how an identity that is not one of the packaged publisher keys can still be
     * recognised as published: the fingerprint is over the certificate, so it pins the key and the certificate together.
     */
    public static synchronized List<String> trustedFingerprints() {
        if (cache == null) trusted();
        return List.copyOf(fingerprints);
    }

    /** The pinned release key's SHA-256 over its SubjectPublicKeyInfo, 64 lowercase hex, as a build-time constant. */
    public static String pinnedFingerprint() {
        try {
            List<PublicKey> keys = trusted();
            // Its own digest: BuildRecord is cut from Lite and Max, and a NoClassDefFoundError is an Error, which
            // the callers' catch (Exception) would not hold.
            if (keys.isEmpty()) return "";
            byte[] d = java.security.MessageDigest.getInstance("SHA-256").digest(keys.get(0).getEncoded());
            StringBuilder b = new StringBuilder();
            for (byte x : d) b.append(String.format("%02x", x));
            return b.toString();
        } catch (Exception e) {
            return "";
        }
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

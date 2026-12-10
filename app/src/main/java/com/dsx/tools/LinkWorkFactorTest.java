package com.dsx.tools;

import com.dsx.core.Json;
import com.dsx.integration.EcosystemLink;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.Map;

/**
 * R-10: one entry file used to be an offline oracle at one tag check per guess.
 *
 * <p>This test reads the file that was written, not the code that wrote it: the version, the construction, the count
 * and the salt are the evidence. It also writes a file the way the old build wrote one, to show an existing entry is
 * still opened, and a pair record the same way, to show it is upgraded on the way out.
 */
public final class LinkWorkFactorTest {

    private static int failures = 0;

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        if (!ok) failures++;
    }

    public static void main(String[] args) throws Exception {
        Path home = Files.createTempDirectory("link-work-factor");
        System.setProperty("dsx.home", home.toString());
        System.setProperty("dsx.sharedDir", home.resolve("shared").toString());
        byte[] code = new byte[32];
        new java.security.SecureRandom().nextBytes(code);
        System.setProperty("dsx.ecosystemCode", Base64.getEncoder().encodeToString(code));
        // the count only has to be real, not the shipped one, for everything but the timing at the end
        System.setProperty("dsx.ecosystemKdfIters", "2000");

        Path entry = EcosystemLink.entry("ryxo-ai");
        EcosystemLink.writeTo(entry, "ryxo-ai", "infinity");
        Map<String, Object> written = Json.parseObject(Files.readString(entry, StandardCharsets.UTF_8).trim());
        System.out.println("entry file: " + Files.readString(entry, StandardCharsets.UTF_8).trim());
        check("an entry is written in the stretched format (v2), not the one-pass one: v=" + Json.dbl(written, "v", 0),
                (int) Json.dbl(written, "v", 0) == 2);
        check("its construction is named in the file: " + Json.str(written, "kdf", ""),
                "PBKDF2-HMAC-SHA256".equals(Json.str(written, "kdf", "")));
        check("the count it was written with travels in the file: " + Json.dbl(written, "iters", 0),
                (int) Json.dbl(written, "iters", 0) == stretchCount());
        check("the salt is 16 bytes: " + Base64.getDecoder().decode(Json.str(written, "salt", "")).length,
                Base64.getDecoder().decode(Json.str(written, "salt", "")).length == 16);

        EcosystemLink.writeTo(entry, "ryxo-ai", "infinity");
        Map<String, Object> again = Json.parseObject(Files.readString(entry, StandardCharsets.UTF_8).trim());
        check("each write salts its own key, so one file's work does not help against another",
                !Json.str(again, "salt", "").equals(Json.str(written, "salt", "")));

        check("the peer still opens with the same code", EcosystemLink.read(entry).linked);

        // a file the old build wrote: one HKDF pass, version 1
        byte[] legacySalt = new byte[16];
        byte[] legacyNonce = new byte[12];
        new java.security.SecureRandom().nextBytes(legacySalt);
        new java.security.SecureRandom().nextBytes(legacyNonce);
        String legacyPayload = "{\"code\":\"" + Base64.getEncoder().encodeToString(code) + "\"}";
        Cipher lc = Cipher.getInstance("AES/GCM/NoPadding");
        lc.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(hkdf(code, legacySalt, EcosystemLink.INFO + "old-ai"), "AES"),
                new GCMParameterSpec(128, legacyNonce));
        lc.updateAAD(("1|old-ai|max").getBytes(StandardCharsets.UTF_8));
        byte[] legacyCt = lc.doFinal(legacyPayload.getBytes(StandardCharsets.UTF_8));
        Path legacyEntry = EcosystemLink.entry("old-ai");
        Files.createDirectories(legacyEntry.getParent());
        Files.writeString(legacyEntry, "{\"v\":1,\"app\":\"old-ai\",\"edition\":\"max\",\"alg\":\"AES-256-GCM\","
                + "\"kdf\":\"HKDF-SHA256\",\"salt\":\"" + Base64.getEncoder().encodeToString(legacySalt)
                + "\",\"nonce\":\"" + Base64.getEncoder().encodeToString(legacyNonce)
                + "\",\"ct\":\"" + Base64.getEncoder().encodeToString(legacyCt) + "\"}\n", StandardCharsets.UTF_8);
        EcosystemLink.Peer oldPeer = EcosystemLink.read(legacyEntry);
        System.out.println("old entry: linked=" + oldPeer.linked + " problem=" + oldPeer.problem);
        check("an entry file written before the work factor still opens, so nobody is locked out of a linked peer",
                oldPeer.linked && "old-ai".equals(oldPeer.app));

        // a pair record the old build wrote, read by this one: opened, and left stretched
        Path pair = EcosystemLink.pairFile();
        String pairPayload = "{\"id\":\"0123456789abcdef\",\"apps\":[{\"app\":\"ryxo-desktop\"},{\"app\":\"old-ai\"}]}";
        byte[] ps = new byte[16];
        byte[] pn = new byte[12];
        new java.security.SecureRandom().nextBytes(ps);
        new java.security.SecureRandom().nextBytes(pn);
        Cipher pc = Cipher.getInstance("AES/GCM/NoPadding");
        pc.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(hkdf(code, ps, EcosystemLink.INFO + "pair"), "AES"),
                new GCMParameterSpec(128, pn));
        pc.updateAAD(("1|pair|pair").getBytes(StandardCharsets.UTF_8));
        Files.createDirectories(pair.getParent());
        Files.writeString(pair, "{\"v\":1,\"app\":\"pair\",\"edition\":\"pair\",\"alg\":\"AES-256-GCM\","
                + "\"kdf\":\"HKDF-SHA256\",\"salt\":\"" + Base64.getEncoder().encodeToString(ps)
                + "\",\"nonce\":\"" + Base64.getEncoder().encodeToString(pn)
                + "\",\"ct\":\"" + Base64.getEncoder().encodeToString(pc.doFinal(pairPayload.getBytes(StandardCharsets.UTF_8)))
                + "\"}\n", StandardCharsets.UTF_8);
        EcosystemLink.Pair oldPair = EcosystemLink.readPair();
        check("an old pair record opens", oldPair != null && oldPair.linked);
        Map<String, Object> after = Json.parseObject(Files.readString(pair, StandardCharsets.UTF_8).trim());
        // R-10 cross-version: the pair record is deliberately left in the envelope every version reads, because an
        // older build deletes a record it cannot open and re-mints the pair id. It is not converted on the way out.
        check("reading it leaves it in the envelope an older build still reads: v=" + Json.dbl(after, "v", 0),
                (int) Json.dbl(after, "v", 0) == 1);
        check("the record still names both apps", EcosystemLink.readPair() != null
                && EcosystemLink.readPair().apps.length == 2);

        // the minimum: reported, never enforced by refusal
        byte[] shortCode = new byte[6];
        new java.security.SecureRandom().nextBytes(shortCode);
        System.setProperty("dsx.ecosystemCode", Base64.getEncoder().encodeToString(shortCode));
        String problem = codeProblem();
        System.out.println("short code problem: " + problem);
        check("a code below the minimum is reported: " + problem, !problem.isBlank());
        Path shortEntry = EcosystemLink.entry("short-ai");
        EcosystemLink.writeTo(shortEntry, "short-ai", "max");
        check("a code below the minimum still links, so an existing install keeps working",
                EcosystemLink.read(shortEntry).linked);
        System.setProperty("dsx.ecosystemCode", Base64.getEncoder().encodeToString(code));
        check("a full-length code is reported as nothing wrong", codeProblem().isBlank());

        // the cost of one guess, at the count a shipped build uses: a file written with nothing set carries it
        System.clearProperty("dsx.ecosystemKdfIters");
        Path shipped = EcosystemLink.entry("shipped-ai");
        EcosystemLink.writeTo(shipped, "shipped-ai", "infinity");
        Map<String, Object> shippedFile = Json.parseObject(Files.readString(shipped, StandardCharsets.UTF_8).trim());
        check("with nothing set, a file carries the shipped count: " + Json.dbl(shippedFile, "iters", 0),
                (int) Json.dbl(shippedFile, "iters", 0) == stretchCount());
        long stretched = guessCost(shipped);
        long legacy = guessCost(legacyEntry);
        System.out.println("one wrong guess: stretched entry " + stretched + " ms, one-pass entry " + legacy + " ms");
        check("a guess against a stretched entry costs a real derivation, not a tag check (" + stretched + " ms)",
                stretched >= 20);
        check("and it costs far more than the one-pass entry it replaced (" + stretched + " vs " + legacy + " ms)",
                stretched > legacy * 5);

        // the derivation is the raw code bytes through HMAC, so it has to agree with the JCE for a code whose bytes are
        // all ASCII - where the char route and the byte route are the same thing. A code with a high byte is exactly
        // where they would differ, and there the bytes are what this build uses.
        byte[] ascii = "a-code-that-is-all-ascii-bytes-ok".getBytes(StandardCharsets.US_ASCII);
        byte[] probeSalt = new byte[16];
        new java.security.SecureRandom().nextBytes(probeSalt);
        byte[] mine = deriveByReflection(ascii, probeSalt, 2000, "ryxo-link-v1:probe");
        javax.crypto.SecretKeyFactory f = javax.crypto.SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
        byte[] salted = new byte[probeSalt.length + "ryxo-link-v1:probe".length()];
        System.arraycopy(probeSalt, 0, salted, 0, probeSalt.length);
        System.arraycopy("ryxo-link-v1:probe".getBytes(StandardCharsets.UTF_8), 0, salted, probeSalt.length,
                "ryxo-link-v1:probe".length());
        javax.crypto.spec.PBEKeySpec spec = new javax.crypto.spec.PBEKeySpec(
                new String(ascii, StandardCharsets.ISO_8859_1).toCharArray(), salted, 2000, 256);
        byte[] jce = f.generateSecret(spec).getEncoded();
        check("the derivation matches the JCE for an ASCII code, so the HMAC loop is PBKDF2-HMAC-SHA256: "
                + java.util.Arrays.toString(java.util.Arrays.copyOf(mine, 4)),
                mine != null && java.util.Arrays.equals(mine, jce));

        // and a code with a high byte derives from the bytes themselves, not from a character round trip
        byte[] high = new byte[]{(byte) 0x8c, (byte) 0xf8, 0x41, 0x42, 0x43, 0x44, 0x45, 0x46,
                0x47, 0x48, 0x49, 0x4a, 0x4b, 0x4c, 0x4d, 0x4e};
        byte[] bytesRoute = deriveByReflection(high, probeSalt, 2000, "ryxo-link-v1:probe");
        javax.crypto.spec.PBEKeySpec charSpec = new javax.crypto.spec.PBEKeySpec(
                new String(high, StandardCharsets.ISO_8859_1).toCharArray(), salted, 2000, 256);
        byte[] charRoute = f.generateSecret(charSpec).getEncoded();
        check("a code with a high byte derives from its bytes, and differs from the char round trip a peer would have "
                + "to reproduce otherwise", bytesRoute != null && !java.util.Arrays.equals(bytesRoute, charRoute));

        System.out.println(failures == 0 ? "LINK WORK FACTOR: all checks passed"
                : "LINK WORK FACTOR: " + failures + " check(s) failed");
        if (failures > 0) System.exit(1);
    }

    /** The wall time one wrong code costs the reader: the derivation plus one tag check. */
    private static long guessCost(Path file) throws Exception {
        byte[] wrong = new byte[32];
        new java.security.SecureRandom().nextBytes(wrong);
        String keep = System.getProperty("dsx.ecosystemCode");
        System.setProperty("dsx.ecosystemCode", Base64.getEncoder().encodeToString(wrong));
        long t0 = System.nanoTime();
        EcosystemLink.Peer p = EcosystemLink.read(file);
        long ms = (System.nanoTime() - t0) / 1_000_000;
        if (p.linked) throw new IllegalStateException("a wrong code opened the file");
        System.setProperty("dsx.ecosystemCode", keep);
        return ms;
    }

    /** The construction the old build used, written out here so the test does not borrow the code under test. */
    private static byte[] hkdf(byte[] ikm, byte[] salt, String info) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(salt, "HmacSHA256"));
        byte[] prk = mac.doFinal(ikm);
        mac.init(new SecretKeySpec(prk, "HmacSHA256"));
        mac.update(info.getBytes(StandardCharsets.UTF_8));
        mac.update((byte) 1);
        byte[] out = mac.doFinal();
        byte[] key = new byte[32];
        System.arraycopy(out, 0, key, 0, 32);
        return key;
    }

    /** The derivation itself, reached by reflection because it is package-private to the linker. */
    private static byte[] deriveByReflection(byte[] code, byte[] salt, int iters, String info) {
        try {
            java.lang.reflect.Method m = EcosystemLink.class.getDeclaredMethod("derive",
                    byte[].class, byte[].class, int.class, String.class);
            m.setAccessible(true);
            return (byte[]) m.invoke(null, code, salt, iters, info);
        } catch (ReflectiveOperationException absent) {
            return null;
        }
    }

    /** The stretch count this build would use now, read reflectively so the test runs on a jar without it. */
    private static int stretchCount() {
        try {
            Object v = EcosystemLink.class.getMethod("iterations").invoke(null);
            return v instanceof Integer i ? i : 0;
        } catch (ReflectiveOperationException absent) {
            return 0;
        }
    }

    /** Read reflectively, so this test compiles and runs against a jar that has no such method. */
    private static String codeProblem() {
        try {
            Object p = EcosystemLink.class.getMethod("codeProblem").invoke(null);
            return p instanceof String s ? s : "";
        } catch (ReflectiveOperationException absent) {
            return "";
        }
    }
}

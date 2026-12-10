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
 * R-10 across versions: a Desktop update on its own must not cost the pairing, and a record this build cannot read
 * must survive.
 *
 * <p>The old build's rule is the thing to design around: its sync() reads the pair record, and a record it cannot open
 * is "not linked", and a record that is not linked is deleted and re-minted with a new id. So the record this build
 * writes has to be one an older build still opens, and a record this build cannot open has to be left alone. Both are
 * checked here by reading the bytes, and the old construction is written out in this file so the check does not borrow
 * the code under test.
 */
public final class R10CrossVersionTest {

    private static int failures = 0;

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        if (!ok) failures++;
    }

    public static void main(String[] args) throws Exception {
        Path home = Files.createTempDirectory("r10-cross-version");
        System.setProperty("dsx.home", home.toString());
        System.setProperty("dsx.sharedDir", home.resolve("shared").toString());
        System.setProperty("dsx.ecosystemKdfIters", "2000");
        byte[] code = new byte[32];
        new java.security.SecureRandom().nextBytes(code);
        System.setProperty("dsx.ecosystemCode", Base64.getEncoder().encodeToString(code));

        // 1. independent update: this build writes its entry and the pair, and the pair record is in the form an older
        // build reads, verified here with the old construction.
        EcosystemLink.writeTo(EcosystemLink.entry("ryxo-ai"), "ryxo-ai", "infinity");
        EcosystemLink.Pair made = EcosystemLink.sync("ryxo-desktop", "infinity", "2.0.0");
        check("this build makes a pair with a peer that is there", made.linked);
        Path pair = EcosystemLink.pairFile();
        Map<String, Object> onDisk = Json.parseObject(Files.readString(pair, StandardCharsets.UTF_8).trim());
        check("the pair record is in the format an older build reads: v=" + Json.dbl(onDisk, "v", 0),
                (int) Json.dbl(onDisk, "v", 0) == 1);
        String oldBuildSaw = openAsOldBuild(Files.readString(pair, StandardCharsets.UTF_8).trim(), code);
        check("an older build opens it and finds the pair linked, so its sync does not delete it: " + oldBuildSaw,
                oldBuildSaw.startsWith("linked"));
        String oldId = oldBuildSaw.contains("|") ? oldBuildSaw.split("\\|", 2)[1] : "";
        check("and the pair id an older build reads is the one this build wrote: " + oldId,
                oldId.equals(made.id));

        // 2. version mismatch: a peer entry from a newer build is named, not read as "no peer", and nothing is erased.
        Path newer = EcosystemLink.entry("future-ai");
        Files.createDirectories(newer.getParent());
        Files.writeString(newer, "{\"v\":3,\"app\":\"future-ai\",\"edition\":\"max\",\"alg\":\"AES-256-GCM\","
                + "\"kdf\":\"something-new\",\"salt\":\"" + Base64.getEncoder().encodeToString(new byte[16])
                + "\",\"nonce\":\"" + Base64.getEncoder().encodeToString(new byte[12])
                + "\",\"ct\":\"AAAA\"}\n", StandardCharsets.UTF_8);
        byte[] before = Files.readAllBytes(newer);
        EcosystemLink.Peer future = EcosystemLink.read(newer);
        System.out.println("a newer peer entry reads as: " + future.problem);
        check("an entry written by a newer build is named as such, not called corrupt: " + future.problem,
                !future.linked && future.problem.contains("newer build"));
        check("and that file is left exactly as it was", java.util.Arrays.equals(before, Files.readAllBytes(newer)));
        check("the pair record survives a peer this build cannot read", Files.exists(pair));

        // 3. failed migration and recovery: a record this build cannot open is kept, and a later write keeps a copy of
        // it before replacing it.
        Files.writeString(pair, "{\"v\":9,\"app\":\"pair\",\"edition\":\"pair\",\"ct\":\"broken\"}\n",
                StandardCharsets.UTF_8);
        byte[] unreadable = Files.readAllBytes(pair);
        EcosystemLink.Pair broken = EcosystemLink.readPair();
        System.out.println("an unreadable pair record reads as: " + broken.problem);
        check("a pair record this build cannot open is reported, not linked", broken != null && !broken.linked);
        EcosystemLink.Pair afterSync = EcosystemLink.sync("ryxo-desktop", "infinity", "2.0.0");
        check("a sync with a peer present makes a new pair over it", afterSync.linked);
        Path backup = pair.resolveSibling(pair.getFileName() + ".bak");
        check("and the record it could not read is kept beside it: " + backup,
                Files.isRegularFile(backup) && java.util.Arrays.equals(unreadable, Files.readAllBytes(backup)));

        // 4. restart: a record written in this format opens on a later run, and a stray temporary file from an
        // interrupted write changes nothing.
        Files.writeString(pair.resolveSibling("pair.json.tmp123"), "half a record", StandardCharsets.UTF_8);
        EcosystemLink.Pair restarted = EcosystemLink.readPair();
        check("after a restart the record still opens, with a stray temporary file beside it",
                restarted != null && restarted.linked);
        check("and the pair still names both apps", restarted != null && restarted.apps.length == 2);

        // 5. an entry file this build wrote is still readable by this build, and a v1 entry is still readable too.
        check("the entry this build wrote opens", EcosystemLink.read(EcosystemLink.entry("ryxo-ai")).linked);
        Path oldEntry = EcosystemLink.entry("old-ai");
        Files.writeString(oldEntry, v1Entry(code, "old-ai", "max"), StandardCharsets.UTF_8);
        check("an entry written before the work factor still opens, so an update alone keeps the peer",
                EcosystemLink.read(oldEntry).linked);

        System.setProperty("dsx.ecosystemCode", Base64.getEncoder().encodeToString(new byte[32]));
        check("a rotated code leaves the record in place rather than erasing it",
                !EcosystemLink.sync("ryxo-desktop", "infinity", "2.0.0").linked && Files.exists(pair));

        System.out.println(failures == 0 ? "R-10 CROSS-VERSION: all checks passed"
                : "R-10 CROSS-VERSION: " + failures + " check(s) failed");
        if (failures > 0) System.exit(1);
    }

    /** Opens a record the way the build before the work factor opened it: one HKDF pass, v1 in the envelope. */
    private static String openAsOldBuild(String json, byte[] code) {
        try {
            Map<String, Object> m = Json.parseObject(json.trim());
            if ((int) Json.dbl(m, "v", 0) != 1) return "not v1";
            String app = Json.str(m, "app", "");
            String edition = Json.str(m, "edition", "");
            byte[] salt = Base64.getDecoder().decode(Json.str(m, "salt", ""));
            byte[] nonce = Base64.getDecoder().decode(Json.str(m, "nonce", ""));
            byte[] ct = Base64.getDecoder().decode(Json.str(m, "ct", ""));
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, new SecretKeySpec(hkdf(code, salt, EcosystemLink.INFO + app), "AES"),
                    new GCMParameterSpec(128, nonce));
            c.updateAAD(("1|" + app + "|" + edition).getBytes(StandardCharsets.UTF_8));
            String plain = new String(c.doFinal(ct), StandardCharsets.UTF_8);
            String id = Json.str(Json.parseObject(plain), "id", "");
            return id.isBlank() ? "opened with no id" : "linked|" + id;
        } catch (Exception e) {
            return "refused: " + e.getClass().getSimpleName();
        }
    }

    /** A v1 entry, written the way the build before the work factor wrote one. */
    private static String v1Entry(byte[] code, String app, String edition) throws Exception {
        byte[] salt = new byte[16];
        byte[] nonce = new byte[12];
        new java.security.SecureRandom().nextBytes(salt);
        new java.security.SecureRandom().nextBytes(nonce);
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(hkdf(code, salt, EcosystemLink.INFO + app), "AES"),
                new GCMParameterSpec(128, nonce));
        c.updateAAD(("1|" + app + "|" + edition).getBytes(StandardCharsets.UTF_8));
        byte[] ct = c.doFinal(("{\"code\":\"" + Base64.getEncoder().encodeToString(code) + "\"}")
                .getBytes(StandardCharsets.UTF_8));
        return "{\"v\":1,\"app\":\"" + app + "\",\"edition\":\"" + edition + "\",\"alg\":\"AES-256-GCM\","
                + "\"kdf\":\"HKDF-SHA256\",\"salt\":\"" + Base64.getEncoder().encodeToString(salt)
                + "\",\"nonce\":\"" + Base64.getEncoder().encodeToString(nonce)
                + "\",\"ct\":\"" + Base64.getEncoder().encodeToString(ct) + "\"}\n";
    }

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
}

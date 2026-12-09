package com.dsx.tools;

import com.dsx.pkg.LaunchHandshake;
import com.dsx.pkg.LocalKeyProvider;
import com.dsx.pkg.PackageSignature;
import com.dsx.pkg.RyxoPackage;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Headless checks for the launcher handshake: a real package, a real key, and the refusals. */
public final class LaunchHandshakeTest {

    private static int checks = 0;
    private static int failures = 0;

    private static void check(String what, boolean ok) {
        checks++;
        if (!ok) { failures++; System.out.println("FAIL " + what); }
    }

    private static void eq(String what, Object expected, Object actual) {
        checks++;
        boolean ok = expected == null ? actual == null : expected.equals(actual);
        if (!ok) { failures++; System.out.println("FAIL " + what + " expected=" + expected + " actual=" + actual); }
    }

    public static void main(String[] args) throws Exception {
        Path dir = Files.createTempDirectory("ryxo-handshake");
        KeyPair publisher = PackageSignature.generate();
        LocalKeyProvider install = new LocalKeyProvider(dir.resolve("install.key"));

        Map<String, Object> component = new LinkedHashMap<>();
        component.put("id", "a");
        component.put("name", "A theme");
        component.put("kind", "theme");
        component.put("required", true);
        Map<String, Object> manifest = new LinkedHashMap<>();
        manifest.put("packageId", "pkg-test-1");
        manifest.put("name", "Test package");
        manifest.put("version", "1.0.0");
        Map<String, Object> pub = new LinkedHashMap<>();
        pub.put("name", "Test publisher");
        manifest.put("publisher", pub);
        manifest.put("components", List.of(component));

        Map<String, byte[]> files = new LinkedHashMap<>();
        files.put("a", "theme bytes".getBytes(StandardCharsets.UTF_8));
        Path pkg = dir.resolve("test.ryxotheme");
        RyxoPackage.write(pkg, manifest, files, install.key(), publisher.getPrivate());

        LaunchHandshake.Result good = LaunchHandshake.verify(pkg, List.of(publisher.getPublic()), install, "2.0.0", "linux");
        check("a real package passes", good.ok);
        eq("the package id comes back", "pkg-test-1", good.packageId);
        eq("the component count comes back", 1, good.components);
        check("the chain has every step", good.steps.size() >= 5);
        check("the summary names the publisher", good.summary().contains("Test publisher"));
        for (LaunchHandshake.Step s : good.steps) check("step passed: " + s.name, s.ok);

        LaunchHandshake.Result noKeys = LaunchHandshake.verify(pkg, List.of(), install, "2.0.0", "linux");
        check("no trusted key refuses", !noKeys.ok);
        check("the refusal says why", noKeys.refusal.contains("no trusted publisher key"));
        check("nothing was opened without a key", noKeys.steps.size() == 1);

        KeyPair stranger = PackageSignature.generate();
        LaunchHandshake.Result foreign = LaunchHandshake.verify(pkg, List.of(stranger.getPublic()), install, "2.0.0", "linux");
        check("a stranger's key refuses", !foreign.ok);
        check("the refusal names the signature", foreign.refusal.toLowerCase(java.util.Locale.ROOT).contains("publisher"));

        LaunchHandshake.Result wrongVersion = LaunchHandshake.verify(pkg, List.of(publisher.getPublic()), install, "2.0.0", "windows");
        check("a package for another platform is not refused when it says any", wrongVersion.ok);

        byte[] bytes = Files.readAllBytes(pkg);
        int middle = bytes.length / 2;
        for (int i = middle; i < middle + 24; i++) bytes[i] = (byte) (bytes[i] ^ 0x5A);
        Path tampered = dir.resolve("tampered.ryxotheme");
        Files.write(tampered, bytes);
        LaunchHandshake.Result bad = LaunchHandshake.verify(tampered, List.of(publisher.getPublic()), install, "2.0.0", "linux");
        check("a tampered file is refused", !bad.ok);
        check("the refusal says something specific", !bad.refusal.isBlank());

        LaunchHandshake.Result missing = LaunchHandshake.verify(dir.resolve("absent.ryxotheme"),
                List.of(publisher.getPublic()), install, "2.0.0", "linux");
        check("a missing file is refused, not thrown", !missing.ok);

        System.out.println(failures == 0
                ? "ALL PASS (" + checks + " checks)"
                : failures + " FAILURES of " + checks + " checks");
        if (failures != 0) System.exit(1);
    }
}

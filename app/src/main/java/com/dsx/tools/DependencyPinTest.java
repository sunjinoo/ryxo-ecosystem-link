package com.dsx.tools;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Checks that the versions packaging pins are the versions the dependencies actually need, and that the jars a build
 * compiles against are the ones the pin names.
 *
 * <p>The defect this would have caught: build-ci.sh pinned JNA 5.14.0 while oshi-core 6.6.5 calls
 * {@code Kernel32.IsProcessorFeaturePresent}, which only exists from jna-platform 5.15.0. Every non-Windows platform
 * built and ran; Infinity on Windows died with NoSuchMethodError the moment OSHI read the processor. A build that
 * passes is not a build that starts, so the pins are checked against the dependency's own metadata and classes here
 * rather than trusted.
 */
public final class DependencyPinTest {

    private static int failures;

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        if (!ok) failures++;
    }

    /** The version pins declared at the top of packaging/build-ci.sh. */
    private static Map<String, String> pins() throws Exception {
        Map<String, String> out = new LinkedHashMap<>();
        Pattern p = Pattern.compile("^([A-Z0-9_]+_VER)=(\\S+)(\\s+#.*)?$");
        for (String line : Files.readAllLines(Path.of("packaging/build-ci.sh"))) {
            Matcher m = p.matcher(line.trim());
            if (m.matches()) out.put(m.group(1), m.group(2));
        }
        return out;
    }

    /** Artifact id -> file prefix, for the jars the build compiles and ships against. */
    private static Map<String, String> artifacts() {
        Map<String, String> out = new LinkedHashMap<>();
        out.put("jna", "jna-");
        out.put("jna-platform", "jna-platform-");
        out.put("oshi-core", "oshi-core-");
        out.put("sqlite-jdbc", "sqlite-jdbc-");
        out.put("slf4j-api", "slf4j-api-");
        return out;
    }

    private static boolean inJar(Path jar, String entry, String needle) throws Exception {
        try (ZipFile z = new ZipFile(jar.toFile())) {
            ZipEntry e = z.getEntry(entry);
            if (e == null) return false;
            try (InputStream in = z.getInputStream(e)) {
                return new String(in.readAllBytes(), StandardCharsets.ISO_8859_1).contains(needle);
            }
        }
    }

    /** The version of {@code artifactId} a dependency's published pom declares, or null when it declares none. */
    private static String declaredVersion(Path jar, String pomEntry, String artifactId) throws Exception {
        try (ZipFile z = new ZipFile(jar.toFile())) {
            ZipEntry e = z.getEntry(pomEntry);
            if (e == null) return null;
            String pom;
            try (InputStream in = z.getInputStream(e)) {
                pom = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            }
            Matcher m = Pattern.compile("<artifactId>" + Pattern.quote(artifactId)
                    + "</artifactId>\\s*<version>([^<]+)</version>").matcher(pom);
            return m.find() ? m.group(1).trim() : null;
        }
    }

    private static int[] majorMinor(String version) {
        String[] parts = version.split("[.\\-]");
        int major = Integer.parseInt(parts[0]);
        int minor = parts.length > 1 ? Integer.parseInt(parts[1]) : 0;
        return new int[] {major, minor};
    }

    private static boolean atLeast(String have, String need) {
        int[] a = majorMinor(have);
        int[] b = majorMinor(need);
        return a[0] != b[0] ? a[0] > b[0] : a[1] >= b[1];
    }

    public static void main(String[] args) throws Exception {
        Path libs = Path.of(System.getProperty("libs", System.getProperty("user.home") + "/libs"));
        Map<String, String> pins = pins();
        Map<String, String> artifacts = artifacts();

        for (String key : List.of("JFX_VER", "OSHI_VER", "JNA_VER", "SQLITE_VER", "SLF4J_VER")) {
            check("packaging pins " + key, pins.containsKey(key));
        }
        if (failures > 0) {
            System.out.println("DependencyPinTest: " + failures + " FAILED");
            System.exit(1);
        }

        Map<String, String> pinned = new LinkedHashMap<>();
        pinned.put("jna", pins.get("JNA_VER"));
        pinned.put("jna-platform", pins.get("JNA_VER"));
        pinned.put("oshi-core", pins.get("OSHI_VER"));
        pinned.put("sqlite-jdbc", pins.get("SQLITE_VER"));
        pinned.put("slf4j-api", pins.get("SLF4J_VER"));

        for (Map.Entry<String, String> e : pinned.entrySet()) {
            String artifact = e.getKey();
            String version = e.getValue();
            Path jar = libs.resolve(artifacts.get(artifact) + version + ".jar");
            check("the build has " + artifact + " " + version + " (the pinned version)", Files.isRegularFile(jar));

            // A stale copy of the same artifact is what makes a build pass here and fail on a machine that only has
            // the pinned one: the classpath order decides, not the pin.
            try (Stream<Path> files = Files.list(libs)) {
                String prefix = artifacts.get(artifact);
                List<String> same = files.map(f -> f.getFileName().toString())
                        .filter(n -> n.startsWith(prefix) && n.endsWith(".jar"))
                        .filter(n -> !n.equals(prefix + version + ".jar"))
                        .filter(n -> artifact.equals("jna") ? !n.startsWith("jna-platform-") : true)
                        .toList();
                check("no other " + artifact + " jar sits beside the pinned one"
                        + (same.isEmpty() ? "" : " (found " + same + ")"), same.isEmpty());
            }
        }

        // The specific failure: OSHI reads the processor on Windows through a JNA call that 5.14.0 does not have.
        Path jnaPlatform = libs.resolve("jna-platform-" + pins.get("JNA_VER") + ".jar");
        Path oshi = libs.resolve("oshi-core-" + pins.get("OSHI_VER") + ".jar");
        if (Files.isRegularFile(jnaPlatform) && Files.isRegularFile(oshi)) {
            boolean oshiCalls = inJar(oshi, "oshi/hardware/platform/windows/WindowsCentralProcessor.class",
                    "IsProcessorFeaturePresent");
            check("oshi " + pins.get("OSHI_VER") + " reads the processor through Kernel32.IsProcessorFeaturePresent",
                    oshiCalls);
            check("the pinned jna-platform " + pins.get("JNA_VER") + " provides Kernel32.IsProcessorFeaturePresent",
                    inJar(jnaPlatform, "com/sun/jna/platform/win32/Kernel32.class", "IsProcessorFeaturePresent"));
        }

        // sqlite-jdbc declares slf4j-api 1.7.36 as optional; the build ships 2.0.x, which is API compatible for the
        // calls it makes. Checked in the safe direction rather than assumed.
        Path sqlite = libs.resolve("sqlite-jdbc-" + pins.get("SQLITE_VER") + ".jar");
        if (Files.isRegularFile(sqlite)) {
            String declared = declaredVersion(sqlite, "META-INF/maven/org.xerial/sqlite-jdbc/pom.xml", "slf4j-api");
            if (declared == null) {
                System.out.println("NOTE  sqlite-jdbc declares no slf4j-api version; nothing to compare");
            } else {
                check("the shipped slf4j-api " + pins.get("SLF4J_VER") + " is not older than the " + declared
                        + " sqlite-jdbc declares", atLeast(pins.get("SLF4J_VER"), declared));
            }
        }

        System.out.println(failures == 0 ? "DependencyPinTest: all checks passed"
                : "DependencyPinTest: " + failures + " FAILED");
        if (failures > 0) System.exit(1);
    }
}

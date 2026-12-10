package com.dsx.tools;

import com.dsx.integration.LinkStatus;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import com.dsx.core.Json;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Checks that cutting a page out of an edition cannot stop that edition from starting.
 *
 * <p>Two defects this would have caught: Shell called {@code EcosystemLink} directly while Lite and Max are cut without
 * it, so both died with NoClassDefFoundError before a window opened; and the Linux and Windows packaging scripts cut
 * different things out of the same edition, so the same build behaved differently per platform.
 */
public final class EditionExclusionsTest {

    private static int failures;

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        if (!ok) failures++;
    }

    /** What the one generator says an edition is cut without, as simple class names. */
    private static Set<String> generated(String edition) throws Exception {
        Process p = new ProcessBuilder("python3", "tools/edition-excludes.py", "--edition", edition, "--json")
                .redirectErrorStream(true).start();
        String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();
        int rc = p.waitFor();
        if (rc != 0) throw new IllegalStateException("edition-excludes.py exited " + rc + ": " + out);
        Set<String> set = new LinkedHashSet<>();
        Matcher m = Pattern.compile("\"([^\"]+)\"").matcher(out);
        while (m.find()) set.add(m.group(1).replace("*.class", ""));
        return set;
    }

    /** The same answer read straight out of editions.json, so the generator cannot agree with itself and be wrong. */
    @SuppressWarnings("unchecked")
    private static Set<String> expected(String edition) throws Exception {
        Map<String, Object> d = Json.parseObject(Files.readString(Path.of("app/resources/editions.json")));
        Map<String, Object> master = null;
        Map<String, Object> target = null;
        for (Object o : Json.list(d, "editions")) {
            Map<String, Object> m = (Map<String, Object>) o;
            if (Json.bool(m, "master", false)) master = m;
            if (edition.equals(Json.str(m, "id", ""))) target = m;
        }
        if (master == null || target == null) throw new IllegalStateException("editions.json has no " + edition);
        Set<String> caps = new LinkedHashSet<>();
        for (Object o : Json.list(master, "includes")) caps.add(String.valueOf(o));
        for (Object o : Json.list(target, "removes")) caps.remove(String.valueOf(o));
        Set<String> out = new LinkedHashSet<>();
        for (Object o : Json.list(d, "pages")) {
            Map<String, Object> page = (Map<String, Object>) o;
            if (!caps.contains(Json.str(page, "capability", ""))) out.add(Json.str(page, "class", ""));
        }
        Object classes = d.get("capability_classes");
        if (classes instanceof Map) {
            for (Map.Entry<String, Object> e : ((Map<String, Object>) classes).entrySet()) {
                if (caps.contains(e.getKey())) continue;
                for (Object c : (List<Object>) e.getValue()) out.add(String.valueOf(c));
            }
        }
        return out;
    }

    /** A source file with its comments removed, so a class named in prose is not mistaken for a reference. */
    private static String code(String text) {
        return text.replaceAll("(?s)/\\*.*?\\*/", "").replaceAll("(?m)//.*$", "");
    }

    public static void main(String[] a) throws Exception {
        Set<String> liteCuts = generated("lite");
        Set<String> maxCuts = generated("max");

        check("both packaging scripts take their cut list from editions.json, not from a hand-written list",
                Files.readString(Path.of("packaging/build-edition.sh")).contains("tools/edition-excludes.py")
                        && Files.readString(Path.of("packaging/build-windows-edition.sh")).contains("tools/edition-excludes.py"));
        for (String edition : List.of("lite", "max")) {
            Set<String> cuts = generated(edition);
            Set<String> wanted = expected(edition);
            Set<String> shippedAnyway = new LinkedHashSet<>(wanted);
            shippedAnyway.removeAll(cuts);
            Set<String> lostFeature = new LinkedHashSet<>(cuts);
            lostFeature.removeAll(wanted);
            check("the " + edition + " cut list is exactly what editions.json does not grant it: " + wanted.size()
                    + " classes", !wanted.isEmpty() && cuts.equals(wanted));
            check(edition + ": no page ships that editions.json does not grant"
                    + (shippedAnyway.isEmpty() ? "" : " (shipped anyway: " + shippedAnyway + ")"), shippedAnyway.isEmpty());
            check(edition + ": no page editions.json grants is cut"
                    + (lostFeature.isEmpty() ? "" : " (cut anyway: " + lostFeature + ")"), lostFeature.isEmpty());
        }
        check("the theme studio is cut from Lite and Max, as the product says",
                liteCuts.contains("ThemeStudioView") && maxCuts.contains("ThemeStudioView"));
        // The owner removed the ecosystem link from Max as well as Lite, and editions.json says so in both removes
        // lists. This check still asserted the older rule, that Max carried it.
        check("the linking classes are cut from Lite and from Max, which is what editions.json removes",
                liteCuts.contains("EcosystemLink") && maxCuts.contains("EcosystemLink"));

        // No class that ships in every edition may reference a class some edition is cut without.
        List<String> offenders = new ArrayList<>();
        Set<String> excluded = new LinkedHashSet<>(liteCuts);
        excluded.addAll(maxCuts);
        try (Stream<Path> files = Files.walk(Path.of("app/src/main/java/com/dsx"))) {
            for (Path p : (Iterable<Path>) files.filter(f -> f.toString().endsWith(".java"))::iterator) {
                String name = p.getFileName().toString().replace(".java", "");
                if (p.toString().contains("/tools/") || p.toString().contains("/selftest/")) continue;
                if (excluded.contains(name)) continue;
                String body = code(Files.readString(p));
                for (String gone : excluded) {
                    Pattern use = Pattern.compile("\\b" + Pattern.quote(gone) + "\\s*[.(<]");
                    if (use.matcher(body).find()) offenders.add(p + " -> " + gone);
                }
            }
        }
        check("no always-shipped class uses a class an edition is cut without"
                + (offenders.isEmpty() ? "" : ": " + offenders), offenders.isEmpty());

        // Asking for the linker is absent-safe, and that is the defined behaviour, not a silent nothing.
        check("a build without the linking class answers 'not linked'",
                !LinkStatus.linked("com.dsx.integration.NotInThisBuild", "desktop", "lite", "1.0.0"));
        check("a class that is not a linker answers 'not linked' rather than throwing",
                !LinkStatus.linked("java.lang.String", "desktop", "lite", "1.0.0"));
        String shell = code(Files.readString(Path.of("app/src/main/java/com/dsx/ui/Shell.java")));
        check("the nav never offers a page this build does not carry",
                shell.contains("if (!views.containsKey(id)) return;"));
        check("a page that is not in this build falls back to the dashboard, not to nothing",
                shell.contains("showing the dashboard instead"));

        check("the shell asks through LinkStatus, never the linker directly",
                code(Files.readString(Path.of("app/src/main/java/com/dsx/ui/Shell.java")))
                        .contains("LinkStatus.linked("));

        System.out.println(failures == 0 ? "EditionExclusionsTest: all checks passed"
                : "EditionExclusionsTest: " + failures + " FAILED");
        if (failures > 0) System.exit(1);
    }
}

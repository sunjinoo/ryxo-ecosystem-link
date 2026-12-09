package com.dsx.tools;

import com.dsx.integration.LinkStatus;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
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

    /** The class names a script cuts out of one edition, as simple names. */
    private static Set<String> excludedFrom(String script, String edition) throws Exception {
        Set<String> out = new LinkedHashSet<>();
        for (String line : Files.readAllLines(Path.of(script))) {
            String trimmed = line.trim();
            // Only the EXCLUDES line: the same script has other "lite)" and "max)" cases (resolutions, sizes).
            if (!trimmed.startsWith(edition + ")") || !trimmed.contains("EXCLUDES=")) continue;
            int open = trimmed.indexOf('"');
            int close = trimmed.lastIndexOf('"');
            if (open < 0 || close <= open) return out;
            for (String pattern : trimmed.substring(open + 1, close).trim().split("\\s+")) {
                if (pattern.isEmpty()) continue;
                out.add(pattern.replace("*.class", ""));
            }
        }
        return out;
    }

    /** A source file with its comments removed, so a class named in prose is not mistaken for a reference. */
    private static String code(String text) {
        return text.replaceAll("(?s)/\\*.*?\\*/", "").replaceAll("(?m)//.*$", "");
    }

    public static void main(String[] a) throws Exception {
        Set<String> linuxLite = excludedFrom("packaging/build-edition.sh", "lite");
        Set<String> winLite = excludedFrom("packaging/build-windows-edition.sh", "lite");
        Set<String> linuxMax = excludedFrom("packaging/build-edition.sh", "max");
        Set<String> winMax = excludedFrom("packaging/build-windows-edition.sh", "max");

        check("both scripts cut the same things out of Lite: " + linuxLite.size() + " classes",
                !linuxLite.isEmpty() && linuxLite.equals(winLite));
        check("both scripts cut the same things out of Max: " + linuxMax.size() + " classes",
                !linuxMax.isEmpty() && linuxMax.equals(winMax));
        check("the theme studio is cut from Lite and Max, as the product says",
                linuxLite.contains("ThemeStudioView") && linuxMax.contains("ThemeStudioView"));
        check("the linking class is cut from Lite and Max",
                linuxLite.contains("EcosystemLink") && linuxMax.contains("EcosystemLink"));

        // No class that ships in every edition may reference a class some edition is cut without.
        List<String> offenders = new ArrayList<>();
        Set<String> excluded = new LinkedHashSet<>(linuxLite);
        excluded.addAll(linuxMax);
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

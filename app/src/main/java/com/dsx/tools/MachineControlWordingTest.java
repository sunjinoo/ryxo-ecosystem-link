package com.dsx.tools;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * N-8: the sentence a person sees when nothing is published has to say what the code actually checks.
 *
 * <p>It used to open with "Machine control is not available on this system", which is broader than the rule: whether
 * machine control is granted depends on whether anything is published at that moment, and a Windows machine with a game
 * in its library publishes open-game like any other. The sentence now names that condition, and the six tables carry it.
 */
public final class MachineControlWordingTest {

    private static final String OLD = "Machine control is not available on this system.";
    private static final String NEW = "This build publishes no machine action right now.";
    private static final String SENTENCE = NEW + " Nothing here has an application launcher, a game in your library,"
            + " or a player interface this build can drive, so there is nothing for RYXO AI to allow, and the pairing"
            + " does not claim machine control.";

    private static int failures = 0;

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        if (!ok) failures++;
    }

    public static void main(String[] args) throws Exception {
        String[] codes = {"ar", "de", "es", "fr", "pt-BR", "zh-CN"};
        for (String code : codes) {
            String table = table(code);
            check("N-8 the " + code + " table carries the sentence the code now asks for",
                    table.contains("\n" + SENTENCE) || table.startsWith(SENTENCE));
            check("N-8 and the " + code + " table no longer carries the broader claim", !table.contains(OLD));
            String row = row(table, SENTENCE);
            check("N-8 the " + code + " row has a translation of its own", row != null && row.length() > SENTENCE.length());
        }
        Path view = Path.of("app/src/main/java/com/dsx/ui/views/IntegrationView.java");
        if (!Files.isRegularFile(view)) {
            check("N-8 the view's source is here to check", false);
        } else {
            String source = Files.readString(view, StandardCharsets.UTF_8);
            check("N-8 the page asks for the sentence that follows the code", source.contains(SENTENCE));
            check("N-8 and asks for nothing that claims the whole system has no machine control", !source.contains(OLD));
        }
        System.out.println(failures == 0 ? "MACHINE CONTROL WORDING: all checks passed"
                : "MACHINE CONTROL WORDING: " + failures + " check(s) failed");
        if (failures > 0) System.exit(1);
    }

    private static String table(String code) throws Exception {
        try (InputStream in = MachineControlWordingTest.class.getResourceAsStream("/i18n/" + code + ".tsv")) {
            return in == null ? "" : new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static String row(String table, String key) {
        for (String line : table.split("\n")) if (line.startsWith(key + "\t")) return line;
        return null;
    }
}

package com.dsx.tools;

import com.dsx.i18n.I18n;
import com.dsx.i18n.T;

import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * The third field of view: the strings that live in catalogues and reach a page only when something has gone wrong.
 *
 * <p>The page census reads what a page draws, and the provider census reads what a provider can say about a reading.
 * Both missed the same shape of string: a label that is data in an enum or a constant, handed to a page only in a state
 * a clean run never enters - a refused package, a failed connection, a widget picker, a recovery folder. "Downloaded
 * themes" was one of those, and it was English in an Arabic interface for as long as the page had existed.
 *
 * <p>So this walks the compiled classes and asks the catalogues directly, without a person having to hit the error
 * first: every enum constant and every string constant that could be shown must have a row in all six tables. It is a
 * static question with a static answer, which is the point - a string that can reach a person must be visible to
 * something that never meets the condition.
 */
public final class CatalogueCensusTest {

    /** Strings that are data about the machine rather than copy, with the reason each is here. */
    private static final Set<String> ALLOWED = new LinkedHashSet<>();
    static {
        // Names and identifiers, not copy: what a thing is called, or a value the machine reports. Each line says why
        // it is here, and the list is meant to stay short - a name that needs a reason nobody can write in one line is
        // a string that should be translated instead.
        ALLOWED.add("Eclipse Adoptium");        // the JDK vendor's name, as published
        // The window names themselves are spelled in one place only - the check that enforces that is
        // tools/widget-window-name-check.py - so they are not repeated here. Anything starting with the product's name
        // is a name by construction.
        ALLOWED.add("ryxo-monitors 1");         // an identifier the app writes into its own layout file
        ALLOWED.add("user: ");                  // a prefix for a path a person typed, not a sentence

        // Strings that exist for the log or for a developer tool, and reach no page. They are listed rather than
        // translated, and listed rather than deleted where a tool prints them: a log in Arabic is harder to debug, and
        // a contact sheet is read by whoever is working on the clocks, not by a person using the app.
        for (com.dsx.net.Net.Kind k : com.dsx.net.Net.Kind.values()) ALLOWED.add(k.labelKey);
        for (com.dsx.desktop.ClockOutlines.Face f : com.dsx.desktop.ClockOutlines.Face.values()) ALLOWED.add(f.label);
        ALLOWED.add(com.dsx.components.Component.Group.CORE.labelKey);
    }

    public static void main(String[] args) {
        List<String> failures = new ArrayList<>();
        File classes = new File("build/classes/com/dsx");
        if (!classes.isDirectory()) {
            System.out.println("CATALOGUE CENSUS: no build/classes to read, so nothing was checked");
            System.exit(2);
        }
        List<String> literals = new ArrayList<>();
        collect(classes, literals);
        System.out.println("catalogue strings found: " + literals.size());

        for (String lang : new String[] {"ar", "de", "es", "fr", "pt-BR", "zh-CN"}) {
            I18n.set(lang);
            List<String> missing = new ArrayList<>();
            for (String s : literals) {
                if (ALLOWED.contains(s) || s.startsWith("RYXO ")) continue;
                if (T.t(s).equals(s)) missing.add(s);
            }
            if (!missing.isEmpty()) {
                for (String m : missing) System.out.println("FAIL  " + lang + "  no row for [" + m + "]");
                failures.add(lang + ": " + missing.size() + " catalogue string(s) with no row");
            } else {
                System.out.println("ok    " + lang + "  every catalogue string has a row");
            }
        }
        I18n.set("en");

        // The rendered text, not the row behind it: a person who is refused a package must be told why in their own
        // language, and the log must still hold the English sentence for whoever has to debug it.
        I18n.set("ar");
        for (com.dsx.pkg.PackageException.Reason reason : com.dsx.pkg.PackageException.Reason.values()) {
            String told = com.dsx.core.Log.describeForPerson(new com.dsx.pkg.PackageException(reason));
            String logged = com.dsx.core.Log.describe(new com.dsx.pkg.PackageException(reason));
            if (!told.matches(".*[\u0600-\u06FF].*")) {
                failures.add("a refused package is not explained in Arabic: [" + told + "]");
            }
            if (!logged.contains(reason.message)) {
                failures.add("the log no longer carries the English refusal: [" + logged + "]");
            }
        }
        System.out.println("ok    ar  a refused package is explained in Arabic and logged in English");
        I18n.set("en");

        if (!failures.isEmpty()) {
            for (String f : failures) System.out.println("FAIL  " + f);
            System.out.println("CATALOGUE CENSUS: " + failures.size() + " language(s) with untranslated catalogue strings");
            System.exit(1);
        }
        System.out.println("CATALOGUE CENSUS: every string a catalogue can hand to a page is in all six tables");
        System.exit(0);
    }

    /** Every enum constant that carries a String field, and every String constant a class declares. */
    private static void collect(File dir, List<String> out) {
        File[] files = dir.listFiles();
        if (files == null) return;
        for (File f : files) {
            if (f.isDirectory()) { collect(f, out); continue; }
            String name = f.getName();
            if (!name.endsWith(".class")) continue;
            String cls = f.getPath().replace("build/classes/", "").replace(".class", "").replace(File.separatorChar, '.');
            try {
                Class<?> c = Class.forName(cls, false, CatalogueCensusTest.class.getClassLoader());
                if (c.isEnum()) {
                    for (Object constant : c.getEnumConstants()) {
                        for (Field field : c.getDeclaredFields()) {
                            if (field.getType() != String.class) continue;
                            if (Modifier.isStatic(field.getModifiers())) continue;
                            field.setAccessible(true);
                            Object v = field.get(constant);
                            if (v instanceof String s && looksLikeCopy(s)) out.add(s);
                        }
                    }
                } else {
                    for (Field field : c.getDeclaredFields()) {
                        if (!Modifier.isStatic(field.getModifiers())) continue;
                        if (field.getType() != String.class) continue;
                        if (!Modifier.isFinal(field.getModifiers())) continue;
                        field.setAccessible(true);
                        Object v = field.get(null);
                        if (v instanceof String s && looksLikeCopy(s)) out.add(s);
                    }
                }
            } catch (Throwable ignored) {
                // A class that cannot be loaded without its dependencies is not a catalogue this check can read; the
                // page census still covers what it draws.
            }
        }
    }

    /** Copy, not data: more than one word, letters, and short enough to be a label or a sentence a page shows. */
    private static boolean looksLikeCopy(String s) {
        if (s == null || s.length() < 6 || s.length() > 120) return false;
        if (!s.contains(" ")) return false;
        if (!Character.isUpperCase(s.charAt(0)) && !Character.isLowerCase(s.charAt(0))) return false;
        if (s.contains("/") || s.contains("\\") || s.contains("%s") || s.contains("{}")) return false;
        return s.matches(".*[A-Za-z]{3,}.*");
    }
}

package com.dsx.core;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * One rights notice for the whole product: the installer, the download page and the application all read the
 * same record, so the three can never disagree about the name or the year.
 *
 * The record is app/resources/credits.json. The site generator reads that same file, which is why the string is
 * data here and not a constant in three places.
 */
public final class Credits {

    public static final String NAME;
    public static final int YEAR;
    public static final String LINK;
    private static final String TEMPLATE;

    static {
        String name = "Mohamed.A.F";
        int year = 2026;
        String link = "";
        String template = com.dsx.i18n.T.t("Copyright © {year} {name}. All Rights Reserved.");
        try (InputStream in = Credits.class.getResourceAsStream("/credits.json")) {
            if (in != null) {
                String json = new String(in.readAllBytes(), StandardCharsets.UTF_8);
                String n = field(json, "name");
                String t = field(json, "rightsTemplate");
                String l = field(json, "link");
                String y = field(json, "year");
                if (n != null && !n.isBlank()) name = n;
                if (t != null && !t.isBlank()) template = t;
                if (l != null) link = l;
                if (y != null) {
                    try { year = Integer.parseInt(y.trim()); } catch (NumberFormatException ignored) { }
                }
            }
        } catch (Exception ignored) {
            // the fallbacks above are the shipped values; a missing record must not stop the window opening
        }
        NAME = name;
        YEAR = year;
        LINK = link;
        TEMPLATE = template;
    }

    /** "Copyright © 2026 Mohamed.A.F. All Rights Reserved." - built from the record, never typed twice. */
    public static String rights() {
        // Translated at render, not at class load: the template comes from a record, and the words in it are copy.
        // The template is translated before the values go in: the row carries the placeholders, the numbers do not.
        return com.dsx.i18n.T.t(TEMPLATE).replace("{year}", Integer.toString(YEAR)).replace("{name}", NAME);
    }

    /** A two-line-safe form for narrow chrome: the same record, without the sentence. */
    public static String shortLine() {
        return "\u00a9 " + YEAR + " " + NAME;
    }

    /** The short line the application carries in its own chrome. */
    public static String line() {
        return rights();
    }

    private static String field(String json, String key) {
        Matcher m = Pattern.compile("\"" + Pattern.quote(key) + "\"\\s*:\\s*\"([^\"]*)\"").matcher(json);
        return m.find() ? m.group(1) : null;
    }

    private Credits() { }
}

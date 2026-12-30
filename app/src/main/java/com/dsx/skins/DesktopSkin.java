package com.dsx.skins;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * A desktop skin written in a text file, the way the tools the owner pointed at do it.
 *
 * <p>A skin is what is drawn on the desktop - the clock, the system block, the disks, the now playing line - and it is
 * a plain text file a person can open in Notepad and change. Three kinds of section:
 *
 * <pre>
 * [Skin]        name, author, version, width, height, background, update
 * [Variables]   values the file uses later as #name#
 * [measureFoo]  a reading: Measure=Time / Format=%H:%M, or CPU, RAM, DISK, NET, MEDIA
 * [meterFoo]    something drawn: Meter=String|Bar|Image, MeasureName=measureFoo, X, Y, W, H, Text=%1
 * [settingFoo]  an option the person can change, with its label
 * </pre>
 *
 * <p>Nothing here draws anything and nothing here knows about JavaFX: this class only turns the file into a model, so
 * the file format can be checked without a screen.
 */
public final class DesktopSkin {

    /** One reading the skin asks for. */
    public static final class Measure {
        public final String name;
        public final String type;
        public final Map<String, String> options;

        Measure(String name, String type, Map<String, String> options) {
            this.name = name;
            this.type = type == null ? "" : type.trim().toLowerCase(Locale.ROOT);
            this.options = options;
        }

        public String option(String key, String fallback) {
            String v = options.get(key.toLowerCase(Locale.ROOT));
            return v == null || v.isBlank() ? fallback : v;
        }
    }

    /** One thing drawn on the desktop, bound to a measure. */
    public static final class Meter {
        public final String name;
        public final String type;
        public final Map<String, String> options;

        Meter(String name, String type, Map<String, String> options) {
            this.name = name;
            this.type = type == null ? "" : type.trim().toLowerCase(Locale.ROOT);
            this.options = options;
        }

        public String option(String key, String fallback) {
            String v = options.get(key.toLowerCase(Locale.ROOT));
            return v == null || v.isBlank() ? fallback : v;
        }

        public double number(String key, double fallback) {
            try {
                return Double.parseDouble(option(key, String.valueOf(fallback)));
            } catch (NumberFormatException e) {
                return fallback;
            }
        }

        public String measureName() { return option("measurename", ""); }
    }

    /** One option the skin declares for the person, with its label and its current value. */
    public static final class Setting {
        public final String key;
        public final String label;
        public final String value;

        Setting(String key, String label, String value) {
            this.key = key;
            this.label = label;
            this.value = value;
        }
    }

    public final Path file;
    public String name;
    public String author = "";
    public String version = "";
    public int width = 240;
    public int height = 120;
    public String background = "";
    public int updateMs = 1000;
    public final Map<String, String> variables = new LinkedHashMap<>();
    public final List<Measure> measures = new ArrayList<>();
    public final List<Meter> meters = new ArrayList<>();
    public final List<Setting> settings = new ArrayList<>();

    private DesktopSkin(Path file) {
        this.file = file;
        String base = file == null ? "skin" : file.getFileName().toString();
        this.name = base.endsWith(".ryxskin") ? base.substring(0, base.length() - 8) : base;
    }

    /** A file name as a person reads it: "nowplaying" becomes "Now Playing". */
    public static String tidyName(String key) {
        if (key == null || key.isBlank()) return "";
        String spaced = key.replaceAll("([a-z])([A-Z])", "$1 $2").replace('_', ' ').replace('-', ' ').trim();
        String[] words = spaced.split("\\s+");
        StringBuilder b = new StringBuilder();
        for (String w : words) {
            if (w.isEmpty()) continue;
            if (b.length() > 0) b.append(' ');
            b.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
        }
        return b.toString();
    }

    public static DesktopSkin parse(Path file) throws IOException {
        return parse(Files.readString(file, StandardCharsets.UTF_8), file);
    }

    public static DesktopSkin parse(String text, Path file) {
        DesktopSkin skin = new DesktopSkin(file);
        Map<String, String> header = new LinkedHashMap<>();
        String section = "";
        Map<String, String> body = null;

        for (String rawLine : text.split("\\R")) {
            String line = rawLine.trim();
            if (line.isEmpty() || line.startsWith(";") || line.startsWith("//")) continue;
            if (line.startsWith("[") && line.endsWith("]")) {
                if (body != null) skin.add(section, body);
                section = line.substring(1, line.length() - 1).trim();
                body = new LinkedHashMap<>();
                continue;
            }
            int eq = line.indexOf('=');
            if (eq <= 0) continue;
            String key = line.substring(0, eq).trim().toLowerCase(Locale.ROOT);
            String value = line.substring(eq + 1).trim();
            if (body == null) header.put(key, value);
            else body.put(key, value);
        }
        if (body != null) skin.add(section, body);
        skin.applyHeader(header);
        return skin;
    }

    private void add(String section, Map<String, String> body) {
        String lower = section.toLowerCase(Locale.ROOT);
        if (lower.equals("skin")) {
            applyHeader(body);
        } else if (lower.equals("variables")) {
            variables.putAll(body);
        } else if (lower.startsWith("measure")) {
            measures.add(new Measure(section, body.get("measure"), body));
        } else if (lower.startsWith("meter")) {
            meters.add(new Meter(section, body.get("meter"), body));
        } else if (lower.startsWith("setting")) {
            settings.add(new Setting(
                    section.substring(7).trim(),
                    body.getOrDefault("label", section.substring(7).trim()),
                    body.getOrDefault("value", "")));
        }
    }

    private void applyHeader(Map<String, String> header) {
        for (Map.Entry<String, String> e : header.entrySet()) {
            switch (e.getKey()) {
                case "name" -> name = e.getValue();
                case "author" -> author = e.getValue();
                case "version" -> version = e.getValue();
                case "background" -> background = e.getValue();
                case "width" -> width = integer(e.getValue(), width);
                case "height" -> height = integer(e.getValue(), height);
                case "update" -> updateMs = Math.max(250, integer(e.getValue(), updateMs));
                default -> { }
            }
        }
    }

    private static int integer(String value, int fallback) {
        try {
            return (int) Math.round(Double.parseDouble(value.trim()));
        } catch (RuntimeException e) {
            return fallback;
        }
    }

    /** Replaces #name# with the skin's variables, which is how a file reuses a colour or a font. */
    public String expand(String value) {
        if (value == null || value.indexOf('#') < 0) return value;
        String out = value;
        for (Map.Entry<String, String> e : variables.entrySet()) {
            out = out.replace("#" + e.getKey() + "#", e.getValue());
        }
        return out;
    }

    /** The measure a meter is bound to, or null when the file names one that is not there. */
    public Measure measureFor(Meter meter) {
        String wanted = meter.measureName();
        if (wanted.isBlank()) return null;
        for (Measure m : measures) {
            if (m.name.equalsIgnoreCase(wanted) || m.name.equalsIgnoreCase("measure" + wanted)) return m;
        }
        return null;
    }

    public String summary() {
        return name + " - " + meters.size() + " meters, " + measures.size() + " measures"
                + (settings.isEmpty() ? "" : ", " + settings.size() + " settings");
    }
}

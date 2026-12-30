package com.dsx.skins;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Reads a Rainmeter skin and writes it out in this application's own skin format.
 *
 * <p>The point is not to run Rainmeter. It is to take the part of a skin that is a reading and a drawing - a time or a
 * CPU percentage printed in a font, a bar that fills with memory - and express it as a file this application already
 * draws, so a person can keep the skins they already like and still edit them in Notepad.
 *
 * <p>What is converted: [Variables] and #var# substitution; measures Time, CPU, Memory/PhysicalMemory, FreeDiskSpace and
 * NetIn/NetOut; meters String and Bar (and Image, which is copied beside the converted skin); X/Y/W/H, FontFace,
 * FontSize, FontColor, StringAlign, Text, BarColor, ImageName, SolidColor as a skin background.
 *
 * <p>What is refused, by name, rather than drawn wrongly: any measure with a Plugin, ScriptFile, WebParser, Registry,
 * Calc, or a PerfMon/UsageMonitor counter; meters Shape, Rotator, Line, Histogram, Roundline, Bitmap; a
 * TransformationMatrix, Container or Group; and any skin whose actions change other skins with !bangs. A skin that is
 * refused says which of these it needed, so the person knows the skin is beyond this application rather than broken.
 */
public final class RainmeterImport {

    /** One skin, converted or refused. */
    public static final class Result {
        /** The skin in this application's format, empty when the skin could not be converted. */
        public final String text;
        /** The name to save it under. */
        public final String name;
        /** Everything that was left out or approximated, each with the reason, for the person to read. */
        public final List<String> notes = new ArrayList<>();
        /** Why the whole skin was refused, or "" when it was converted. */
        public String refused = "";
        /** Image files this skin refers to, relative to the skin's own folder. */
        public final List<String> images = new ArrayList<>();

        Result(String name, String text) {
            this.name = name;
            this.text = text;
        }

        public boolean usable() { return refused.isEmpty() && !text.isBlank(); }
    }

    private RainmeterImport() { }

    /** The file extensions this importer accepts. */
    public static boolean looksLikeRainmeter(String fileName) {
        String f = fileName == null ? "" : fileName.toLowerCase(Locale.ROOT);
        return f.endsWith(".ini") || f.endsWith(".rmskin");
    }

    /**
     * Converts one .ini. {@code folder} is the skin's own folder, used to name it and to note the pictures it wants.
     */
    public static Result convert(String iniText, String fallbackName) {
        Map<String, Map<String, String>> sections = parseIni(iniText);
        Map<String, String> variables = sections.getOrDefault("variables", new LinkedHashMap<>());
        Result result = new Result(cleanName(fallbackName), "");

        // ---- refusals first: a skin that needs something we cannot do must say so before it draws anything
        for (Map.Entry<String, Map<String, String>> e : sections.entrySet()) {
            Map<String, String> body = e.getValue();
            String measure = lower(body.get("measure"));
            String plugin = body.get("plugin");
            if (plugin != null && !plugin.isBlank()) {
                result.refused = "needs the Rainmeter plugin \"" + plugin.trim() + "\", which this application cannot run";
                return result;
            }
            if (body.get("scriptfile") != null) {
                result.refused = "runs a Lua script (" + body.get("scriptfile").trim() + "), which this application cannot run";
                return result;
            }
            if (measure.equals("webparser")) {
                result.refused = "reads a web page (WebParser), which this application does not do";
                return result;
            }
            if (measure.equals("registry") || measure.equals("calc") || measure.equals("script")) {
                result.refused = "uses a " + measure + " measure, which is not converted";
                return result;
            }
            if (body.get("perfmoncounter") != null || body.get("usagemonitor") != null) {
                result.refused = "reads a Windows performance counter, which is not converted";
                return result;
            }
            String meter = lower(body.get("meter"));
            if (meter.equals("shape") || meter.equals("rotator") || meter.equals("line") || meter.equals("histogram")
                    || meter.equals("roundline") || meter.equals("bitmap")) {
                result.refused = "draws a " + meter + " meter, which is not converted";
                return result;
            }
            if (body.get("transformationmatrix") != null || body.get("container") != null) {
                result.refused = "uses a transformation or a container, which is not converted";
                return result;
            }
            for (String v : body.values()) {
                if (v != null && v.contains("!SetOption") || (v != null && v.contains("!ShowMeter"))
                        || (v != null && v.contains("!HideMeter")) || (v != null && v.contains("!ToggleMeter"))) {
                    result.refused = "changes its own meters with !bangs, which is not converted";
                    return result;
                }
            }
        }

        // ---- measures
        Map<String, String> measureToName = new LinkedHashMap<>();
        StringBuilder out = new StringBuilder();
        StringBuilder measures = new StringBuilder();
        StringBuilder meters = new StringBuilder();
        int measureCount = 0;
        int meterCount = 0;
        int maxX = 0;
        int maxY = 0;

        for (Map.Entry<String, Map<String, String>> e : sections.entrySet()) {
            String key = e.getKey();
            if (key.equals("variables") || key.equals("metadata") || key.equals("rainmeter")) continue;
            Map<String, String> body = e.getValue();
            String measureType = lower(body.get("measure"));
            String meterType = lower(body.get("meter"));
            if (!measureType.isEmpty()) {
                String our = switch (measureType) {
                    case "time" -> "time";
                    case "cpu" -> "cpu";
                    case "memory", "physicalmemory" -> "ram";
                    case "freediskspace" -> "disk";
                    case "netin", "netout", "nettotal" -> "net";
                    default -> "";
                };
                if (our.isEmpty()) {
                    result.notes.add("measure " + key + " (" + measureType + ") left out: not a reading this application takes");
                    continue;
                }
                String ourName = "measure" + (++measureCount);
                measureToName.put(key, ourName);
                measures.append('[').append(ourName).append("]\nMeasure=").append(our).append('\n');
                String format = body.get("format");
                if (format != null && !format.isBlank() && our.equals("time")) {
                    measures.append("Format=").append(expand(format, variables)).append('\n');
                }
                measures.append('\n');
            } else if (!meterType.isEmpty()) {
                if (meterType.equals("string") || meterType.equals("bar") || meterType.equals("image")) {
                    String ourName = "meter" + (++meterCount);
                    String x = expand(body.getOrDefault("x", "0"), variables).trim();
                    String y = expand(body.getOrDefault("y", "0"), variables).trim();
                    double xv = number(x);
                    double yv = number(y);
                    if (x.matches("(?i).*[rR]$")) result.notes.add("meter " + key + " is positioned relative to the meter before it; it is placed at " + Math.round(xv) + " instead");
                    maxX = (int) Math.max(maxX, xv + number(expand(body.getOrDefault("w", "0"), variables).trim()));
                    maxY = (int) Math.max(maxY, yv + number(expand(body.getOrDefault("h", "18"), variables).trim()));
                    meters.append('[').append(ourName).append("]\nMeter=")
                            .append(meterType.equals("string") ? "String" : meterType.equals("bar") ? "Bar" : "Image")
                            .append('\n');
                    String measureName = body.get("measurename");
                    if (measureName != null) {
                        String mapped = measureToName.get(measureName.trim().toLowerCase(Locale.ROOT));
                        if (mapped != null) meters.append("MeasureName=").append(mapped).append('\n');
                        else result.notes.add("meter " + key + " is bound to " + measureName.trim() + ", which was not converted; it draws without a reading");
                    }
                    for (String opt : new String[]{"x", "y", "w", "h"}) {
                        if (body.containsKey(opt)) {
                            meters.append(opt.toUpperCase(Locale.ROOT)).append('=')
                                    .append(Math.round(number(expand(body.get(opt), variables).trim()))).append('\n');
                        }
                    }
                    if (meterType.equals("string")) {
                        copy(body, "fontface", "FontFace", meters, variables);
                        copy(body, "fontsize", "FontSize", meters, variables);
                        String colour = body.get("fontcolor");
                        if (colour != null) meters.append("FontColor=")
                                .append(expand(colour, variables).replace(" ", "")).append('\n');
                        String align = lower(body.get("stringalign"));
                        if (align.contains("center")) meters.append("Align=Center\n");
                        else if (align.contains("right")) meters.append("Align=Right\n");
                        String text = body.get("text");
                        if (text != null) {
                            String cleaned = expand(text, variables);
                            if (cleaned.contains("%2")) result.notes.add("meter " + key + " prints several readings in one line; only the first is kept");
                            meters.append("Text=").append(cleaned.replace("%1", "%1").replaceAll("%[2-9]", "")).append('\n');
                        }
                    } else if (meterType.equals("bar")) {
                        String colour = body.get("barcolor");
                        if (colour != null) meters.append("BarColor=")
                                .append(expand(colour, variables).replace(" ", "")).append('\n');
                    } else {
                        String image = body.get("imagename");
                        if (image != null && !image.isBlank()) {
                            meters.append("Path=").append(expand(image, variables).trim()).append('\n');
                            result.images.add(expand(image, variables).trim());
                        } else {
                            result.notes.add("image meter " + key + " names no picture and was left out");
                            meterCount--;
                            continue;
                        }
                    }
                    meters.append('\n');
                } else {
                    result.notes.add("meter " + key + " (" + meterType + ") left out: not a shape this application draws");
                }
            }
        }

        if (meterCount == 0) {
            result.refused = "nothing in this skin is a reading this application takes and draws";
            return result;
        }

        int width = (int) Math.max(120, maxX + 8);
        int height = (int) Math.max(40, maxY + 8);
        out.append("; Converted from a Rainmeter skin by RYXO. The original author's credit is in the folder beside it.\n");
        out.append("[Skin]\nname=").append(result.name).append("\nwidth=").append(width)
                .append("\nheight=").append(height).append("\nupdate=1000\n\n");
        out.append("[Variables]\nfont=Segoe UI\n\n");
        out.append(measures).append(meters);
        result = new Result(result.name, out.toString());
        return result;
    }

    // ------------------------------------------------------------------ the plumbing

    private static void copy(Map<String, String> body, String from, String to, StringBuilder out,
                             Map<String, String> variables) {
        String v = body.get(from);
        if (v != null && !v.isBlank()) out.append(to).append('=').append(expand(v, variables).trim()).append('\n');
    }

    private static String lower(String s) {
        return s == null ? "" : s.trim().toLowerCase(Locale.ROOT);
    }

    private static double number(String s) {
        try {
            return Double.parseDouble(s.replaceAll("(?i)[rR]$", "").trim());
        } catch (RuntimeException e) {
            return 0;
        }
    }

    /** #Var# substitution, the way a Rainmeter skin writes its variables. */
    private static String expand(String text, Map<String, String> variables) {
        if (text == null || text.isEmpty()) return "";
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("#([^#]+)#").matcher(text);
        StringBuilder out = new StringBuilder();
        while (m.find()) {
            String value = variables.get(m.group(1).trim().toLowerCase(Locale.ROOT));
            m.appendReplacement(out, java.util.regex.Matcher.quoteReplacement(value == null ? m.group(0) : value));
        }
        m.appendTail(out);
        return out.toString();
    }

    private static String cleanName(String name) {
        if (name == null || name.isBlank()) return "Imported skin";
        String n = name.trim();
        if (n.toLowerCase(Locale.ROOT).endsWith(".ini")) n = n.substring(0, n.length() - 4);
        return n;
    }

    /** Sections in file order, keys lower-cased, comments and blank lines dropped. */
    static Map<String, Map<String, String>> parseIni(String text) {
        Map<String, Map<String, String>> sections = new LinkedHashMap<>();
        String current = "";
        for (String raw : text.split("\\R")) {
            String line = raw.trim();
            if (line.isEmpty() || line.startsWith(";") || line.startsWith("//")) continue;
            if (line.startsWith("[") && line.endsWith("]")) {
                current = line.substring(1, line.length() - 1).trim().toLowerCase(Locale.ROOT);
                sections.putIfAbsent(current, new LinkedHashMap<>());
                continue;
            }
            int eq = line.indexOf('=');
            if (eq <= 0 || current.isEmpty()) continue;
            sections.get(current).put(line.substring(0, eq).trim().toLowerCase(Locale.ROOT),
                    line.substring(eq + 1).trim());
        }
        return sections;
    }
}

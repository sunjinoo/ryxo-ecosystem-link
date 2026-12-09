package com.dsx.theme;

import com.dsx.core.AppPaths;
import com.dsx.core.Json;
import com.dsx.core.Log;

import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.stream.Collectors;

/** Built-in themes plus user themes persisted as JSON files. */
public final class Themes {
    private static final Map<String, Theme> builtins = new LinkedHashMap<>();

    private Themes() { }

    private static Theme t(String id, String name, String desc, boolean dark, String bg, String bgAlt, String surface,
                           String surfaceAlt, String border, String text, String textDim, String accent, String accent2) {
        Theme x = new Theme();
        x.id = id; x.name = name; x.description = desc; x.dark = dark;
        x.bg = bg; x.bgAlt = bgAlt; x.surface = surface; x.surfaceAlt = surfaceAlt; x.border = border;
        x.text = text; x.textDim = textDim; x.accent = accent; x.accent2 = accent2;
        return x;
    }

    static {
        for (Theme x : new Theme[]{
                t("gaming-red", "Gaming Red", "Deep black with a hot red edge. Built for the gaming dashboard.", true,
                        "#08070a", "#0d0b10", "#141018", "#1c1620", "#331f26", "#f4eef0", "#a89099", "#ff2d3f", "#ff7a3d"),
                t("cyberpunk-neon", "Cyberpunk Neon", "Night-city cyan and magenta over near-black glass.", true,
                        "#06060f", "#0a0a18", "#101024", "#16162f", "#26264a", "#eef0ff", "#9aa0c8", "#00f0ff", "#ff2bd6"),
                t("arctic-white", "Arctic White", "Cool light interface for daylight work.", false,
                        "#eef2f7", "#e4e9f1", "#ffffff", "#f5f8fc", "#d3dae6", "#111827", "#5b6b82", "#1f6feb", "#0aa2c0"),
                t("midnight-purple", "Midnight Purple", "Indigo depth with a violet accent.", true,
                        "#0a0714", "#0f0b1d", "#150f27", "#1d1533", "#2f2352", "#efeaff", "#a396c9", "#9d4edd", "#c77dff"),
                t("matrix-green", "Matrix Green", "Terminal green on black, minimal chrome.", true,
                        "#040805", "#071009", "#0a150c", "#0f1f13", "#1c3522", "#d8ffe4", "#7fae8c", "#00ff6a", "#37ffa8"),
                t("stealth-black", "Stealth Black", "Graphite and steel with no colour noise.", true,
                        "#0b0c10", "#111319", "#16181f", "#1d2029", "#2b2f3a", "#e9ecf2", "#98a0b0", "#d8dde8", "#8f98a8"),
                t("futuristic-blue", "Futuristic Blue", "Cold blue console look with soft glow.", true,
                        "#050a14", "#081020", "#0d1729", "#122036", "#1d3350", "#e8f1ff", "#8fa6c4", "#2f81f7", "#48d6ff"),
                t("minimal-professional", "Minimal Professional", "Quiet, dense and neutral. Least visual noise.", true,
                        "#12141a", "#171a21", "#1c1f27", "#23272f", "#2f343e", "#e6e9ee", "#9aa2af", "#5b8def", "#7f9ec9"),
                t("obsidian-flat", "Obsidian Flat", "Flat graphite slabs, square corners, no shadow at all. Nothing decorative.", true,
                        "#0a0a0b", "#0e0e10", "#121214", "#17171a", "#26262a", "#f2f2f3", "#8f9095", "#c9cdd4", "#7a7f88"),
                t("porcelain-light", "Porcelain Light", "Paper-white outline skin: hairline borders instead of fills, generous air.", false,
                        "#f7f7f4", "#eeeeea", "#ffffff", "#fafaf8", "#dedcd6", "#1b1b18", "#6b6b64", "#2b5f4a", "#8a9a5b"),
                t("neon-grid", "Neon Grid", "Monospaced terminal skin with square chips and a lit grid backdrop.", true,
                        "#050507", "#08080c", "#0c0c12", "#12121a", "#2a2a3a", "#e9f6ff", "#7d8ea0", "#39ff88", "#00c2ff"),
                t("soft-bubble", "Soft Bubble", "Very round glass bubbles over a violet glow. The softest skin in the set.", true,
                        "#0e0b12", "#151020", "#1b1428", "#241a33", "#33254a", "#f6f1ff", "#b3a4c9", "#b57bff", "#ff8ad4"),
                t("terminal-mono", "Terminal Mono", "Green-on-black console: monospace everywhere, tight padding, flat panels.", true,
                        "#0a0d0a", "#0c110c", "#0f150f", "#131b13", "#1f2b1f", "#c9f5c9", "#6f8f6f", "#4bff7a", "#d4ff4b"),
                t("editorial-sand", "Editorial Sand", "Serif headings on warm paper. Reads like a magazine, not a console.", false,
                        "#f4efe6", "#e9e2d5", "#fbf8f2", "#f1ebe0", "#d9cfbd", "#241f18", "#6d6252", "#a4552b", "#7c6a4f")
        }) builtins.put(x.id, x);

        // Shape, density and typography per skin. This is what makes two themes read as two different products:
        // surface treatment, corner geometry, border weight, shadow depth, card padding, chip shape and type family.
        skin("gaming-red",           "neon",    "radial",   10, 1, 14, 6,   34, 31, "Segoe UI",  "Segoe UI",  true);
        skin("cyberpunk-neon",       "neon",    "mesh",     12, 1, 14, 999, 30, 32, "Segoe UI",  "Segoe UI",  true);
        skin("arctic-white",         "outline", "gradient", 8,  1, 18, 6,   6,  28, "Segoe UI",  "Segoe UI",  false);
        skin("midnight-purple",      "glass",   "radial",   18, 1, 18, 999, 32, 30, "Segoe UI",  "Segoe UI",  false);
        skin("matrix-green",         "flat",    "solid",    3,  1, 12, 3,   0,  26, "Monospace", "Monospace", true);
        skin("stealth-black",        "glass",   "gradient", 14, 1, 16, 999, 26, 30, "Segoe UI",  "Segoe UI",  true);
        skin("futuristic-blue",      "glass",   "mesh",     10, 1, 15, 8,   28, 30, "Segoe UI",  "Segoe UI",  true);
        skin("minimal-professional", "flat",    "solid",    6,  0, 13, 4,   0,  26, "SansSerif", "SansSerif", false);
        skin("obsidian-flat",        "flat",    "solid",    4,  0, 12, 4,   0,  26, "SansSerif", "SansSerif", false);
        skin("porcelain-light",      "outline", "gradient", 6,  1, 20, 6,   8,  28, "Segoe UI",  "Segoe UI",  false);
        skin("neon-grid",            "neon",    "mesh",     2,  1, 14, 0,   30, 30, "Monospace", "Monospace", true);
        skin("soft-bubble",          "glass",   "radial",   26, 0, 20, 999, 40, 30, "SansSerif", "SansSerif", false);
        skin("terminal-mono",        "solid",   "solid",    2,  1, 10, 2,   0,  24, "Monospace", "Monospace", true);
        skin("editorial-sand",       "outline", "gradient", 10, 1, 22, 8,   6,  34, "Serif",     "Serif",     false);
    }

    /** Applies the shape half of a skin: geometry, density and type, as opposed to its palette. */
    private static void skin(String id, String cardStyle, String bgStyle, double radius, double borderWidth, double pad,
                             double chipRadius, double shadowBlur, double titleSize, String font, String headFont,
                             boolean uppercaseTitles) {
        Theme x = builtins.get(id);
        if (x == null) return;
        x.cardStyle = cardStyle;
        x.bgStyle = bgStyle;
        x.radius = radius;
        x.borderWidth = borderWidth;
        x.pad = pad;
        x.chipRadius = chipRadius;
        x.shadowBlur = shadowBlur;
        x.titleSize = titleSize;
        x.fontFamily = font;
        x.headingFont = headFont;
        x.uppercaseTitles = uppercaseTitles;
    }

    public static List<Theme> builtIn() { return new ArrayList<>(builtins.values()); }

    /** The bundled skin library: authored definitions with scope and target, loaded from the jar. */
    public static synchronized List<Theme> library() {
        if (libraryCache != null) return libraryCache;
        List<Theme> out = new ArrayList<>();
        // the library ships packed: one binary file with its own magic header and version, read only through
        // SkinPack. The readable JSON is a build input, not something the installed application carries.
        try (java.io.InputStream in = Themes.class.getResourceAsStream("/skins/library.rsk")) {
            if (in == null) {
                Log.warn("packed skin library resource is missing");
            } else {
                out.addAll(SkinPack.unpack(in.readAllBytes()));
            }
        } catch (Exception e) {
            Log.error("skin library could not be read", e);
        }
        libraryCache = out;
        Log.info("skin library loaded: " + out.size() + " skins");
        return out;
    }

    private static List<Theme> libraryCache;

    /** Counts every time an unknown id was resolved to the default skin. Any caller must check exists() first. */
    private static int fallbacks;

    public static int fallbackCount() { return fallbacks; }

    /**
     * Resolves a theme id. A caller that has not checked exists() first would get the default skin, so that
     * fallback is counted and logged: no path in the application may substitute a theme silently.
     */
    public static Theme byId(String id) {
        Theme t = builtins.get(id);
        if (t != null) return t.copy();
        for (Theme l : library()) if (l.id.equals(id)) return l.copy();
        for (Theme u : userThemes()) if (u.id.equals(id)) return u;
        fallbacks++;
        com.dsx.core.Log.warn("theme id not in this build: " + id + " - a caller resolved it without checking exists()");
        return builtins.get("stealth-black").copy();
    }

    /** True when this id resolves to a real skin in this build, so a saved id can be checked before use. */
    public static boolean exists(String id) {
        if (id == null) return false;
        if (builtins.containsKey(id)) return true;
        for (Theme l : library()) if (l.id.equals(id)) return true;
        for (Theme u : userThemes()) if (u.id.equals(id)) return true;
        return false;
    }

    public static boolean isBuiltIn(String id) { return builtins.containsKey(id); }

    /** The display name of any entry in this build, or the id itself when it is gone. */
    public static String name(String id) {
        if (id == null) return "";
        Theme t = builtins.get(id);
        if (t != null) return t.name;
        for (Theme l : library()) if (l.id.equals(id)) return l.name;
        for (Theme u : userThemes()) if (u.id.equals(id)) return u.name;
        return id;
    }

    public static List<Theme> userThemes() {
        List<Theme> out = new ArrayList<>();
        Path dir = AppPaths.themes();
        try {
            if (!Files.isDirectory(dir)) return out;
            try (DirectoryStream<Path> ds = Files.newDirectoryStream(dir, "*.json")) {
                for (Path p : ds) {
                    try {
                        out.add(Theme.fromMap(Json.parseObject(new String(Files.readAllBytes(p), StandardCharsets.UTF_8))));
                    } catch (Exception e) {
                        Log.warn("unreadable theme file " + p.getFileName() + ": " + Log.describe(e));
                    }
                }
            }
        } catch (Exception e) {
            Log.error("listing user themes failed", e);
        }
        out.sort(Comparator.comparing(a -> a.name));
        return out;
    }

    public static List<Theme> all() {
        List<Theme> out = new ArrayList<>(builtIn());
        out.addAll(library());
        out.addAll(userThemes());
        return out;
    }

    public static Path save(Theme t) {
        try {
            Files.createDirectories(AppPaths.themes());
            Path p = AppPaths.themes().resolve(t.id + ".json");
            Files.write(p, Json.write(t.toMap()).getBytes(StandardCharsets.UTF_8));
            Log.info("theme saved: " + t.id + " -> " + p);
            return p;
        } catch (Exception e) {
            Log.error("theme save failed", e);
            return null;
        }
    }

    public static void delete(String id) {
        try {
            if (isBuiltIn(id)) return;
            Files.deleteIfExists(AppPaths.themes().resolve(id + ".json"));
            Log.info("theme deleted: " + id);
        } catch (Exception e) {
            Log.error("theme delete failed", e);
        }
    }

    public static Theme importFile(Path p) throws Exception {
        java.util.Map<String, Object> m =
                Json.parseObjectStrict(new String(Files.readAllBytes(p), StandardCharsets.UTF_8));
        // A file that carries none of the fields a theme is made of is refused rather than imported as a blank theme.
        if (!(m.containsKey("id") || m.containsKey("name") || m.containsKey("bg") || m.containsKey("accent"))) {
            throw new IllegalArgumentException(
                    "The file is not a RYXO theme: it carries no theme fields, so nothing was imported.");
        }
        Theme t = Theme.fromMap(m);
        if (t.id == null || t.id.isBlank()) t.id = "imported-" + System.currentTimeMillis();
        if (isBuiltIn(t.id)) t.id = t.id + "-custom";
        save(t);
        return t;
    }

    /** Reads a theme from its JSON text, without saving it anywhere. Used by the encrypted theme store. */
    public static Theme fromJson(String json) throws Exception {
        java.util.Map<String, Object> m = Json.parseObjectStrict(json);
        if (!(m.containsKey("id") || m.containsKey("name") || m.containsKey("bg") || m.containsKey("accent"))) {
            throw new IllegalArgumentException("This JSON carries no theme fields, so it is not a theme.");
        }
        return Theme.fromMap(m);
    }

    public static String exportJson(Theme t) { return Json.write(t.toMap()); }

    public static List<String> ids() { return all().stream().map(x -> x.id).collect(Collectors.toList()); }
}

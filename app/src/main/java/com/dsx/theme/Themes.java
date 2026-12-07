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
                        "#12141a", "#171a21", "#1c1f27", "#23272f", "#2f343e", "#e6e9ee", "#9aa2af", "#5b8def", "#7f9ec9")
        }) builtins.put(x.id, x);
    }

    public static List<Theme> builtIn() { return new ArrayList<>(builtins.values()); }

    public static Theme byId(String id) {
        Theme t = builtins.get(id);
        if (t != null) return t.copy();
        for (Theme u : userThemes()) if (u.id.equals(id)) return u;
        return builtins.get("stealth-black").copy();
    }

    public static boolean isBuiltIn(String id) { return builtins.containsKey(id); }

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
        Theme t = Theme.fromMap(Json.parseObject(new String(Files.readAllBytes(p), StandardCharsets.UTF_8)));
        if (t.id == null || t.id.isBlank()) t.id = "imported-" + System.currentTimeMillis();
        if (isBuiltIn(t.id)) t.id = t.id + "-custom";
        save(t);
        return t;
    }

    public static String exportJson(Theme t) { return Json.write(t.toMap()); }

    public static List<String> ids() { return all().stream().map(x -> x.id).collect(Collectors.toList()); }
}

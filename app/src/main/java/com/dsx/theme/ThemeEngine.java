package com.dsx.theme;

import com.dsx.core.AppPaths;
import com.dsx.core.Log;
import javafx.application.Platform;
import javafx.scene.Scene;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/** Applies a theme to every live scene by regenerating a stylesheet. Instant, app-wide, no restart. */
public final class ThemeEngine {
    private final List<Scene> scenes = new ArrayList<>();
    private final List<Consumer<Theme>> listeners = new CopyOnWriteArrayList<>();
    /** Plain-language statements about what an apply could not do. Empty when everything resolved. */
    private final java.util.List<String> notes = new java.util.ArrayList<>();

    private Theme current = Themes.byId("stealth-black");
    private Theme base = Themes.byId("stealth-black");
    private boolean reduceEffects;
    private int generation;
    private String appCssUrl;
    private String lastCss;   // exactly what was last applied, so a late scene gets the same skin

    public void setAppCss(String url) { this.appCssUrl = url; SceneStyles.setAppCss(url); }

    public Theme current() { return current; }

    /** What the last apply could not resolve, in plain words. Empty when nothing was missing. */
    public java.util.List<String> lastNotes() { return new java.util.ArrayList<>(notes); }

    /** Bumped on every successful application, so a caller can tell whether anything changed. */
    public int generation() { return generation; }

    /** Exactly the stylesheet the engine last produced. A test reads this to prove what a theme may and may not touch. */
    public String lastCss() { return lastCss; }

    /**
     * Selectors that belong to the application's own interface. A desktop theme may not style these: the
     * interface is owned by the application skin, and this is the line that keeps the two systems apart.
     * The desktop area's own surface (.folder-tile, the desktop viewport, widget panels) is deliberately not
     * in this list, because that is what a desktop theme is for.
     */
    private static final java.util.List<String> INTERFACE_SELECTORS = java.util.List.of(
            ".root", ".nav-rail", ".nav-btn", ".nav-btn-bottom", ".nav-icon", ".nav-section",
            ".topbar", ".brand-title", ".brand-sub", ".chip", ".section-title", ".section-sub",
            ".metric-value", ".metric-note", ".metric-small", ".dsx-card", ".card", ".card-title",
            ".hero", ".hero-glow", ".ghost-button", ".page-surface", ".notice-bar", ".notice-text",
            ".dsx-accent-bar", ".eyebrow", ".badge", ".button", ".toggle-button", ".text-field",
            ".text-area", ".password-field", ".combo-box", ".choice-box", ".check-box", ".radio-button",
            ".slider", ".scroll-bar", ".list-view", ".separator", ".tab-pane", ".spinner", ".tooltip",
            ".menu-item", ".context-menu", ".label", ".scroll-pane", ".viewport", ".scroll-bar",
            // panels and pages inside the window are the skin's, not the theme's
            ".panel-inset", ".page-title", ".search-field", ".table-view", ".chart-plot-background",
            ".progress-bar", ".progress-indicator", ".assistant-bubble", ".assistant-input",
            ".empty-state", ".error-state", ".mono-small", ".technical", ".hero", ".hero-glow");

    /** Drops every rule whose selectors are all interface selectors, and keeps the rest untouched. */
    public static String withoutInterfaceChrome(String css) {
        if (css == null || css.isEmpty()) return css;
        StringBuilder out = new StringBuilder();
        int i = 0;
        while (i < css.length()) {
            int brace = css.indexOf('{', i);
            if (brace < 0) { out.append(css, i, css.length()); break; }
            int close = css.indexOf('}', brace);
            if (close < 0) { out.append(css, i, css.length()); break; }
            String head = css.substring(i, brace);
            String selectors = head;
            int comment = head.lastIndexOf("*/");
            if (comment >= 0) selectors = head.substring(comment + 2);
            String body = css.substring(brace, close + 1);
            // a rule can list several selectors: the interface ones are removed one by one and the rule keeps
            // the rest, so a mixed list cannot smuggle .nav-btn in beside .button
            StringBuilder keptSelectors = new StringBuilder();
            for (String sel : selectors.split(",")) {
                String t = sel.trim();
                if (t.isEmpty()) continue;
                boolean isInterface = false;
                for (String known : INTERFACE_SELECTORS) {
                    if (t.equals(known) || t.startsWith(known + " ") || t.startsWith(known + ":")
                            || t.startsWith(known + ".") || t.startsWith(known + ">")) { isInterface = true; break; }
                }
                if (isInterface) continue;
                if (keptSelectors.length() > 0) keptSelectors.append(", ");
                keptSelectors.append(t);
            }
            if (keptSelectors.length() > 0) {
                if (comment >= 0) out.append(head, 0, comment + 2);
                out.append(keptSelectors).append(' ').append(body);
            } else if (comment >= 0) {
                out.append(head, 0, comment);   // keep the comment above a dropped rule
            }
            i = close + 1;
        }
        return out.toString();
    }

    public boolean reduceEffects() { return reduceEffects; }

    public void setReduceEffects(boolean v) {
        reduceEffects = v;
        apply(current);
    }

    public void addListener(Consumer<Theme> c) { listeners.add(c); }

    public void register(Scene s) {
        scenes.add(s);
        SceneStyles.register(s);
        applyTo(s);
    }

    /**
     * Applies a theme by id. Returns false and changes nothing when that id is not in this build:
     * a saved or imported id that no longer resolves is reported, never quietly swapped for another theme.
     */
    public boolean apply(String themeId) {
        if (!Themes.exists(themeId)) {
            notes.clear();
            notes.add("The theme " + themeId + " is not in this build, so nothing was applied.");
            Log.warn("theme apply refused: " + themeId + " is not in this build");
            return false;
        }
        apply(Themes.byId(themeId));
        return true;
    }

    public Theme base() { return base; }

    /**
     * The skin whose colours should be painted by code that draws (charts, sparklines, gauges). When a component
     * skin is active, that is the base skin: the component only owns the one element it names.
     */
    /** True when the active skin asks for the taskbar along the bottom of the window instead of the side. */
    public boolean taskbarAtBottom() {
        Theme t = current;
        if (t == null) return false;
        if (t.isComposite()) return t.parts.containsKey("taskbar-bottom");
        return "component".equals(t.scope) && "taskbar-bottom".equals(t.target);
    }

    public Theme paint() { return "component".equals(current.scope) ? base : current; }

    public void apply(Theme t) {
        if ("composite".equals(t.scope)) { applyComposite(t); return; }
        if ("component".equals(t.scope)) { applyComponent(t); return; }
        base = t;
        current = t;
        SceneStyles.setGoverning(t);
        generation++;
        // A chosen theme owns the interface chrome, so its rules are kept whole. With no theme chosen the
        // interface rules come out and the skin paints the chrome, exactly as before.
        lastCss = SceneStyles.themeChosen() ? t.toCss(reduceEffects) : withoutInterfaceChrome(t.toCss(reduceEffects));
        Path css = writeCss(lastCss);
        for (Scene s : scenes) {
            if (css != null) attach(s, css);
        }
        applyCursorPacks();
        Log.info("theme applied: " + t.id + " (" + t.name + "), reduceEffects=" + reduceEffects);
        for (Consumer<Theme> c : listeners) {
            try { c.accept(t); } catch (Exception e) { Log.error("theme listener failed", e); }
        }
    }

    /**
     * Applies a saved arrangement: the full theme it stands on is regenerated in full, then each part it names is
     * restyled from the entry that part was taken from. Parts it does not name keep the base theme, which is what
     * the arrangement promises. Returns the number of parts actually applied, so the caller can say how many.
     */
    public int applyComposite(Theme comp) {
        notes.clear();
        String baseId = comp.baseId == null ? "" : comp.baseId;
        if (!baseId.isEmpty() && !Themes.exists(baseId)) {
            notes.add("The theme it stands on (" + baseId + ") is not in this build, so nothing was applied.");
            Log.warn("composite refused: base theme " + baseId + " is not in this build");
            return 0;
        }
        Theme baseTheme = Themes.byId(baseId.isEmpty() ? "stealth-black" : baseId);
        if ("component".equals(baseTheme.scope) || "composite".equals(baseTheme.scope)) {
            baseTheme = Themes.byId("stealth-black");
        }
        StringBuilder css = new StringBuilder(baseTheme.toCss(reduceEffects));
        int applied = 0;
        for (java.util.Map.Entry<String, String> e : comp.parts.entrySet()) {
            String sel = Theme.selectorFor(e.getKey());
            if (sel == null) continue;
            // any entry can give a part: a full theme gives that part in its own colours and geometry,
            // and a single-part entry gives the part it was authored for
            if (!Themes.exists(e.getValue())) {
                notes.add("The entry behind " + Theme.partName(e.getKey()) + " (" + e.getValue() + ") is not in this build, so that part keeps the base theme.");
                continue;
            }
            Theme src = Themes.byId(e.getValue());
            String scoped = src.scopedCss(sel);
            if (scoped != null) {
                css.append("\n").append(scoped);
                applied++;
            }
        }
        if (comp.parts.containsKey("taskbar-bottom")) applied++;   // a layout part, applied by the window itself
        base = baseTheme;
        current = comp;
        SceneStyles.setGoverning(comp);
        generation++;
        lastCss = withoutInterfaceChrome(css.toString());
        Path path = writeCss(lastCss);
        for (Scene s : scenes) {
            if (path != null) attach(s, path);
        }
        applyCursorPacks();
        Log.info("composite applied: " + comp.id + " over " + baseTheme.id + ", " + applied + " parts");
        for (Consumer<Theme> c : listeners) {
            try { c.accept(comp); } catch (Exception e) { Log.error("theme listener failed", e); }
        }
        return applied;
    }

    /**
     * Applies a component skin: the base skin is regenerated in full, then the component's own CSS is appended,
     * scoped to the one element it names. Returns false when this application has no surface for its target.
     */
    public boolean applyComponent(Theme comp) {
        notes.clear();
        String sel = Theme.selectorFor(comp.target);
        if (sel == null) {
            notes.add("This build has no surface called \"" + comp.target + "\", so that part was not applied and the rest of the theme is unchanged.");
            Log.warn("component skin " + comp.id + " targets '" + comp.target + "', which this application has no surface for");
            return false;
        }
        current = comp;
        SceneStyles.setGoverning(comp);
        generation++;
        lastCss = withoutInterfaceChrome(base.toCss(reduceEffects) + "\n" + comp.scopedCss(sel));
        Path file = writeCss(lastCss);
        for (Scene s : scenes) if (file != null) attach(s, file);
        applyCursorPacks();
        Log.info("component skin applied: " + comp.id + " -> " + sel + " over base " + base.id);
        for (Consumer<Theme> c : listeners) {
            try { c.accept(comp); } catch (Exception e) { Log.error("theme listener failed", e); }
        }
        return true;
    }

    /**
     * Applies only the named parts of {@code from} on top of {@code baseTheme}. Colour, type and shape are value
     * groups copied field by field; the element parts (taskbar, window frames, icons, clock, open apps, lock screen,
     * desktop area) are restyled by their own selector. Everything that is not named keeps the base value, which is
     * exactly what "apply these parts only" promises. Returns how many parts landed, so the caller can say so.
     */
    public int applyParts(Theme baseTheme, Theme from, java.util.List<String> parts) {
        notes.clear();
        Theme out = baseTheme.copy();
        java.util.List<String> landed = new java.util.ArrayList<>();
        java.util.List<String> refused = new java.util.ArrayList<>();
        for (String part : parts) {
            if (part == null || part.isBlank()) continue;
            switch (part) {
                case "colours" -> copyColours(out, from);
                case "type" -> copyType(out, from);
                case "shape" -> copyShape(out, from);
                case "cursors" -> out.cursorPack = from.cursorPack;
                case "sounds" -> out.soundPack = from.soundPack;
                default -> {
                    if (Theme.selectorFor(part) == null) {
                        notes.add("This build has no surface called \"" + part + "\", so that part was not applied.");
                        refused.add(part);
                        continue;
                    }
                }
            }
            landed.add(part);
        }
        StringBuilder css = new StringBuilder(out.toCss(reduceEffects));
        for (String part : landed) {
            String sel = Theme.selectorFor(part);
            if (sel == null) continue;
            String scoped = from.scopedCss(sel);
            if (scoped != null) css.append("\n").append(scoped);
        }
        out.scope = "composite";
        out.baseId = baseTheme.id;
        out.target = String.join(", ", landed);
        out.parts.clear();
        for (String part : landed) {
            String sel = Theme.selectorFor(part);
            if (sel != null) out.parts.put(part, from.id);
        }
        base = out;
        current = out;
        generation++;
        lastCss = withoutInterfaceChrome(css.toString());
        Path path = writeCss(lastCss);
        for (Scene s : scenes) if (path != null) attach(s, path);
        applyCursorPacks();
        Log.info("parts applied: " + landed.size() + " over " + baseTheme.id + " (" + String.join(", ", landed) + ")"
                + (refused.isEmpty() ? "" : ", refused: " + String.join(", ", refused)));
        for (Consumer<Theme> c : listeners) {
            try { c.accept(out); } catch (Exception e) { Log.error("theme listener failed", e); }
        }
        return landed.size();
    }

    /**
     * Gives every registered scene the cursor pack the running theme asks for, or the standard cursors when it asks
     * for none. The application's own windows only: no system cursor scheme is read, written or replaced.
     */
    private void applyCursorPacks() {
        SoundPacks.setPack(current == null ? "" : current.soundPack);
        String pack = current == null ? "" : current.cursorPack;
        for (Scene s : scenes) {
            try {
                CursorPacks.apply(s, pack);
            } catch (Exception e) {
                Log.warn("cursor pack \"" + pack + "\" could not be applied: " + Log.describe(e));
            }
        }
    }

    private static void copyColours(Theme to, Theme from) {
        to.bg = from.bg; to.bgAlt = from.bgAlt; to.surface = from.surface; to.surfaceAlt = from.surfaceAlt;
        to.border = from.border; to.text = from.text; to.textDim = from.textDim; to.accent = from.accent;
        to.accent2 = from.accent2; to.success = from.success; to.warn = from.warn; to.danger = from.danger;
        to.dark = from.dark;
    }

    private static void copyType(Theme to, Theme from) {
        to.fontFamily = from.fontFamily; to.headingFont = from.headingFont; to.fontSize = from.fontSize;
        to.titleSize = from.titleSize; to.uppercaseTitles = from.uppercaseTitles;
    }

    private static void copyShape(Theme to, Theme from) {
        to.radius = from.radius; to.glow = from.glow; to.gradientAngle = from.gradientAngle;
        to.borderWidth = from.borderWidth; to.pad = from.pad; to.chipRadius = from.chipRadius;
        to.shadowBlur = from.shadowBlur; to.accentBarHeight = from.accentBarHeight;
        to.cardStyle = from.cardStyle; to.bgStyle = from.bgStyle; to.animated = from.animated;
    }

    private void applyTo(Scene s) {
        Path css = writeCss(lastCss != null ? lastCss : withoutInterfaceChrome(current.toCss(reduceEffects)));
        if (css != null) attach(s, css);
    }

    private void attach(Scene s, Path css) {
        // the scene's list is composed in one place, so this engine can no longer drop the skin's sheet by replacing it
        SceneStyles.setThemeCss(css.toUri().toString());
    }

    private Path writeCss(Theme t) { return writeCss(t.toCss(reduceEffects)); }

    private Path writeCss(String content) {
        try {
            Path dir = AppPaths.runtimeDir();
            Files.createDirectories(dir);
            // a new file name each generation so JavaFX cannot serve a cached stylesheet
            Path f = dir.resolve("theme-" + generation + ".css");
            Files.write(f, content.getBytes(StandardCharsets.UTF_8));
            if (generation > 3) {
                try { Files.deleteIfExists(dir.resolve("theme-" + (generation - 3) + ".css")); } catch (Exception ignored) { }
            }
            return f;
        } catch (Exception e) {
            Log.error("could not write theme stylesheet", e);
            return null;
        }
    }
}

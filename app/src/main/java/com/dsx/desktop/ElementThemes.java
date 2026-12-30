package com.dsx.desktop;

import com.dsx.core.Settings;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The named per-element combinations, kept in settings.
 *
 * Saving is by name: saving the same name again replaces that combination rather than making a second one, so the list
 * does not fill with near-copies. The active combination is a name, not a copy, so editing it and saving again updates
 * what the desktop shows on the next rebuild.
 */
public final class ElementThemes {

    public static final String LIST_KEY = "desktop.elementThemes";
    public static final String ACTIVE_KEY = "desktop.elementTheme.active";

    private final Settings settings;
    private final List<ElementTheme> saved = new ArrayList<>();
    private String active = "";

    public ElementThemes(Settings settings) {
        this.settings = settings;
        load();
    }

    public void load() {
        saved.clear();
        for (Object o : settings.getList(LIST_KEY)) {
            if (o instanceof Map) {
                @SuppressWarnings("unchecked") Map<String, Object> m = (Map<String, Object>) o;
                ElementTheme t = ElementTheme.fromMap(m);
                if (!t.name.isBlank()) saved.add(t);
            }
        }
        active = settings.getString(ACTIVE_KEY, "");
    }

    public List<ElementTheme> saved() { return List.copyOf(saved); }

    public String activeName() { return active; }

    public ElementTheme active() { return find(active); }

    private ElementTheme find(String name) {
        for (ElementTheme t : saved) if (t.name.equals(name)) return t;
        return null;
    }

    /** Saves a combination under its own name, replacing any combination that already has that name. */
    public String save(ElementTheme theme) {
        if (theme == null) return com.dsx.i18n.T.t("Nothing saved: no combination was given.");
        String name = theme.name == null ? "" : theme.name.trim();
        if (name.isEmpty()) return com.dsx.i18n.T.t("Nothing saved: a combination needs a name.");
        if (theme.size() == 0 && theme.sourced() == 0) return "Nothing saved: " + name + " sets no element.";
        theme.name = name;
        ElementTheme existing = find(name);
        if (existing != null) saved.set(saved.indexOf(existing), theme);
        else saved.add(theme);
        active = name;
        persist();
        return "Saved " + name + " with " + theme.size() + (theme.size() == 1 ? " colour" : " colours")
                + " and " + theme.sourced() + (theme.sourced() == 1 ? " element from another theme." : " elements from other themes.");
    }

    /** Puts a saved combination on the desktop. */
    public String apply(String name) {
        ElementTheme t = find(name);
        if (t == null) return "Nothing applied: there is no combination called " + name + ".";
        active = t.name;
        persist();
        return "Applied " + t.name + ".";
    }

    /** Drops a combination; the desktop goes back to the theme's own colours if it was the active one. */
    public String delete(String name) {
        ElementTheme t = find(name);
        if (t == null) return "Nothing removed: there is no combination called " + name + ".";
        saved.remove(t);
        if (active.equals(name)) active = "";
        persist();
        return "Removed " + name + ".";
    }

    /** The colour for an element: the active combination's, or the theme's own when it does not set one. */
    public String accentFor(String element, String themeAccent) {
        ElementTheme t = active();
        if (t == null) return themeAccent;
        String c = t.accent(element);
        return c == null || c.isBlank() ? themeAccent : c;
    }

    /** The theme a key names, or null. */
    public static DesktopThemeSpec themeFor(String key) {
        if (key == null || key.isBlank()) return null;
        for (DesktopThemeSpec t : DesktopThemes.ALL) {
            if (t.key().equals(key) || String.valueOf(t.number).equals(key)) return t;
        }
        return null;
    }

    /**
     * The theme an element is drawn with: the current theme's palette, the look of the theme the combination names for
     * that element, and that element's colour if the combination sets one.
     */
    public DesktopThemeSpec specFor(String element, DesktopThemeSpec current) {
        if (current == null) return null;
        ElementTheme t = active();
        DesktopThemeSpec out = current;
        if (t != null) {
            DesktopThemeSpec source = themeFor(t.source(element));
            if (source != null) out = current.withLook(source);
        }
        String accent = accentFor(element, current.accent);
        return accent.equals(out.accent) ? out : out.withAccent(accent);
    }

    /** Which theme key an element takes its look from, or empty. */
    public String sourceOf(String element) {
        ElementTheme t = active();
        return t == null ? "" : t.source(element);
    }

    /** True when the element's colour comes from the combination rather than the theme. */
    public boolean overrides(String element) {
        ElementTheme t = active();
        return t != null && !t.accent(element).isBlank();
    }

    /**
     * Turns the active combination off, so every element takes its look and its colour from the theme that is applied.
     *
     * <p>This is what "apply all" means: the owner applied a theme and parts of another one stayed on screen, because a
     * saved combination was still naming a different theme for the clock, the dock or the widgets. Nothing is deleted -
     * the combination keeps its name and its values and can be turned on again from the same page.
     */
    public void clearActive() {
        if (active == null || active.isBlank()) return;
        active = "";
        persist();
    }

    private void persist() {
        List<Object> list = new ArrayList<>();
        for (ElementTheme t : saved) list.add(t.toMap());
        settings.set(LIST_KEY, list);
        settings.set(ACTIVE_KEY, active);
        settings.save();
    }

    /** What the list shows: one line per combination, with the active one marked. */
    public String summary() {
        if (saved.isEmpty()) return com.dsx.i18n.T.t("No combinations saved yet. Set a colour for an element and save the set under a name.");
        StringBuilder b = new StringBuilder();
        for (ElementTheme t : saved) {
            if (b.length() > 0) b.append('\n');
            b.append(t.name).append(t.name.equals(active) ? "  (on)" : "").append(" - ").append(t.size())
                    .append(t.size() == 1 ? " element" : " elements");
        }
        return b.toString();
    }

    /** The elements and their colours as the desktop resolves them right now, for the page and for a test. */
    public Map<String, String> resolved(DesktopThemeSpec spec) {
        Map<String, String> out = new LinkedHashMap<>();
        for (String e : ElementTheme.ELEMENTS) out.put(e, accentFor(e, spec.accent));
        return out;
    }
}

package com.dsx.ai.tools;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Turns what the owner types or says into one of RYXO's own actions.
 *
 * <p>This is a fixed vocabulary over the application's real features, not a language model choosing tools. A
 * sentence that matches nothing returns null and the page says so plainly instead of guessing.
 */
public final class Commands {

    public static final class Match {
        public final String tool;
        public final Map<String, Object> args;

        Match(String tool, Map<String, Object> args) { this.tool = tool; this.args = args; }

        @Override public String toString() {
            return tool + args;
        }
    }

    private Commands() { }

    /** The Arabic name of a page, so a spoken sentence reaches the same page as a typed one. */
    private static final Map<String, String[]> ARABIC_PAGES = Map.of(
            "settings", new String[]{"الاعدادات", "الإعدادات"},
            "themes", new String[]{"الثيمات", "الثيم"},
            "skins", new String[]{"الاسكنات", "الإسكنات"},
            "gaming", new String[]{"الالعاب", "الألعاب"},
            "clipboard", new String[]{"الكليبورد", "الحافظة"},
            "dashboard", new String[]{"الرئيسية"});

    private static final String[] ON = {"on", "start", "open", "enable", "شغل", "تشغيل", "افتح"};
    private static final String[] OFF = {"off", "stop", "close", "disable", "اقفل", "قفل", "وقف", "اطفي", "إطفاء"};

    private static boolean has(String text, String... words) {
        for (String w : words) if (text.contains(w)) return true;
        return false;
    }

    private static Match m(String tool, String key, Object value) {
        Map<String, Object> args = new LinkedHashMap<>();
        if (key != null) args.put(key, value);
        return new Match(tool, args);
    }

    /** Null when nothing in the sentence is a RYXO action. */
    public static Match parse(String raw, Set<String> pageIds) {
        if (raw == null) return null;
        String text = raw.trim().toLowerCase();
        if (text.isEmpty()) return null;

        if (has(text, "what theme", "which theme", "current state", "where am i", "الحالة", "فين انا")) {
            return m("current_state", null, null);
        }
        if (has(text, "clipboard history", "clipboard", "الكليبورد", "الحافظة") && has(text, "how many", "count", "كام")) {
            return m("clipboard_list", null, null);
        }
        int copyAt = text.indexOf("copy ");
        if (copyAt == 0 && text.contains(" to clipboard")) {
            String body = raw.trim().substring(5, raw.trim().toLowerCase().lastIndexOf(" to clipboard"));
            if (!body.isBlank()) return m("clipboard_copy", "text", body);
        }
        if (has(text, "احفظ") && has(text, "الكليبورد", "الحافظة")) {
            String body = raw.trim();
            int cut = body.indexOf("الكليبورد");
            if (cut < 0) cut = body.indexOf("الحافظة");
            body = body.substring(0, cut).replace("احفظ", "").trim();
            if (!body.isBlank()) return m("clipboard_copy", "text", body);
        }

        for (String page : pageIds) {
            String spaced = page.replace('-', ' ').replace('_', ' ');
            boolean named = has(text, " " + page, " " + spaced);
            for (String alias : ARABIC_PAGES.getOrDefault(page, new String[0])) {
                if (text.contains(alias)) named = true;
            }
            if (named && has(text, "open", "go to", "show", "افتح", "روح", "وديني", "عايز")) {
                return m("open_page", "page", page);
            }
        }

        String theme = between(text, raw, "theme");
        if (theme != null && has(text, "switch", "change", "apply", "use", "set", "غير", "غيّر", "بدل", "بدّل")) {
            return m("set_theme", "theme", theme);
        }
        String skin = between(text, raw, "skin");
        if (skin != null && has(text, "switch", "change", "apply", "use", "set", "غير", "غيّر", "بدل", "بدّل")) {
            return m("set_skin", "skin", skin);
        }

        if (has(text, "music", "track", "song", "الموسيقى", "الموسيقي", "الاغنية", "الأغنية")) {
            if (has(text, "restart", "from the start", "من الأول", "من الاول")) return m("music", "action", "restart");
            if (has(text, "next", "التالي", "بعدها")) return m("music", "action", "next");
            if (has(text, "previous", "back a track", "السابق", "اللي قبلها")) return m("music", "action", "previous");
            if (has(text, "stop", "وقف", "اقفل", "اطفي")) return m("music", "action", "stop");
            if (has(text, "pause", "hold", "اعمل باوز", "وقفها شوية")) return m("music", "action", "pause");
            if (has(text, "play", "شغل", "شغّل")) return m("music", "action", "play");
            if (has(text, "what is playing", "what's playing", "بتشغل ايه", "اي اللي شغال")) return m("music_status", null, null);
        }

        if (has(text, "gaming mode", "game mode", "وضع الالعاب", "وضع الألعاب")) {
            if (has(text, OFF)) return m("gaming_mode", "state", "off");
            if (has(text, ON)) return m("gaming_mode", "state", "on");
        }

        for (String kind : new String[]{"clock", "calendar", "notes", "media"}) {
            if (has(text, kind) && has(text, "widget", "ودجت", "ويدجت")) {
                if (has(text, "hide", "remove", "close", "take off", "شيل", "اقفل")) {
                    return m("hide_widget", "kind", kind);
                }
                if (has(text, "show", "add", "put", "open", "حط", "ضيف", "افتح")) {
                    return m("show_widget", "kind", kind);
                }
            }
        }
        return null;
    }

    /** The word after "theme" or "skin", cleaned of trailing punctuation. */
    private static String between(String lower, String raw, String keyword) {
        int at = lower.indexOf(keyword);
        if (at < 0) return null;
        String rest = raw.substring(at + keyword.length()).trim().replaceAll("^[\\s:=]+", "");
        // "theme to onyx", "theme called onyx": the name follows a small stop word
        rest = rest.replaceAll("^(to|is|called|named)\\s+", "").trim();
        if (!rest.isEmpty()) {
            String first = rest.split("\\s+")[0].replaceAll("[.،,؛;!?]+$", "");
            if (!first.isBlank() && !first.equalsIgnoreCase("the")) return first;
        }
        // "the stealth-black theme": the name comes before the keyword
        String head = raw.substring(0, at).trim();
        if (head.isEmpty()) return null;
        String[] words = head.split("\\s+");
        for (int i = words.length - 1; i >= 0; i--) {
            String w = words[i].replaceAll("[.،,؛;!?]+$", "");
            if (w.isBlank() || w.equalsIgnoreCase("the") || w.equalsIgnoreCase("a")
                    || w.equalsIgnoreCase("my") || w.equalsIgnoreCase("switch")
                    || w.equalsIgnoreCase("change") || w.equalsIgnoreCase("apply")
                    || w.equalsIgnoreCase("use") || w.equalsIgnoreCase("set")) continue;
            return w;
        }
        return null;
    }
}

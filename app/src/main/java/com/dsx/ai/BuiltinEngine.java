package com.dsx.ai;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The command engine that is always there: no network, no account, no key, no model.
 *
 * <p>It reads a question as one of a small set of intents and carries that intent out on this machine: open a page,
 * change a theme, control the player, turn gaming mode on or off, launch an installed application. It is not a
 * language model and it does not pretend to be one: when it does not recognise the question it says what it can do
 * instead of guessing. Everything it can do is in the tables below, so what the page offers and what the engine
 * answers cannot drift apart.
 */
public final class BuiltinEngine implements AiEngine {

    /** One thing the engine understands: the words that select it, and the sentence that describes it. */
    private static final class Intent {
        final String id;
        final String description;
        final List<String> words;

        Intent(String id, String description, String... words) {
            this.id = id;
            this.description = description;
            this.words = List.of(words);
        }
    }

    /** A page the engine can open, and the words that ask for it. */
    private static final class Page {
        final String id;
        final String name;
        final List<String> words;

        Page(String id, String name, String... words) {
            this.id = id;
            this.name = name;
            this.words = List.of(words);
        }
    }

    private static final List<Page> PAGES = List.of(
            new Page("dashboard", "Dashboard", "dashboard", "home", "لوحه", "الرئيسيه", "داشبورد"),
            new Page("themes", "Themes", "theme", "themes", "ثيم", "ثيمات", "الثيمات"),
            new Page("skins", "Skins", "skin", "skins", "سكين", "سكينات", "الاسكينات"),
            new Page("desktop", "Desktop", "desktop", "surface", "سطح المكتب", "الديسكتوب"),
            new Page("studio", "Studio", "studio", "استوديو", "الاستوديو"),
            new Page("theme-studio", "Theme Studio", "theme studio", "استوديو الثيم"),
            new Page("widget-studio", "Widget Studio", "widget studio", "استوديو الودجت", "الودجتس"),
            new Page("icons", "Icon Studio", "icon studio", "icons", "ايقونات", "الايقونات"),
            new Page("gaming", "Gaming", "gaming", "games", "العاب", "جيمنج", "الالعاب"),
            new Page("automation", "Automation", "automation", "اتوميشن", "الاوتوميشن"),
            new Page("clipboard", "Clipboard", "clipboard", "حافظه", "الكليبورد"),
            new Page("launcher", "Launcher", "launcher", "مشغل", "المشغل"),
            new Page("profiles", "Profiles", "profile", "profiles", "بروفايل", "بروفايلات"),
            new Page("plugins", "Plugins", "plugin", "plugins", "اضافات", "الاضافات"),
            new Page("recovery", "Backup", "backup", "restore", "نسخ احتياطي", "استرجاع"),
            new Page("modforge", "Mod Forge", "mod forge", "mods", "مود", "المودات"),
            new Page("components", "Components", "components", "مكونات", "المكونات"),
            new Page("system", "System", "system", "sensors", "نظام", "الحساسات"),
            new Page("settings", "Settings", "settings", "setting", "اعدادات", "الاعدادات"),
            new Page("integration", "Integration", "integration", "link", "ربط", "التكامل"),
            new Page("about", "About", "about", "version", "حول", "الاصدار"));

    private static final List<Intent> INTENTS = List.of(
            new Intent("help", "tell you what I can do",
                    "help", "what can you do", "commands", "ساعدني", "مساعده", "تقدر تعمل ايه", "ايه اللي تقدر"),
            new Intent("engine", "say which engine is answering",
                    "which engine", "who are you", "مين انت", "المحرك", "محرك"),
            new Intent("media-next", "skip to the next track", "next track", "next song", "التالي", "الاغنيه اللي بعدها"),
            new Intent("media-previous", "go back a track", "previous track", "previous song", "السابق", "اللي قبلها"),
            new Intent("media-pause", "pause the player", "pause", "stop the music", "وقف", "ايقاف مؤقت", "اقف"),
            new Intent("media-play", "play or resume the player", "play", "resume", "شغل", "شغلي", "كمل"));

    private final DesktopActions actions;
    private volatile boolean linked;
    private volatile String linkedEdition = "";

    public BuiltinEngine(DesktopActions actions) {
        this.actions = actions;
    }

    /** The router keeps this current so the engine can say the truth about the link when asked. */
    public void setLinkState(boolean linked, String edition) {
        this.linked = linked;
        this.linkedEdition = edition == null ? "" : edition;
    }

    @Override
    public String id() {
        return BUILTIN_COMMAND;
    }

    @Override
    public String readiness() {
        return "";
    }

    @Override
    public Answer ask(List<Turn> history, String question) {
        try {
            Answer act = action(question == null ? "" : question);
            return act != null ? act : Answer.of(unknownText(norm(question)), BUILTIN_COMMAND, false);
        } catch (RuntimeException | LinkageError e) {
            // an answer must always come back, even if a page or a player misbehaves, or a class this edition
            // was cut without is missing
            return Answer.of(EngineText.t("I could not do that on this machine.",
                    "I could not do that on this machine."), BUILTIN_COMMAND, false);
        }
    }

    /**
     * The thing this question asks this engine to do, or null when it asks for none.
     *
     * <p>The router asks this before it offers a question to a model. A desktop command is carried out here, exactly
     * and at once, because that is the part a small model cannot be trusted with: "open settings" is a page to open,
     * not a sentence to compose. Everything that is not one of these goes to the model in the editions that carry one.
     */
    public Answer act(String question) {
        try {
            return action(question == null ? "" : question);
        } catch (RuntimeException | LinkageError e) {
            return null;
        }
    }

    private Answer action(String question) {
        String q = norm(question);
        if (q.isEmpty()) return null;
        if (matchesAny(q, "help", "ساعدني", "مساعده", "commands") || q.contains("what can you do")
                || q.contains("تقدر تعمل") || q.contains("ايه اللي تقدر")) {
            return Answer.of(helpText(), BUILTIN_COMMAND, false);
        }
        if (q.contains("which engine") || q.contains("who are you") || q.contains("مين انت")
                || q.contains("المحرك") || q.contains("محرك")) {
            return Answer.of(engineText(), BUILTIN_COMMAND, false);
        }
        Answer media = media(q);
        if (media != null) return media;
        Answer theme = theme(q);
        if (theme != null) return theme;
        Answer page = page(q);
        if (page != null) return page;
        return app(q);
    }

    private Answer media(String q) {
        if (q.contains("next") || q.contains("التالي")) {
            return actions.media("next")
                    ? Answer.of(EngineText.t("Next track.", "Next track."), BUILTIN_COMMAND, true)
                    : Answer.of(EngineText.t("Nothing is playing on this machine.", "Nothing is playing on this machine."), BUILTIN_COMMAND, false);
        }
        if (q.contains("previous") || q.contains("السابق")) {
            return actions.media("previous")
                    ? Answer.of(EngineText.t("Previous track.", "Previous track."), BUILTIN_COMMAND, true)
                    : Answer.of(EngineText.t("Nothing is playing on this machine.", "Nothing is playing on this machine."), BUILTIN_COMMAND, false);
        }
        boolean pause = q.contains("pause") || q.contains("وقف") || q.contains("اقف");
        boolean play = q.contains("play") || q.contains("شغل") || q.contains("كمل");
        if (pause || play) {
            String what = pause && !play ? "pause" : (play && !pause ? "play" : "playpause");
            if (!actions.media(what)) {
                return Answer.of(EngineText.t("Nothing is playing on this machine.",
                        "Nothing is playing on this machine."), BUILTIN_COMMAND, false);
            }
            String said = "pause".equals(what) ? EngineText.t("Paused.", "Paused.")
                    : ("play".equals(what) ? EngineText.t("Playing.", "Playing.")
                    : EngineText.t("Done.", "Done."));
            return Answer.of(said, BUILTIN_COMMAND, true);
        }
        return null;
    }

    private Answer theme(String q) {
        boolean asks = q.contains("theme") || q.contains("ثيم");
        if (!asks) return null;
        boolean changes = q.contains("change") || q.contains("switch") || q.contains("apply") || q.contains("غير")
                || q.contains("بدل") || q.contains("طبق");
        if (!changes) return null;
        for (String id : actions.themes()) {
            if (id == null || id.isBlank()) continue;
            if (q.contains(norm(id))) {
                if (actions.applyTheme(id)) {
                    return Answer.of(EngineText.fmt("Applied the {0} theme.", "Applied the {0} theme.", id), BUILTIN_COMMAND, true);
                }
            }
        }
        if (actions.openPage("themes")) {
            return Answer.of(EngineText.t("I do not pick themes by name yet, so I opened the Themes page for you.",
                    "I do not pick themes by name yet, so I opened the Themes page for you."), BUILTIN_COMMAND, true);
        }
        return null;
    }

    private Answer page(String q) {
        boolean opens = q.startsWith("open") || q.contains(" open ") || q.startsWith("go to") || q.startsWith("show")
                || q.startsWith("افتح") || q.startsWith("روح") || q.startsWith("اذهب") || q.startsWith("وريني")
                || q.contains(" افتح ") || q.contains(" اذهب ");
        if (!opens) return null;
        for (Page p : PAGES) {
            if (!actions.pages().contains(p.id)) continue;
            for (String w : p.words) {
                if (q.contains(norm(w))) {
                    if (actions.openPage(p.id)) {
                        return Answer.of(EngineText.fmt("Opened {0}.", "Opened {0}.", name(p)), BUILTIN_COMMAND, true);
                    }
                }
            }
        }
        return null;
    }

    private Answer app(String q) {
        boolean launches = q.startsWith("open ") || q.startsWith("launch ") || q.startsWith("run ")
                || q.startsWith("افتح ") || q.startsWith("شغل ");
        if (!launches) return null;
        String name = q.replaceFirst("^(open|launch|run|افتح|شغل) ", "").trim();
        if (name.isEmpty()) return null;
        String problem = actions.launchApp(name);
        if (problem == null || problem.isEmpty()) {
            return Answer.of(EngineText.fmt("Opened {0}.", "Opened {0}.", name), BUILTIN_COMMAND, true);
        }
        return Answer.of(EngineText.fmt("I could not open {0}: {1}", "I could not open {0}: {1}", name, problem), BUILTIN_COMMAND, false);
    }

    private String helpText() {
        List<String> can = new ArrayList<>();
        for (Intent i : INTENTS) can.add(i.description);
        for (Page p : PAGES) {
            if (actions.pages().contains(p.id)) can.add(EngineText.fmt("open {0}", "open {0}", name(p)));
        }
        int shown = Math.min(can.size(), 10);
        String list = String.join(", ", can.subList(0, shown));
        String head = EngineText.t("I am the built-in command engine: no network, no account and no model. I carry out commands on this machine.",
                "I am the built-in command engine: no network, no account and no model. I carry out commands on this machine.");
        String tail = EngineText.t("Ask me in Arabic or English. For free-form answers, connect RYXO AI from the Integration Manager.",
                "Ask me in Arabic or English. For free-form answers, connect RYXO AI from the Integration Manager.");
        return head + "\n\n" + list + ".\n\n" + tail;
    }

    private String engineText() {
        if (linked) {
            String edition = linkedEdition.isBlank() ? "" : " (" + linkedEdition + ")";
            return EngineText.fmt("You are talking to the built-in command engine. RYXO AI%s is connected and can take over when you choose it.",
                    "You are talking to the built-in command engine. RYXO AI%s is connected and can take over when you choose it.", edition);
        }
        return EngineText.t("You are talking to the built-in command engine. RYXO AI is not connected, so nothing leaves this machine.",
                "You are talking to the built-in command engine. RYXO AI is not connected, so nothing leaves this machine.");
    }

    private String unknownText(String q) {
        List<String> can = new ArrayList<>();
        for (Page p : PAGES) {
            if (actions.pages().contains(p.id)) can.add(EngineText.fmt("open {0}", "open {0}", name(p)));
        }
        int shown = Math.min(can.size(), 6);
        String list = shown == 0 ? "" : String.join(", ", can.subList(0, shown));
        String head = EngineText.t("I did not catch that. I am a command engine, not a language model, so I only carry out what I know.",
                "I did not catch that. I am a command engine, not a language model, so I only carry out what I know.");
        String tail = list.isEmpty() ? "" : "\n\n" + EngineText.fmt("Try: {0}.", "Try: {0}.", list);
        String more = "\n\n" + EngineText.t("For a free-form answer, connect RYXO AI from the Integration Manager.",
                "For a free-form answer, connect RYXO AI from the Integration Manager.");
        return head + tail + more;
    }

    /** A page's name in the interface's own language, so an Arabic answer does not say "Opened Themes". */
    private static String name(Page p) {
        return EngineText.t(p.name, p.name);
    }

    private static boolean matchesAny(String q, String... words) {
        for (String w : words) if (q.contains(norm(w))) return true;
        return false;
    }

    /** Lower case, no diacritics, alef and yaa and taa-marbuta folded, punctuation turned into spaces. */
    static String norm(String s) {
        if (s == null) return "";
        StringBuilder b = new StringBuilder(s.length());
        for (char c : s.toLowerCase(Locale.ROOT).toCharArray()) {
            switch (c) {
                case 'أ': case 'إ': case 'آ': case 'ٱ': b.append('ا'); break;
                case 'ى': b.append('ي'); break;
                case 'ة': b.append('ه'); break;
                case 'ؤ': b.append('و'); break;
                case 'ئ': b.append('ي'); break;
                default:
                    if (c >= 0x064B && c <= 0x065F) break;   // harakat
                    else if (c == 0x0640) break;             // tatweel
                    else if (Character.isLetterOrDigit(c)) b.append(c);
                    else b.append(' ');
            }
        }
        return b.toString().replaceAll("\\s+", " ").trim();
    }

    /** What the page shows as the engine's own list, so the page and the answers cannot disagree. */
    public static Map<String, String> catalogue() {
        Map<String, String> out = new LinkedHashMap<>();
        for (Intent i : INTENTS) out.put(i.id, i.description);
        return out;
    }
}

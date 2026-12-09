package com.ryxo.ai.tools;

import com.ryxo.ai.voice.tts.ArabicTextNormalizer;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Turns what the owner types or says into one of RYXO AI's own actions.
 *
 * <p>This is a fixed vocabulary over features that are really here, not a language model choosing tools. A sentence
 * that matches nothing returns null, and the window sends it to the assistant untouched instead of guessing.
 *
 * <p>Two things are different from the handover on purpose. Desktop matched with {@code contains}, so "on" matched
 * inside "money" and a page named at the very start of a sentence never matched at all; this matches whole words. And
 * the sentence is normalised before matching, so the spellings of a hamza or a final taa marbuta reach one alias
 * instead of needing a row for each.
 */
public final class Commands {

    public static final class Match {
        public final String tool;
        public final Map<String, Object> args;

        Match(String tool, Map<String, Object> args) { this.tool = tool; this.args = args; }

        public String arg(String key) {
            Object v = args.get(key);
            return v == null ? "" : String.valueOf(v);
        }

        @Override public String toString() { return tool + args; }
    }

    private Commands() { }

    /** What the assistant is called, and the courtesies around a request, so they do not become part of an argument. */
    private static final String[] ADDRESS = {"please", "ya lisa", "ya alex", "lisa", "alex", "ليزا", "اليكس",
            "أليكس", "لو سمحت", "من فضلك", "يا", "بليز"};

    private static final String[] OPEN = {"open", "go to", "take me to", "show me", "show", "switch to",
            "افتح", "افتحي", "روح", "روحي", "وديني", "وريني", "اعرض", "اذهب", "خدني"};
    private static final String[] REMEMBER = {"remember that", "remember", "keep in mind", "note that",
            "افتكر ان", "افتكر", "احفظ", "خلي بالك من", "خلي بالك", "متنساش"};
    private static final String[] FORGET = {"forget about", "delete from memory", "remove from memory", "forget",
            "انسى", "امسح من الذاكرة", "امسح"};
    private static final String[] SPEAK = {"read out loud", "read out", "read aloud", "say", "speak",
            "قول", "اقرا", "نطق"};
    private static final String[] STOP_SPEECH = {"stop talking", "stop speaking", "be quiet",
            "اسكت", "اسكتي", "بطل كلام", "اقفل الصوت", "وقف الكلام"};
    private static final String[] NEW_CHAT = {"new conversation", "new chat", "fresh conversation", "start over",
            "محادثة جديدة", "شات جديد", "ابدأ من جديد"};
    private static final String[] STATUS = {"current state", "what is the state", "what is running", "where am i",
            "status", "الحالة", "الوضع الحالي", "فين انا", "ايه الاخبار", "اخبارك ايه"};

    /** A mode named as a mode is a command on its own; a bare "dark" needs a verb beside it. */
    private static final String[] DARK = {"dark mode", "dark theme", "الوضع الليلي", "وضع ليلي", "الليلي"};
    private static final String[] DARK_WEAK = {"dark", "الدارك"};
    private static final String[] LIGHT = {"light mode", "light theme", "الوضع النهاري", "وضع نهاري", "النهاري"};
    private static final String[] LIGHT_WEAK = {"light", "اللايت"};

    private static final String[] SWITCH = {"switch", "change", "set", "make it", "turn on", "turn off", "use",
            "غير", "غيّر", "بدل", "بدّل", "خلي", "حول", "اعمل"};
    private static final String[] TALK = {"speak", "talk", "answer", "اتكلم", "تكلم", "كلمني", "رد"};
    private static final String[] ENGLISH = {"english", "in english", "انجليزي", "انجليزى", "الانجليزية"};
    private static final String[] ARABIC = {"arabic", "in arabic", "عربي", "عربى", "العربية"};

    /** Words that add nothing to a page name: "open the memory page" names the same page as "open memory". */
    private static final String[] PAGE_FILLER = {"the", "page", "screen", "tab", "صفحة", "شاشة", "تاب"};

    /**
     * A page id and what a person calls it. The id itself always works. Only pages the caller passes in are matched,
     * so this table can never name a page the window does not have.
     */
    private static final String[][] PAGES = {
            {"chat", "chat", "conversation", "المحادثة", "الشات", "شات", "الدردشة"},
            {"voice", "voice", "الصوت", "صوت"},
            {"memory", "memory", "الذاكرة", "ذاكرة"},
            {"setup", "setup", "install", "التهيئة", "التنصيب", "تنصيب"},
            {"documents", "documents", "files", "المستندات", "مستندات", "الملفات", "ملفات"},
            {"knowledge", "knowledge", "المعرفة", "معرفة"},
            {"workflows", "workflows", "flows", "سير العمل", "ورك فلو"},
            {"extensions", "extensions", "الإضافات", "اضافات", "الاضافات"},
            {"images", "images", "pictures", "الصور", "صور"},
            {"permissions", "permissions", "الأذونات", "اذونات", "الاذونات"},
            {"notifications", "notifications", "الإشعارات", "اشعارات", "الاشعارات"},
            {"models", "models", "model", "النماذج", "نماذج", "الموديلات", "موديلات"}};

    /**
     * The actions that belong to the paired Desktop, read from the same sentence a person types.
     *
     * <p>Only the closed set of the contract, and only when the sentence names both the action and its target: the AI
     * never invents a target for the Desktop, because a target the Desktop did not publish is a refusal on its side.
     * A sentence with no target is left to the assistant to ask about, not guessed at here.
     */
    public static Match parseDesktop(String raw) {
        if (raw == null) return null;
        String s = raw.trim().toLowerCase(java.util.Locale.ROOT).replaceAll("\\s+", " ");
        for (String courtesy : ADDRESS) s = s.replace(courtesy, " ").trim();
        String[][] nouns = {{"open-app", "app", "application", "تطبيق", "برنامج"},
                {"open-game", "game", "لعبة", "لعب"},
                {"open-url", "url", "link", "رابط", "لينك"},
                {"open-file", "file", "ملف", "مستند"}};
        for (String[] row : nouns) {
            for (int i = 1; i < row.length; i++) {
                for (String verb : OPEN) {
                    String head = verb + " " + row[i] + " ";
                    int at = s.indexOf(head);
                    if (at >= 0) {
                        String target = s.substring(at + head.length()).trim();
                        if (!target.isEmpty()) return match(row[0], target);
                    }
                }
            }
        }
        // A published action id, alone or followed by its target, is the command itself: with the Desktop chosen as the
        // target a person may type the action's own name, and it must reach the Desktop rather than the assistant.
        String[] words = s.split(" ");
        if (words.length > 0 && com.ryxo.ai.bridge.ActionPermission.published(words[0])) {
            return match(words[0], words.length > 1 ? String.join(" ", java.util.Arrays.copyOfRange(words, 1,
                    words.length)) : "");
        }
        // Media: the player is named after "on" / "على", and without one there is nothing to send.
        String[][] media = {{"media-play", "play", "شغل"}, {"media-pause", "pause", "وقف"},
                {"media-next", "next", "بعدين"}};
        for (String[] row : media) {
            for (int i = 1; i < row.length; i++) {
                if (!s.startsWith(row[i] + " ") && !s.contains(" " + row[i] + " ")) continue;
                for (String on : new String[]{" on ", " على "}) {
                    int at = s.indexOf(on);
                    if (at < 0) continue;
                    String target = s.substring(at + on.length()).trim();
                    if (target.isEmpty()) continue;
                    if ("media-play".equals(row[0]) && !(s.contains("music") || s.contains("media")
                            || s.contains("الموسيقى") || s.contains("الأغاني") || s.contains("الاغاني"))) {
                        continue;
                    }
                    return match(row[0], target);
                }
            }
        }
        return null;
    }

    private static Match match(String tool, String target) {
        Map<String, Object> args = new java.util.LinkedHashMap<String, Object>();
        args.put("target", target);
        return new Match(tool, args);
    }

    /** Null when nothing in the sentence is one of the application's actions. */
    public static Match parse(String raw, Collection<String> pageIds) {
        if (raw == null) return null;
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) return null;
        String text = norm(trimmed);

        if (hasAny(text, STATUS)) return m("current_state", null, null);
        if (hasAny(text, NEW_CHAT)) return m("new_chat", null, null);
        if (hasAny(text, STOP_SPEECH)) return m("stop_speaking", null, null);

        if (hasAny(text, ENGLISH) && hasAny(text, TALK)) return m("set_language", "language", "en");
        if (hasAny(text, ARABIC) && hasAny(text, TALK)) return m("set_language", "language", "ar");

        if (hasAny(text, DARK) || (hasAny(text, DARK_WEAK) && hasAny(text, SWITCH))) {
            return m("set_theme", "mode", "dark");
        }
        if (hasAny(text, LIGHT) || (hasAny(text, LIGHT_WEAK) && hasAny(text, SWITCH))) {
            return m("set_theme", "mode", "light");
        }

        for (String page : pageIds) {
            if (!namesPage(text, page)) continue;
            if (hasAny(text, OPEN) || isOnlyPage(text, page)) return m("open_page", "page", page);
        }

        String remember = afterLeading(trimmed, REMEMBER);
        if (remember != null) return m("remember", "text", remember);
        String forget = afterLeading(trimmed, FORGET);
        if (forget != null) return m("forget", "text", forget);
        String speak = afterLeading(trimmed, SPEAK);
        if (speak != null) return m("speak", "text", speak);
        return null;
    }

    private static Match m(String tool, String key, Object value) {
        Map<String, Object> args = new LinkedHashMap<String, Object>();
        if (key != null) args.put(key, value);
        return new Match(tool, args);
    }

    /** Lower case, hamza and taa marbuta folded, single spaces: one spelling per word for matching only. */
    static String norm(String text) {
        String s = ArabicTextNormalizer.clean(text == null ? "" : text.toLowerCase(Locale.ROOT));
        s = s.replace('\u0629', '\u0647');
        s = s.replaceAll("\\s+", " ").trim();
        return s;
    }

    /** The phrase as a whole word or phrase, never as a piece of a longer word. */
    private static boolean hasWord(String text, String phrase) {
        String p = norm(phrase);
        if (p.isEmpty()) return false;
        return Pattern.compile("(?<!\\p{L})" + Pattern.quote(p) + "(?!\\p{L})").matcher(text).find();
    }

    private static boolean hasAny(String text, String[] phrases) {
        for (String p : phrases) if (hasWord(text, p)) return true;
        return false;
    }

    private static String[] aliasesFor(String page) {
        for (String[] row : PAGES) if (row[0].equals(page)) return row;
        return new String[]{page};
    }

    private static boolean namesPage(String text, String page) {
        for (String alias : aliasesFor(page)) if (hasWord(text, alias)) return true;
        return false;
    }

    /** "الذاكرة" on its own is a page, not a sentence: it opens without a verb in front of it. */
    private static boolean isOnlyPage(String text, String page) {
        String rest = strip(text, ADDRESS);
        rest = strip(rest, PAGE_FILLER);
        for (String alias : aliasesFor(page)) {
            String a = strip(norm(alias), PAGE_FILLER);
            if (!a.isEmpty() && rest.equals(a)) return true;
        }
        return false;
    }

    /** Removes every whole word of {@code words} from {@code text}. */
    private static String strip(String text, String[] words) {
        String out = text;
        for (String w : words) {
            String p = norm(w);
            if (p.isEmpty()) continue;
            out = out.replaceAll("(?<!\\p{L})" + Pattern.quote(p) + "(?!\\p{L})", " ");
        }
        return out.replaceAll("\\s+", " ").trim();
    }

    /**
     * The words after a verb at the start of the sentence, in the spelling the person used, or null when the verb is
     * not leading. "remember that I like coffee" gives "I like coffee"; "افتكر اني بحب القهوة" gives "بحب القهوة".
     */
    private static String afterLeading(String raw, String[] verbs) {
        String[] tokens = raw.trim().split("\\s+");
        String[] n = new String[tokens.length];
        for (int i = 0; i < tokens.length; i++) n[i] = norm(tokens[i]);
        int start = 0;
        while (start < n.length && isAny(n[start], ADDRESS)) start++;
        for (String verb : verbs) {
            String[] v = norm(verb).split(" ");
            if (start + v.length > n.length) continue;
            boolean same = true;
            for (int i = 0; i < v.length; i++) {
                if (!n[start + i].equals(v[i])) { same = false; break; }
            }
            if (!same) continue;
            int at = start + v.length;
            while (at < n.length && isConnector(n[at])) at++;
            StringBuilder sb = new StringBuilder();
            for (int i = at; i < tokens.length; i++) {
                if (sb.length() > 0) sb.append(' ');
                sb.append(tokens[i]);
            }
            String rest = sb.toString().trim().replaceAll("^[\\s:،,.]+", "").trim();
            return rest.isEmpty() ? null : rest;
        }
        return null;
    }

    private static boolean isAny(String token, String[] words) {
        for (String w : words) if (norm(w).equals(token)) return true;
        return false;
    }

    /** "that", "ان", "اني": the hinge between the verb and the thing being asked for. */
    private static boolean isConnector(String token) {
        return token.equals("that") || token.equals("ان") || token.equals("اني") || token.equals("اللي")
                || token.equals("بانه") || token.equals("عن");
    }
}

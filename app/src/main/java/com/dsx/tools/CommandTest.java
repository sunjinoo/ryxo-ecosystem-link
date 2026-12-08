package com.dsx.tools;

import com.dsx.ai.tools.Commands;

import java.util.Set;

/** The fixed vocabulary that turns a typed or spoken sentence into one of RYXO's own actions. */
public final class CommandTest {

    private static int checks;
    private static int failed;

    private static void check(String name, boolean ok) {
        checks++;
        if (!ok) { failed++; System.out.println("FAIL " + name); }
    }

    private static final Set<String> PAGES = Set.of("dashboard", "settings", "themes", "skins", "gaming", "clipboard");

    private static void match(String sentence, String tool, String key, String value) {
        Commands.Match m = Commands.parse(sentence, PAGES);
        boolean ok = m != null && m.tool.equals(tool)
                && (key == null || String.valueOf(m.args.get(key)).equals(value));
        check(sentence + " -> " + tool + (key == null ? "" : " " + key + "=" + value),
                ok);
        if (!ok && m != null) System.out.println("   got " + m.tool + " " + m.args);
    }

    private static void noMatch(String sentence) {
        Commands.Match m = Commands.parse(sentence, PAGES);
        check(sentence + " -> nothing", m == null);
        if (m != null) System.out.println("   got " + m.tool + " " + m.args);
    }

    public static void main(String[] args) {
        match("open settings", "open_page", "page", "settings");
        match("go to gaming", "open_page", "page", "gaming");
        match("افتح الإعدادات", "open_page", "page", "settings");
        match("switch to the stealth-black theme", "set_theme", "theme", "stealth-black");
        match("change theme to onyx", "set_theme", "theme", "onyx");
        match("apply the ryxo-nexus skin", "set_skin", "skin", "ryxo-nexus");
        match("start gaming mode", "gaming_mode", "state", "on");
        match("close game mode", "gaming_mode", "state", "off");
        match("اقفل وضع الالعاب", "gaming_mode", "state", "off");
        match("show a clock widget", "show_widget", "kind", "clock");
        match("hide the calendar widget", "hide_widget", "kind", "calendar");
        match("copy hello world to clipboard", "clipboard_copy", "text", "hello world");
        match("how many entries in the clipboard history", "clipboard_list", null, null);
        match("what theme is on", "current_state", null, null);
        match("play the music", "music", "action", "play");
        match("stop the music", "music", "action", "stop");
        match("restart the background music", "music", "action", "restart");
        match("next track", "music", "action", "next");
        match("شغل الموسيقى", "music", "action", "play");
        noMatch("write me a python script that mines bitcoin");
        noMatch("turn off my laptop");
        noMatch("");

        System.out.println("CommandTest: " + checks + " checks, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }
}

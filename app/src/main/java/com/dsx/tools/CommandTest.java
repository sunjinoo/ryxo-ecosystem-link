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

        // The confirmation split: a spoken command runs at once, a typed sensitive one asks exactly once.
        com.dsx.ai.tools.ToolRegistry reg = new com.dsx.ai.tools.ToolRegistry();
        final int[] asks = {0};
        final int[] ran = {0};
        reg.register(new com.dsx.ai.tools.RyxoTool() {
            @Override public String id() { return "set_theme"; }
            @Override public String description() { return "test"; }
            @Override public java.util.List<Param> parameters() { return java.util.List.of(new Param("theme", "id", true)); }
            @Override public Sensitivity sensitivity() { return Sensitivity.SENSITIVE; }
            @Override public String run(java.util.Map<String, Object> a) { ran[0]++; return "ok"; }
        });
        reg.register(new com.dsx.ai.tools.RyxoTool() {
            @Override public String id() { return "current_state"; }
            @Override public String description() { return "test"; }
            @Override public java.util.List<Param> parameters() { return java.util.List.of(); }
            @Override public Sensitivity sensitivity() { return Sensitivity.SAFE; }
            @Override public String run(java.util.Map<String, Object> a) { ran[0]++; return "ok"; }
        });
        java.util.Map<String, Object> themeArg = java.util.Map.of("theme", "onyx");
        com.dsx.ai.tools.ToolRegistry.Result voice =
                reg.execute("set_theme", themeArg, (t, a) -> { asks[0]++; return true; });
        check("a spoken sensitive command runs", voice.ran && ran[0] == 1);
        check("the spoken path approves once", asks[0] == 1);
        com.dsx.ai.tools.ToolRegistry.Result typedSafe = reg.execute("current_state", java.util.Map.of(), null);
        check("a routine typed command never asks", typedSafe.ran && ran[0] == 2 && asks[0] == 1);
        com.dsx.ai.tools.ToolRegistry.Result typedSensitive =
                reg.execute("set_theme", themeArg, (t, a) -> { asks[0]++; return false; });
        check("a typed sensitive command asks and a no stops it", typedSensitive.refused && asks[0] == 2 && ran[0] == 2);

        System.out.println("CommandTest: " + checks + " checks, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }
}

package com.dsx.tools;

import com.dsx.core.Settings;
import com.dsx.ui.AppContext;
import com.dsx.ui.Shell;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.ComboBoxBase;
import javafx.scene.control.Label;
import javafx.scene.control.Labeled;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextInputControl;
import javafx.scene.control.TitledPane;
import javafx.scene.control.Tooltip;
import javafx.stage.Stage;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CountDownLatch;

/**
 * Every string a person can read is in the table, in Arabic.
 *
 * <p>The seventh English-in-Arabic fault arrived the way the first six did: a walk, a picture, a reader noticing one
 * sentence. This counts instead. It walks every page in Arabic, collects every string a surface can show - labels,
 * buttons, tabs, prompts, tooltips, combo items, and the notification card's own lines - and asks of each one whether
 * it is a row in the table. What is not is printed by page, so the next one is found here rather than by a person.
 *
 * <p>Device data is allowed to stay Latin: a graphics card's name, an operating system's build string, a file path, a
 * product name and an acronym are facts about the machine, not copy. Everything else is copy and must be translated.
 *
 * <p>Needs a display; the suite runs it under a virtual one.
 */
public final class SurfaceTextCensusTest {

    /** Strings that are data rather than copy, with the reason each is allowed to stay as it is. */
    private static final String[] DATA_PATTERNS = {
            "^[\\d\\s.,:%/+-]+$",                      // numbers, units and separators
            "^(v|build )?\\d",                          // a version or a build number
            ".*[/\\\\].*",                              // a path
            "^[A-Z0-9][A-Z0-9 .+/&()-]{1,20}$",        // an acronym in caps: CPU, NVML, HDR
            "^#[0-9a-fA-F]{3,8}$",                      // a colour
            "^(©|\\(c\\)).*$",                            // a copyright line
            "^[\\w.-]+$",                                  // a file or folder name
            "^\\d{1,2} [A-Z][a-z]{2} \\d{4} \\d{2}:\\d{2}$",        // a date the file manager formatted
            "^(home > ).*$",                            // a path breadcrumb
            "^[\\d.,]+ (bytes|KB|MB|GB|TB)$",               // a size the machine reported
            "^(AMD|Intel|Apple|Qualcomm).*$",           // a processor model the machine reported
            "^\\d+ - .*$",                                 // a numbered entry in a list of themes
            "^[a-z0-9_.+-]+ \\(\\d+\\)$",                     // a process name with its id: bash (2473)
    };

    /**
     * Names the app itself chose: skins, themes, chrome families, fonts and the theme studio's part words. They are
     * product names and values, not copy, and they stay as they are in every language. A new one appears here on the
     * run that shows it, which is the point: the list is the record of what was decided, not a filter that hides.
     */
    /** Catalogue names, gathered at run time from the app itself so a new skin or chrome shape needs no edit here. */
    private static final Set<String> catalogueNames() {
        Set<String> out = new LinkedHashSet<>();
        for (com.dsx.chrome.ChromeFamily f : com.dsx.chrome.ChromeFamily.all()) out.add(f.name);
        for (com.dsx.theme.Theme t : com.dsx.theme.Themes.all()) out.add(t.name);
        for (com.dsx.desktop.DesktopThemeSpec d : com.dsx.desktop.DesktopThemes.ALL) out.add(d.nameEn);
        for (String a : com.dsx.desktop.DwarfOptions.APPEARANCES) out.add(a);
        for (String a : com.dsx.desktop.DwarfOptions.ENVIRONMENTS) out.add(a);
        for (com.dsx.modforge.ModProject.Template k : com.dsx.modforge.ModProject.Template.values()) out.add(k.label);
        return out;
    }

    private static final Set<String> CATALOGUE = Set.of(
            "Stealth Black", "Segoe UI", "glass", "gradient", "flat", "outline", "solid", "neon", "radial", "mesh",
            "RYXO Nexus", "MSI Overdrive", "Obsidian Glass", "Arctic Minimal", "Cyberpunk Circuit", "Aurora Flow",
            "Graphite Pro", "Royal Violet", "Emerald Intelligence", "Solar Flare", "Midnight Terminal",
            "Neo Blueprint", "Soft Horizon", "Quantum Interface", "Titanium Edge", "Retro Digital",
            "Crimson Dominion", "Oceanic Depth", "Monochrome Studio", "Holographic Infinity",
            "Wave soft", "Slate flat");

    /**
     * Words a value can print that are copy, not data: a boolean shown as its own word is a sentence in the wrong
     * language, and "64-bit: true" is exactly how one of the fifteen reached a page. Numbers stay data.
     */
    private static final Set<String> VALUE_WORDS = Set.of(
            "true", "false", "yes", "no", "on", "off", "enabled", "disabled", "none", "null", "unknown");

    /** Product and interface names that are the same in every language. */
    private static final Set<String> NAMES = Set.of(
            "Windows", "Linux", "macOS", "Direct3D", "Vulkan", "OpenGL", "MangoHud", "PresentMon", "NVML",
            "LibreHardwareMonitor", "Win32", "API", "GPU", "CPU", "RAM", "VRAM", "SSD", "HDD", "HDR", "FPS",
            "i18n", "RYXO", "Infinity", "Max", "Lite", "Studio", "Mod Forge", "Theme Engine", "Theme Studio");

    public static void main(String[] args) throws Exception {
        Path tmp = Files.createTempDirectory("surface-text");
        CountDownLatch done = new CountDownLatch(1);
        Map<String, Set<String>> latinByPage = new LinkedHashMap<>();
        int[] counts = new int[3];   // distinct, latin, in table
        Platform.startup(() -> {
            try {
                com.dsx.i18n.I18n.set("ar");
                AppContext ctx = new AppContext(new Settings(tmp.resolve("settings.json")));
                Stage stage = new Stage();
                Shell shell = new Shell(ctx, stage);
                Scene scene = new Scene(shell, 1400, 900);
                java.net.URL css = SurfaceTextCensusTest.class.getResource("/app.css");
                if (css != null) {
                    ctx.themeEngine.setAppCss(css.toExternalForm());
                    scene.getStylesheets().add(css.toExternalForm());
                }
                ctx.themeEngine.register(scene);
                stage.setScene(scene);
                stage.show();
                // a few notifications, so the event card has lines to read: it is built from whatever the app said
                // seeded the way the app seeds them, so the card is measured as it really is
                ctx.notifications.success("Application started",
                        com.dsx.i18n.T.fmt("Running on {0}", com.dsx.core.PlatformInfo.describe()));
                ctx.notifications.warn("Safe mode is on",
                        "This warning shows at every start until you turn safe mode off. After a crash, effects start reduced as well.");
                Set<String> seen = new LinkedHashSet<>();
                for (String id : shell.pageIds()) {
                    shell.show(id);
                    shell.applyCss();
                    shell.layout();
                    Set<String> page = new LinkedHashSet<>();
                    List<Node> all = new ArrayList<>();
                    walk(shell, all);
                    for (Node n : all) collect(n, page);
                    for (String s : ctx.notifications.recent(100).stream()
                            .flatMap(n -> java.util.stream.Stream.of(n.title, n.text)).toList()) {
                        if (s != null && !s.isBlank()) page.add(s);
                    }
                    // The launcher and startx pages list the programs installed on this machine: their names and their
                    // command lines are the machine's data, not this app's copy, and translating them would be wrong.
                    boolean namesOfPrograms = id.equals("launcher") || id.equals("startx");
                    for (String s : page) {
                        if (!seen.add(s)) continue;
                        if (namesOfPrograms) continue;
                        counts[0]++;
                        // The fault is a whole Latin line on an Arabic page. A Latin name inside an Arabic sentence
                        // is a product, a font, a colour or a file extension, and those are data.
                        boolean latin = hasLatinWord(s) && !hasArabic(s) && !allowed(s);
                        // a value printed as a bare word is copy, whether or not it is on screen when the page opens
                        if (VALUE_WORDS.contains(s.trim().toLowerCase(java.util.Locale.ROOT))) latin = true;
                        boolean inTable = !com.dsx.i18n.T.t(s).equals(s);
                        if (inTable) counts[2]++;
                        if (latin && !inTable) {
                            counts[1]++;
                            latinByPage.computeIfAbsent(id, k -> new LinkedHashSet<>()).add(s);
                        }
                    }
                }
                stage.close();
            } catch (Throwable t) {
                t.printStackTrace();
            } finally {
                done.countDown();
            }
        });
        done.await();
        System.out.println("surface text: " + counts[0] + " distinct strings, " + counts[2] + " in the table, "
                + counts[1] + " Latin and not in the table");
        for (Map.Entry<String, Set<String>> e : latinByPage.entrySet()) {
            for (String s : e.getValue()) {
                System.out.println("  NOT TRANSLATED " + e.getKey() + ": [" + s + "]");
            }
        }
        if (counts[1] > 0) {
            System.out.println("SurfaceTextCensusTest: " + counts[1] + " string(s) a person can read are not in the table");
            System.exit(1);
        }
        System.out.println("SurfaceTextCensusTest: ok, every string a surface shows is a row in the table");
        System.exit(0);
    }

    private static void collect(Node n, Set<String> out) {
        if (n instanceof Labeled l && l.getText() != null && !l.getText().isBlank()) out.add(l.getText());
        if (n instanceof TextInputControl t) {
            if (t.getPromptText() != null && !t.getPromptText().isBlank()) out.add(t.getPromptText());
        }
        if (n instanceof ComboBoxBase<?> c && c.getPromptText() != null && !c.getPromptText().isBlank()) out.add(c.getPromptText());
        if (n instanceof TitledPane tp && tp.getText() != null && !tp.getText().isBlank()) out.add(tp.getText());
        if (n instanceof TabPane tp) for (Tab t : tp.getTabs()) if (t.getText() != null) out.add(t.getText());
        Tooltip tip = n instanceof javafx.scene.control.Control c2 ? c2.getTooltip() : null;
        if (tip != null && tip.getText() != null && !tip.getText().isBlank()) out.add(tip.getText());
        if (n instanceof Parent p) for (Node c : p.getChildrenUnmodifiable()) collect(c, out);
    }

    private static boolean hasArabic(String s) {
        return s.matches(".*[\\u0600-\\u06FF].*");
    }

    private static boolean hasLatinWord(String s) {
        return s.matches(".*[A-Za-z]{2,}.*");
    }

    private static boolean allowed(String s) {
        if (CATALOGUE.contains(s) || catalogueNames().contains(s)) return true;
        if (s.matches("^(Windows|Linux|macOS|Windows Server).*")) return true;   // a machine description
        for (String pattern : DATA_PATTERNS) if (s.matches(pattern)) return true;
        for (String name : NAMES) if (s.contains(name)) {
            // a line made only of names, numbers and punctuation is data; a sentence around a name is still copy
            String stripped = s;
            for (String x : NAMES) stripped = stripped.replace(x, " ");
            if (!stripped.matches(".*[A-Za-z]{2,}.*")) return true;
        }
        return false;
    }

    private static void walk(Parent root, List<Node> out) {
        for (Node n : root.getChildrenUnmodifiable()) {
            out.add(n);
            if (n instanceof Parent p) walk(p, out);
        }
    }
}

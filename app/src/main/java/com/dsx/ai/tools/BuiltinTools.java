package com.dsx.ai.tools;

import com.dsx.desktop.DesktopThemeSpec;
import com.dsx.desktop.DesktopThemes;
import com.dsx.i18n.I18n;
import com.dsx.ui.AppContext;
import com.dsx.ui.Shell;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The actions Lisa can actually take in RYXO today. Every one of them is performed by the application, not by a
 * shell command, and every one reports what it really did.
 */
public final class BuiltinTools {

    private BuiltinTools() {
    }

    public static void register(ToolRegistry registry, Shell shell, AppContext ctx) {
        registry.register(openPage(shell));
        registry.register(listThemes());
        registry.register(systemInfo());
        registry.register(setLanguage(ctx));
        AppCommandTools.register(registry, shell, ctx);
    }

    private static RyxoTool openPage(Shell shell) {
        return new RyxoTool() {
            @Override public String id() { return "open_page"; }
            @Override public String description() { return "Open one of RYXO's own pages, for example settings or themes."; }
            @Override public List<Param> parameters() { return List.of(new Param("page", "page id", true)); }
            @Override public Sensitivity sensitivity() { return Sensitivity.SAFE; }
            @Override public String run(Map<String, Object> args) {
                String page = String.valueOf(args.get("page"));
                if (!shell.pageIds().contains(page)) {
                    throw new IllegalArgumentException("there is no page called " + page
                            + "; the pages are " + String.join(", ", shell.pageIds()));
                }
                shell.show(page);
                return "Opened " + page + ".";
            }
        };
    }

    private static RyxoTool listThemes() {
        return new RyxoTool() {
            @Override public String id() { return "list_themes"; }
            @Override public String description() { return "Count the installed desktop themes and name a few."; }
            @Override public List<Param> parameters() { return List.of(); }
            @Override public Sensitivity sensitivity() { return Sensitivity.SAFE; }
            @Override public String run(Map<String, Object> args) {
                List<DesktopThemeSpec> all = DesktopThemes.ALL;
                List<String> names = new ArrayList<>();
                for (int i = 0; i < Math.min(6, all.size()); i++) names.add(all.get(i).nameEn);
                return all.size() + " themes are installed, starting with " + String.join(", ", names) + ".";
            }
        };
    }

    private static RyxoTool systemInfo() {
        return new RyxoTool() {
            @Override public String id() { return "system_info"; }
            @Override public String description() { return "Report the operating system, the Java runtime and the memory this machine has."; }
            @Override public List<Param> parameters() { return List.of(); }
            @Override public Sensitivity sensitivity() { return Sensitivity.SAFE; }
            @Override public String run(Map<String, Object> args) {
                Runtime r = Runtime.getRuntime();
                long mb = 1024L * 1024L;
                return System.getProperty("os.name") + " " + System.getProperty("os.version")
                        + ", " + System.getProperty("os.arch")
                        + ", " + r.availableProcessors() + " cores"
                        + ", max heap " + (r.maxMemory() / mb) + " MB"
                        + ", in use " + ((r.totalMemory() - r.freeMemory()) / mb) + " MB.";
            }
        };
    }

    private static RyxoTool setLanguage(AppContext ctx) {
        return new RyxoTool() {
            @Override public String id() { return "set_language"; }
            @Override public String description() { return "Change the interface language."; }
            @Override public List<Param> parameters() { return List.of(new Param("code", "language code such as en or ar", true)); }
            @Override public Sensitivity sensitivity() { return Sensitivity.SENSITIVE; }
            @Override public String run(Map<String, Object> args) {
                String code = String.valueOf(args.get("code"));
                boolean known = false;
                for (I18n.Lang l : I18n.shippable()) if (l.code.equals(code)) known = true;
                if (!known) throw new IllegalArgumentException("there is no language called " + code + " in this build");
                I18n.set(code);
                ctx.settings.set("ui.language", code);
                ctx.settings.save();
                return "The interface language is now " + code + ".";
            }
        };
    }
}

package com.dsx.ai.tools;

import com.dsx.ui.AppContext;
import com.dsx.ui.Shell;

import java.util.List;
import java.util.Map;

/**
 * The actions Lisa performs inside RYXO itself: pages, themes, skins, gaming mode, widgets, clipboard.
 *
 * <p>Every one of them is something the application already does for the owner by hand. None of them runs a
 * system command, and none of them claims control of the operating system. Anything the owner can see change
 * asks first.
 */
public final class AppCommandTools {

    private AppCommandTools() { }

    public static void register(ToolRegistry registry, Shell shell, AppContext ctx) {
        registry.register(setTheme(ctx));
        registry.register(setSkin(ctx));
        registry.register(listSkins(ctx));
        registry.register(gamingMode(ctx));
        registry.register(showWidget(ctx));
        registry.register(hideWidget(ctx));
        registry.register(clipboardCopy(ctx));
        registry.register(clipboardList(ctx));
        registry.register(currentState(ctx, shell));
        registry.register(music(ctx));
        registry.register(musicStatus(ctx));
        registry.register(installBundle(ctx));
    }

    private static String arg(Map<String, Object> args, String name) {
        Object v = args.get(name);
        String s = v == null ? "" : String.valueOf(v).trim();
        if (s.isEmpty()) throw new IllegalArgumentException("this action needs " + name + ".");
        return s;
    }

    private static RyxoTool setTheme(AppContext ctx) {
        return new RyxoTool() {
            @Override public String id() { return "set_theme"; }
            @Override public String description() { return "Switch the desktop to one of the installed themes, by id."; }
            @Override public List<Param> parameters() { return List.of(new Param("theme", "theme id, for example stealth-black", true)); }
            @Override public Sensitivity sensitivity() { return Sensitivity.SENSITIVE; }
            @Override public String run(Map<String, Object> args) {
                String id = arg(args, "theme");
                if (!ctx.themeEngine.apply(id)) {
                    throw new IllegalArgumentException("there is no theme called " + id
                            + ". Ask for list_themes to see the installed ones.");
                }
                return "The desktop is now on " + ctx.themeEngine.current().name + ".";
            }
        };
    }

    private static RyxoTool setSkin(AppContext ctx) {
        return new RyxoTool() {
            @Override public String id() { return "set_skin"; }
            @Override public String description() { return "Switch the interface to one of the installed skins, by id."; }
            @Override public List<Param> parameters() { return List.of(new Param("skin", "skin id, for example ryxo-nexus", true)); }
            @Override public Sensitivity sensitivity() { return Sensitivity.SENSITIVE; }
            @Override public String run(Map<String, Object> args) {
                String id = arg(args, "skin");
                if (!ctx.appSkins.apply(id)) {
                    throw new IllegalArgumentException("there is no skin called " + id + ".");
                }
                return "The interface is now on the " + ctx.appSkins.current().name + " skin.";
            }
        };
    }

    private static RyxoTool listSkins(AppContext ctx) {
        return new RyxoTool() {
            @Override public String id() { return "list_skins"; }
            @Override public String description() { return "Name the installed skins."; }
            @Override public List<Param> parameters() { return List.of(); }
            @Override public Sensitivity sensitivity() { return Sensitivity.SAFE; }
            @Override public String run(Map<String, Object> args) {
                StringBuilder b = new StringBuilder();
                for (com.dsx.appskin.AppSkin s : com.dsx.appskin.AppSkins.all()) {
                    if (b.length() > 0) b.append(", ");
                    b.append(s.id);
                }
                return "The installed skins are " + b + ".";
            }
        };
    }

    private static RyxoTool gamingMode(AppContext ctx) {
        return new RyxoTool() {
            @Override public String id() { return "gaming_mode"; }
            @Override public String description() { return "Turn RYXO's own gaming mode on or off."; }
            @Override public List<Param> parameters() { return List.of(new Param("state", "on or off", true)); }
            @Override public Sensitivity sensitivity() { return Sensitivity.SENSITIVE; }
            @Override public String run(Map<String, Object> args) {
                String state = arg(args, "state").toLowerCase();
                if (state.equals("on")) {
                    if (ctx.gaming.active()) return "Gaming mode was already on.";
                    ctx.gaming.activate("asked by the assistant", "");
                    return "Gaming mode is on.";
                }
                if (state.equals("off")) {
                    if (!ctx.gaming.active()) return "Gaming mode was already off.";
                    ctx.gaming.deactivate("asked by the assistant");
                    return "Gaming mode is off.";
                }
                throw new IllegalArgumentException("state must be on or off.");
            }
        };
    }

    private static RyxoTool showWidget(AppContext ctx) {
        return new RyxoTool() {
            @Override public String id() { return "show_widget"; }
            @Override public String description() { return "Put one of RYXO's desktop widgets on the desktop."; }
            @Override public List<Param> parameters() { return List.of(new Param("kind", "clock, calendar, notes or media", true)); }
            @Override public Sensitivity sensitivity() { return Sensitivity.SENSITIVE; }
            @Override public String run(Map<String, Object> args) {
                com.dsx.widgets.WidgetKind kind = widgetKind(arg(args, "kind"));
                ctx.widgets.add(kind);
                return "A " + kind.name().toLowerCase() + " widget is on the desktop.";
            }
        };
    }

    private static RyxoTool hideWidget(AppContext ctx) {
        return new RyxoTool() {
            @Override public String id() { return "hide_widget"; }
            @Override public String description() { return "Take the first visible widget of one kind off the desktop."; }
            @Override public List<Param> parameters() { return List.of(new Param("kind", "clock, calendar, notes or media", true)); }
            @Override public Sensitivity sensitivity() { return Sensitivity.SENSITIVE; }
            @Override public String run(Map<String, Object> args) {
                com.dsx.widgets.WidgetKind kind = widgetKind(arg(args, "kind"));
                for (com.dsx.widgets.Widget w : ctx.widgets.widgets()) {
                    if (w.kind == kind && w.visible) {
                        ctx.widgets.toggle(w);
                        return "The " + kind.name().toLowerCase() + " widget is off the desktop.";
                    }
                }
                return "There was no visible " + kind.name().toLowerCase() + " widget to take off.";
            }
        };
    }

    private static com.dsx.widgets.WidgetKind widgetKind(String text) {
        String t = text.trim().toLowerCase();
        for (com.dsx.widgets.WidgetKind k : com.dsx.widgets.WidgetKind.values()) {
            if (k.name().equalsIgnoreCase(t)) return k;
        }
        throw new IllegalArgumentException("there is no widget called " + text + ".");
    }

    private static RyxoTool clipboardCopy(AppContext ctx) {
        return new RyxoTool() {
            @Override public String id() { return "clipboard_copy"; }
            @Override public String description() { return "Keep a piece of text in RYXO's clipboard history."; }
            @Override public List<Param> parameters() { return List.of(new Param("text", "the text to keep", true)); }
            @Override public Sensitivity sensitivity() { return Sensitivity.SENSITIVE; }
            @Override public String run(Map<String, Object> args) {
                String text = arg(args, "text");
                if (ctx.clipboard.add(text) == null) return "That text was already the newest entry.";
                return "Kept " + text.length() + " characters in the clipboard history.";
            }
        };
    }

    private static RyxoTool clipboardList(AppContext ctx) {
        return new RyxoTool() {
            @Override public String id() { return "clipboard_list"; }
            @Override public String description() { return "Report how many entries the clipboard history holds."; }
            @Override public List<Param> parameters() { return List.of(); }
            @Override public Sensitivity sensitivity() { return Sensitivity.SENSITIVE; }
            @Override public String run(Map<String, Object> args) {
                int n = ctx.clipboard.size();
                return n == 0 ? "The clipboard history is empty." : "The clipboard history holds " + n + " entries, "
                        + ctx.clipboard.pinnedCount() + " of them pinned.";
            }
        };
    }

    private static RyxoTool installBundle(AppContext ctx) {
        return new RyxoTool() {
            @Override public String id() { return "install_bundle"; }
            @Override public String description() {
                return "Install whichever of the publisher's seven files are in a folder, and say which are still missing.";
            }
            @Override public List<Param> parameters() { return List.of(new Param("folder", "the folder holding the .ryxo files", true)); }
            @Override public Sensitivity sensitivity() { return Sensitivity.SENSITIVE; }
            @Override public String run(Map<String, Object> args) {
                java.nio.file.Path folder = java.nio.file.Path.of(arg(args, "folder"));
                if (!java.nio.file.Files.isDirectory(folder)) {
                    throw new IllegalArgumentException("there is no folder at " + folder + ".");
                }
                com.dsx.pkg.BundleInstaller.Report r = com.dsx.pkg.BundleInstaller.install(
                        folder, com.dsx.core.AppPaths.root(), com.dsx.pkg.BundleInstaller.APP_VERSION,
                        com.dsx.pkg.PublisherKeys.trusted(), new com.dsx.pkg.LocalKeyProvider());
                return r.summary();
            }
        };
    }

    private static RyxoTool music(AppContext ctx) {
        return new RyxoTool() {
            @Override public String id() { return "music"; }
            @Override public String description() {
                return "Tell the desktop's music player what to do: play, pause, stop, next, previous, restart.";
            }
            @Override public List<Param> parameters() { return List.of(new Param("action", "play, pause, stop, next, previous or restart", true)); }
            @Override public Sensitivity sensitivity() { return Sensitivity.SENSITIVE; }
            @Override public String run(Map<String, Object> args) {
                String action = arg(args, "action").toLowerCase();
                com.dsx.desktop.MediaSession media = ctx.media;
                com.dsx.desktop.MediaSession.Now now = media.snapshot();
                if (!now.available) {
                    throw new IllegalStateException("There is no desktop music player to talk to right now. "
                            + now.reason);
                }
                boolean ok;
                switch (action) {
                    case "play": ok = media.playPause(); break;
                    case "pause": ok = media.playPause(); break;
                    case "stop": ok = media.stop(); break;
                    case "next": ok = media.next(); break;
                    case "previous": ok = media.previous(); break;
                    case "restart": ok = media.stop() && media.playPause(); break;
                    default: throw new IllegalArgumentException("action must be play, pause, stop, next, previous or restart.");
                }
                if (!ok) throw new IllegalStateException("The music player did not accept that command.");
                return "The desktop music player was told to " + action + ".";
            }
        };
    }

    private static RyxoTool musicStatus(AppContext ctx) {
        return new RyxoTool() {
            @Override public String id() { return "music_status"; }
            @Override public String description() { return "Say what the desktop's music player is playing, if one is running."; }
            @Override public List<Param> parameters() { return List.of(); }
            @Override public Sensitivity sensitivity() { return Sensitivity.SAFE; }
            @Override public String run(Map<String, Object> args) {
                com.dsx.desktop.MediaSession.Now now = ctx.media.snapshot();
                return now.available ? now.describe() : now.reason;
            }
        };
    }

    private static RyxoTool currentState(AppContext ctx, Shell shell) {
        return new RyxoTool() {
            @Override public String id() { return "current_state"; }
            @Override public String description() { return "Say which theme, skin, page and gaming state RYXO is in."; }
            @Override public List<Param> parameters() { return List.of(); }
            @Override public Sensitivity sensitivity() { return Sensitivity.SAFE; }
            @Override public String run(Map<String, Object> args) {
                return "Theme " + ctx.themeEngine.current().name
                        + ", skin " + ctx.appSkins.current().name
                        + ", gaming mode " + (ctx.gaming.active() ? "on" : "off")
                        + ", language " + ctx.settings.getString("ui.language", "en") + ".";
            }
        };
    }
}

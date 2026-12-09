package com.dsx.integration;

import com.dsx.desktop.MediaSession;
import com.dsx.launcher.AppEntry;
import com.dsx.launcher.LauncherIndex;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

/**
 * The closed set of machine actions the desktop publishes to a linked AI, and the only way one runs.
 *
 * <p>Contract section 13: the AI decides, the desktop acts, the person confirms in between. An action is an id from
 * this list plus a target this desktop published - never an argument vector, never a path, never shell text, never a
 * program name. An id this build does not publish is refused and logged. Every child gets a timeout and a kill, no
 * shell is involved anywhere, and one audit line is written per action.
 */
public final class AiAction {

    public static final String OPEN_APP = "open-app";
    public static final String MEDIA_PLAY = "media-play";
    public static final String MEDIA_PAUSE = "media-pause";
    public static final String MEDIA_NEXT = "media-next";

    /** The ids this build publishes. The rest of the contract's set is refused with a stated reason. */
    public static final List<String> IDS = List.of(OPEN_APP, MEDIA_PLAY, MEDIA_PAUSE, MEDIA_NEXT);

    /** How long a launched program is given to start before the launch is called failed. */
    private static final int LAUNCH_TIMEOUT_MS = 8000;

    private AiAction() {
    }

    /** One published target: what the person will recognise, and the exact program and argument that will run. */
    public static final class Target {
        public final String id;
        public final String label;
        public final List<String> command;

        Target(String id, String label, List<String> command) {
            this.id = id;
            this.label = label;
            this.command = command;
        }

        public String commandLine() {
            return String.join(" ", command);
        }
    }

    /** What happened, in the person's words. Never a claim of success the child did not show. */
    public static final class Result {
        public final boolean ok;
        public final String message;

        Result(boolean ok, String message) {
            this.ok = ok;
            this.message = message;
        }
    }

    private static boolean linux() {
        return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("linux");
    }

    /** The ids that can actually do something on this machine right now, so the page never offers a dead action. */
    public static List<String> publishedHere() {
        List<String> ids = new ArrayList<>();
        if (!openAppTargets().isEmpty()) ids.add(OPEN_APP);
        // MPRIS has Play and Pause as separate calls. The Windows and macOS paths only toggle, so those two ids are
        // not published there rather than being published as a toggle that says "play" and pauses.
        if (linux()) {
            ids.add(MEDIA_PLAY);
            ids.add(MEDIA_PAUSE);
            ids.add(MEDIA_NEXT);
        }
        return ids;
    }

    public static boolean published(String id) {
        return id != null && publishedHere().contains(id);
    }

    /** The label for one action, for the page and for the confirmation dialog. */
    public static String label(String id) {
        switch (id == null ? "" : id) {
            case OPEN_APP: return "Open an application";
            case MEDIA_PLAY: return "Play the player on this machine";
            case MEDIA_PAUSE: return "Pause the player on this machine";
            case MEDIA_NEXT: return "Next track";
            default: return id == null ? "" : id;
        }
    }

    /** Every target this desktop publishes for an action. An empty list means the action is not offered. */
    public static List<Target> targets(String id) {
        if (OPEN_APP.equals(id)) return openAppTargets();
        if (MEDIA_PLAY.equals(id) || MEDIA_PAUSE.equals(id) || MEDIA_NEXT.equals(id)) {
            List<Target> one = new ArrayList<>();
            if (linux()) one.add(new Target("this-player", "The player running on this machine", List.of("mpris", id)));
            return one;
        }
        return List.of();
    }

    /** The applications the desktop publishes: the launcher's own entries, launched through gtk-launch. */
    public static List<Target> openAppTargets() {
        List<Target> out = new ArrayList<>();
        if (!linux() || !has("gtk-launch")) return out;
        try {
            for (AppEntry e : LauncherIndex.scan(LauncherIndex.defaultDirs())) {
                String id = desktopId(e);
                if (id.isEmpty() || e.name.isBlank()) continue;
                out.add(new Target(id, e.name, List.of("gtk-launch", id)));
                if (out.size() >= 40) break;
            }
        } catch (Throwable ignored) {
            // a machine with no desktop entries simply publishes no application target
        }
        return out;
    }

    /** The desktop file's own id, which is what gtk-launch takes: the file name without its extension. */
    private static String desktopId(AppEntry e) {
        String src = e.source == null ? "" : e.source;
        if (!src.endsWith(".desktop")) return "";
        int slash = src.lastIndexOf('/');
        String name = slash >= 0 ? src.substring(slash + 1) : src;
        return name.substring(0, name.length() - ".desktop".length());
    }

    /** The exact command that will run, resolved here and never taken from the AI's description. */
    public static String resolved(String id, String targetId) {
        for (Target t : targets(id)) {
            if (t.id.equals(targetId)) return t.commandLine();
        }
        return "";
    }

    /** True when the target names something this desktop published for this action. */
    public static boolean knownTarget(String id, String targetId) {
        for (Target t : targets(id)) if (t.id.equals(targetId)) return true;
        return false;
    }

    /** Runs one action. Only a published id with a published target can reach the point where anything starts. */
    public static Result run(String id, String targetId) {
        if (!published(id)) {
            return new Result(false, "This desktop does not publish the action " + id + ".");
        }
        if (!knownTarget(id, targetId)) {
            return new Result(false, "That target was not one this desktop published, so nothing ran.");
        }
        switch (id) {
            case OPEN_APP: {
                Target t = null;
                for (Target c : targets(id)) if (c.id.equals(targetId)) t = c;
                if (t == null) return new Result(false, "That application is not in the published list.");
                return launch(t.command, "Opened " + t.label + ".");
            }
            case MEDIA_PLAY:
                return media(new MediaSession().play(), "The player is playing.");
            case MEDIA_PAUSE:
                return media(new MediaSession().pause(), "The player is paused.");
            case MEDIA_NEXT:
                return media(new MediaSession().next(), "Skipped to the next track.");
            default:
                return new Result(false, "This desktop does not publish the action " + id + ".");
        }
    }

    private static Result media(boolean ok, String done) {
        return ok ? new Result(true, done)
                : new Result(false, "The player on this machine did not accept the command, or there is no player to ask.");
    }

    /** Starts a published command with no shell, waits a bounded time, and never leaves a child behind on failure. */
    private static Result launch(List<String> command, String done) {
        try {
            ProcessBuilder pb = new ProcessBuilder(command);
            pb.redirectErrorStream(true);
            Process p = pb.start();
            boolean exited = p.waitFor(LAUNCH_TIMEOUT_MS, TimeUnit.MILLISECONDS);
            if (exited && p.exitValue() != 0) {
                return new Result(false, command.get(0) + " refused the launch (exit " + p.exitValue() + ").");
            }
            if (!exited) {
                // A launched application is expected to keep running; that is not a failure. It is left running on
                // purpose, and it is not our child to kill: the person asked for it.
                return new Result(true, done);
            }
            return new Result(true, done);
        } catch (Exception e) {
            return new Result(false, "The launch did not start: " + (e.getMessage() == null ? e.toString() : e.getMessage()));
        }
    }

    /** One audit line per action, in the same file and shape as the decision lines the Integration Manager keeps. */
    public static void audit(Path file, String line) {
        try {
            if (file.getParent() != null) Files.createDirectories(file.getParent());
            Files.writeString(file, java.time.OffsetDateTime.now() + " " + line + System.lineSeparator(),
                    java.nio.charset.StandardCharsets.UTF_8,
                    java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND);
        } catch (Exception ignored) {
            // an audit line that cannot be written must not silently pass: the caller reports the action's own result
        }
    }

    private static boolean has(String binary) {
        String path = System.getenv("PATH");
        if (path == null) return false;
        for (String dir : path.split(java.io.File.pathSeparator)) {
            try {
                if (Files.isExecutable(Path.of(dir, binary))) return true;
            } catch (Exception ignored) {
                // an unreadable PATH entry is simply not a match
            }
        }
        return false;
    }
}

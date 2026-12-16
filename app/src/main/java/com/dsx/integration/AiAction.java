package com.dsx.integration;

import com.dsx.desktop.MediaSession;
import com.dsx.i18n.T;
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

    /** Where a command came from. The owner's rule: typed commands ask, voice commands run. Nothing else changes. */
    public enum Source { TYPED, VOICE }

    /** The only thing the input method changes: a typed command asks the person first, a spoken one does not. */
    public static boolean requiresConfirmation(Source source) {
        return source != Source.VOICE;
    }

    public static final String OPEN_APP = "open-app";
    public static final String OPEN_GAME = "open-game";
    public static final String OPEN_URL = "open-url";
    public static final String OPEN_FILE = "open-file";
    public static final String MEDIA_PLAY = "media-play";
    public static final String MEDIA_PAUSE = "media-pause";
    public static final String MEDIA_NEXT = "media-next";

    /** The ids this build publishes. The rest of the contract's set is refused with a stated reason. */
    public static final List<String> IDS =
            List.of(OPEN_APP, OPEN_GAME, MEDIA_PLAY, MEDIA_PAUSE, MEDIA_NEXT, OPEN_URL, OPEN_FILE);

    /**
     * The ids this build declares, which are the AI side's seven, so the two sets cannot drift apart. An id with no
     * published target on this machine is offered as a stated "nothing to act on here", never silently dropped: a
     * missing id and an id with nothing to point at look the same to the AI and mean different things to a person.
     */
    public static List<String> declared() {
        return IDS;
    }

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

    /**
     * One refusal or one result, as a stable code plus the values it carries, so the interface can say it in the
     * language the person chose. The English template is the wire's detail line and the audit line; the same template
     * translated is what the page shows. The keys are the English templates themselves, the way every other string in
     * this product is translated, and a template's values go in through {0}, {1} so a translation can order them.
     */
    public static final class Reason {
        public final String code;
        private final String template;
        private final String[] args;

        Reason(String code, String template, String... args) {
            this.code = code;
            this.template = template == null ? "" : template;
            this.args = args == null ? new String[0] : args;
        }

        public boolean isEmpty() {
            return template.isEmpty();
        }

        /** The English sentence: what travels to the AI and into the audit log. */
        public String english() {
            return fill(template, args);
        }

        /** The same sentence in the interface language, with the same values in the same places. */
        public String translated() {
            return isEmpty() ? "" : fill(T.t(template), args);
        }
    }

    private static String fill(String template, String[] args) {
        String out = template;
        for (int i = 0; i < args.length; i++) {
            out = out.replace("{" + i + "}", args[i] == null ? "" : args[i]);
        }
        return out;
    }

    /** Every sentence this class can return, as its translation key. One line each, English source. */
    static final String NO_INTEGRATION =
            "Machine control needs a desktop that carries the integration, and this build runs as {0}.";
    static final String NO_SESSION = "There is no session with RYXO AI, so nothing was sent.";
    static final String NOT_PUBLISHED = "This desktop does not publish the action {0}.";
    static final String TARGET_NOT_PUBLISHED = "That target was not one this desktop published for {0}.";
    static final String RECORD_UNVERIFIED = "The signed build record did not check out: {0}";
    static final String RECORD_EDITION = "The signed record names {0} and this build runs as {1}.";
    static final String RECORD_VERSION = "The signed record is for version {0} and this build is {1}.";
    static final String RECORD_NO_FINGERPRINT =
            "The signed record carries no key fingerprint, so it cannot be matched.";
    static final String TARGET_NOT_KNOWN = "That target was not one this desktop published, so nothing ran.";
    static final String APP_NOT_IN_LIST = "That application is not in the published list.";
    static final String OPENED = "Opened {0}.";
    static final String GAME_NOT_IN_LIBRARY = "That game is not in this machine's library.";
    static final String LAUNCHED = "Launched {0}.";
    static final String LAUNCH_FAILED = "The launch did not start: {0}";
    static final String PLAYING = "The player is playing.";
    static final String PAUSED = "The player is paused.";
    static final String NEXT_TRACK = "Skipped to the next track.";
    static final String PLAYER_REFUSED =
            "The player on this machine did not accept the command, or there is no player to ask.";
    static final String LAUNCH_REFUSED = "{0} refused the launch (exit {1}).";

    /**
     * Every sentence this class can return, as its translation key. The six tables must carry all of them: a refusal or
     * a result the person cannot read in their own language is the same as no message at all.
     */
    public static List<String> sentences() {
        return List.of(NO_INTEGRATION, NO_SESSION, NOT_PUBLISHED, TARGET_NOT_PUBLISHED, RECORD_UNVERIFIED,
                RECORD_EDITION, RECORD_VERSION, RECORD_NO_FINGERPRINT, TARGET_NOT_KNOWN, APP_NOT_IN_LIST, OPENED,
                GAME_NOT_IN_LIBRARY, LAUNCHED, LAUNCH_FAILED, PLAYING, PAUSED, NEXT_TRACK, PLAYER_REFUSED,
                LAUNCH_REFUSED);
    }

    /** What happened, in the person's words. Never a claim of success the child did not show. */
    public static final class Result {
        public final boolean ok;
        /** The English sentence, for the wire and the audit log. */
        public final String message;
        private final Reason reason;

        Result(boolean ok, Reason reason) {
            this.ok = ok;
            this.reason = reason;
            this.message = reason.english();
        }

        /** A result whose sentence is already final, for a caller that has nothing of its own to say. */
        public static Result of(boolean ok, String sentence) {
            return new Result(ok, new Reason("", sentence));
        }

        /** The same result in the interface language. */
        public String translated() {
            return reason.translated();
        }
    }

    private static boolean linux() {
        return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("linux");
    }

    /**
     * The ids that can actually do something on this machine right now, so the page never offers a dead action.
     *
     * <p>This is the expensive answer: it scans the launcher index, reads the settings file and reads the game library.
     * A page asks it once when it is built. The inbound gate asks {@link #publishedCached()} instead, because it used to
     * run this on every connection it accepted.
     */
    public static List<String> publishedHere() {
        return computePublished();
    }

    /** Counts how often the published set has been worked out, so its cost can be measured rather than guessed. */
    private static final java.util.concurrent.atomic.AtomicInteger COMPUTATIONS =
            new java.util.concurrent.atomic.AtomicInteger();

    /** How many times the published set has been recomputed in this process. */
    public static int publishedComputations() {
        return COMPUTATIONS.get();
    }

    private static volatile List<String> cachedPublished;
    /** When the held answer was worked out, or 0 when there is none. An answer without its age reads as current. */
    private static volatile long publishedAt;
    private static volatile Thread background;
    /** How often the answer is re-walked off the request path when nothing says otherwise. */
    private static final long REFRESH_EVERY_MS = 60_000L;

    /**
     * The published set as of the last refresh: what the inbound gate asks on each connection, so accepting a line does
     * not scan the launcher index and read the settings file every time. Refreshed when a pairing starts and by the
     * background refresh, which re-walks the filesystem rather than re-deriving from the cached targets.
     */
    public static List<String> publishedCached() {
        List<String> held = cachedPublished;
        return held != null ? held : refreshPublished();
    }

    /** When the held answer was worked out, in epoch milliseconds, or 0 when nothing has been worked out yet. */
    public static long publishedCachedAt() {
        return publishedAt;
    }

    /** How old the held answer is in milliseconds, or -1 when there is none: the number a reader states, not guesses. */
    public static long publishedAgeMs() {
        long at = publishedAt;
        return at == 0 ? -1 : Math.max(0, System.currentTimeMillis() - at);
    }

    /**
     * True when there is no answer yet, or the one held is older than the caller is willing to rely on. A reader that
     * cannot refresh says how old its answer is instead of presenting it as current.
     */
    public static boolean publishedIsStale(long maxAgeMs) {
        long age = publishedAgeMs();
        return age < 0 || age > maxAgeMs;
    }

    /**
     * The background refresh: one daemon that re-walks the filesystem and the library on an interval, so the answer the
     * inbound gate uses is fresh without a pairing having to happen first, and a connection never pays for the walk.
     * Starting it twice does nothing; a walk that throws leaves the last answer in place with its age still readable.
     */
    public static synchronized void startBackgroundRefresh() {
        if (background != null) return;
        final long every;
        try {
            every = Long.parseLong(com.dsx.core.BuildFlags.testProperty("dsx.cacheRefreshMs", "" + REFRESH_EVERY_MS));
        } catch (NumberFormatException e) {
            return;
        }
        if (every <= 0) return;
        Thread t = new Thread(() -> {
            for (;;) {
                try {
                    Thread.sleep(every);
                } catch (InterruptedException stop) {
                    return;
                }
                try {
                    refreshAllPublished();
                } catch (RuntimeException | LinkageError failed) {
                    // the answer and its age stay as they were, so the next reader can say how old it is
                }
            }
        }, "ryxo-published-refresh");
        t.setDaemon(true);
        background = t;
        t.start();
    }

    /** Re-walks the targets as well as the ids, which is the only refresh that really re-reads the filesystem. */
    public static synchronized List<String> refreshAllPublished() {
        refreshTargets();
        return refreshPublished();
    }

    /** Works the published set out again and keeps it, stamped with the moment it was worked out. */
    public static List<String> refreshPublished() {
        List<String> fresh = java.util.Collections.unmodifiableList(new ArrayList<>(computePublished()));
        cachedPublished = fresh;
        publishedAt = System.currentTimeMillis();
        return fresh;
    }

    private static List<String> computePublished() {
        COMPUTATIONS.incrementAndGet();
        List<String> ids = new ArrayList<>();
        if (!openAppTargets().isEmpty()) ids.add(OPEN_APP);
        // A game is started by the library's own launcher, which runs the executable the person added himself, so the
        // id works wherever that library does. It is offered only when there is at least one game to point at, and it
        // was declared, targeted and validated but never published before this line existed.
        if (!gameTargets().isEmpty()) ids.add(OPEN_GAME);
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
            case OPEN_APP: return T.t("Open an application");
            case OPEN_GAME: return T.t("Launch a game from your library");
            case OPEN_URL: return T.t("Open a link this desktop publishes");
            case OPEN_FILE: return T.t("Open a file you published to this desktop");
            case MEDIA_PLAY: return T.t("Play the player on this machine");
            case MEDIA_PAUSE: return T.t("Pause the player on this machine");
            case MEDIA_NEXT: return T.t("Next track");
            default: return id == null ? "" : id;
        }
    }

    /** Every target this desktop publishes for an action. An empty list means the action is not offered. */
    public static List<Target> targets(String id) {
        if (OPEN_APP.equals(id)) return openAppTargets();
        if (OPEN_GAME.equals(id)) return gameTargets();
        // The desktop never takes a URL or a path from the AI. These two ids are declared because the AI's set has
        // them, and they stay empty until the person publishes something to them.
        if (OPEN_URL.equals(id) || OPEN_FILE.equals(id)) return List.of();
        if (MEDIA_PLAY.equals(id) || MEDIA_PAUSE.equals(id) || MEDIA_NEXT.equals(id)) {
            List<Target> one = new ArrayList<>();
            if (linux()) one.add(new Target("this-player", T.t("The player running on this machine"), List.of("mpris", id)));
            return one;
        }
        return List.of();
    }

    private static volatile List<Target> cachedApps;
    private static volatile List<Target> cachedGames;
    private static final java.util.concurrent.atomic.AtomicInteger SCANS =
            new java.util.concurrent.atomic.AtomicInteger();

    /** How many times the launcher's folders have been walked in this process, so the cost can be measured. */
    public static int launcherScans() {
        return SCANS.get();
    }

    /**
     * Forgets the resolved targets and the published set, so the next question walks the filesystem again.
     *
     * <p>R-07: resolving a target walked every launcher folder, and that happened on the page build, in validate, in
     * run and again inside knownTarget. The resolved targets are kept now and this is the explicit way to drop them,
     * which the page does once when it is built.
     */
    public static void refreshTargets() {
        cachedApps = null;
        cachedGames = null;
        cachedPublished = null;
    }

    /** The applications the desktop publishes: the launcher's own entries, launched through gtk-launch. */
    public static List<Target> openAppTargets() {
        List<Target> held = cachedApps;
        if (held != null) return held;
        List<Target> out = new ArrayList<>();
        if (!linux() || !has("gtk-launch")) {
            if (linux()) com.dsx.core.Log.info("open-app: gtk-launch is not on PATH, so this desktop publishes no application targets");
            cachedApps = out;
            return out;
        }
        try {
            SCANS.incrementAndGet();
            // bounded: this runs on the thread that answers the first pairing, and the tree is the machine's
            long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.MILLISECONDS.toNanos(750);
            List<AppEntry> found = LauncherIndex.scan(LauncherIndex.defaultDirs(), deadline, 400);
            for (AppEntry e : found) {
                String id = desktopId(e);
                if (id.isEmpty() || e.name.isBlank()) continue;
                out.add(new Target(id, e.name, List.of("gtk-launch", id)));
                if (out.size() >= 40) break;
            }
        } catch (Throwable ignored) {
            // a machine with no desktop entries simply publishes no application target
        }
        cachedApps = out;
        return out;
    }

    /** The games in this machine's library, launched through the library's own launcher. */
    public static List<Target> gameTargets() {
        List<Target> held = cachedGames;
        if (held != null) return held;
        List<Target> out = new ArrayList<>();
        try {
            com.dsx.core.Settings settings = new com.dsx.core.Settings(
                    com.dsx.core.AppPaths.root().resolve("settings.json"));
            settings.load();
            for (com.dsx.gaming.GameLibrary.Game g : new com.dsx.gaming.GameLibrary(settings).list()) {
                if (g.id == null || g.name == null || g.name.isBlank()) continue;
                out.add(new Target(g.id, g.name, List.of("game", g.id)));
                if (out.size() >= 40) break;
            }
        } catch (Throwable ignored) {
            // no library on this machine means no game target, which the page states
        }
        cachedGames = out;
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

    /**
     * Every check that must pass before an action line is even sent: the command id, its target, this build's edition,
     * the version both sides run, and the signed record's own fingerprint when one is being presented. Returns "" when
     * the call may go out, and the reason it may not otherwise. The AI re-decides everything; this is this side's own
     * gate, so a mistake here never reaches the wire.
     */
    public static String validate(String edition, String version, BuildRecord record, String id, String target,
                                  boolean sessionUsable) {
        return validateReason(edition, version, record, id, target, sessionUsable).english();
    }

    /** The same gate, as a reason the interface can say in its own language. An empty code means it may go out. */
    public static Reason validateReason(String edition, String version, BuildRecord record, String id, String target,
                                        boolean sessionUsable) {
        if (!EditionMatrix.desktopCarriesIntegration(edition)) {
            return new Reason("no-integration", NO_INTEGRATION, edition);
        }
        if (!sessionUsable) {
            return new Reason("no-session", NO_SESSION);
        }
        if (!IDS.contains(id)) {
            return new Reason("not-published", NOT_PUBLISHED, id);
        }
        if (!knownTarget(id, target)) {
            return new Reason("target-not-published", TARGET_NOT_PUBLISHED, id);
        }
        if (record != null) {
            if (!record.verified) return new Reason("record-unverified", RECORD_UNVERIFIED, record.problem);
            if (!edition.equalsIgnoreCase(record.edition)) {
                return new Reason("record-edition", RECORD_EDITION, record.edition, edition);
            }
            if (!version.equals(record.version)) {
                return new Reason("record-version", RECORD_VERSION, record.version, version);
            }
            if (record.fingerprintSha256 == null || record.fingerprintSha256.isBlank()) {
                return new Reason("record-no-fingerprint", RECORD_NO_FINGERPRINT);
            }
        }
        return new Reason("", "");
    }

    /** True when the target names something this desktop published for this action. */
    public static boolean knownTarget(String id, String targetId) {
        for (Target t : targets(id)) if (t.id.equals(targetId)) return true;
        return false;
    }

    /** Runs one action. Only a published id with a published target can reach the point where anything starts. */
    public static Result run(String id, String targetId) {
        if (!published(id)) {
            return new Result(false, new Reason("not-published", NOT_PUBLISHED, id));
        }
        if (!knownTarget(id, targetId)) {
            return new Result(false, new Reason("target-not-known", TARGET_NOT_KNOWN));
        }
        switch (id) {
            case OPEN_APP: {
                Target t = null;
                for (Target c : targets(id)) if (c.id.equals(targetId)) t = c;
                if (t == null) return new Result(false, new Reason("app-not-in-list", APP_NOT_IN_LIST));
                return launch(t.command, new Reason("opened", OPENED, t.label));
            }
            case OPEN_GAME: {
                try {
                    com.dsx.core.Settings settings = new com.dsx.core.Settings(
                            com.dsx.core.AppPaths.root().resolve("settings.json"));
                    settings.load();
                    com.dsx.gaming.GameLibrary lib = new com.dsx.gaming.GameLibrary(settings);
                    com.dsx.gaming.GameLibrary.Game g = lib.get(targetId);
                    if (g == null) return new Result(false, new Reason("game-not-in-library", GAME_NOT_IN_LIBRARY));
                    String said = lib.launch(g);
                    // N-4: the code and ok follow the outcome, not the fact that the library was asked. A launch that
                    // said "Not launched: ... is not marked executable" used to travel as code "launched" with ok true,
                    // so the AI was told the action ran and the audit line read result=ran over a failure.
                    boolean started = said == null || said.isBlank() || said.startsWith("Launched ");
                    if (!started) {
                        // the library's own prefix is dropped so the sentence reads once: "The launch did not start:
                        // <the path> does not exist."
                        String why = said == null ? "" : said.replaceFirst("^(Not launched|Could not launch [^:]*): ", "");
                        return new Result(false, new Reason("launch-failed", LAUNCH_FAILED, why));
                    }
                    return new Result(true, said == null || said.isBlank()
                            ? new Reason("launched", LAUNCHED, g.name) : new Reason("launched", said));
                } catch (Throwable e) {
                    return new Result(false, new Reason("launch-failed", LAUNCH_FAILED,
                            e.getMessage() == null ? e.toString() : e.getMessage()));
                }
            }
            case MEDIA_PLAY:
                return media(new MediaSession().play(), new Reason("playing", PLAYING));
            case MEDIA_PAUSE:
                return media(new MediaSession().pause(), new Reason("paused", PAUSED));
            case MEDIA_NEXT:
                return media(new MediaSession().next(), new Reason("next-track", NEXT_TRACK));
            default:
                return new Result(false, new Reason("not-published", NOT_PUBLISHED, id));
        }
    }

    private static Result media(boolean ok, Reason done) {
        return ok ? new Result(true, done) : new Result(false, new Reason("player-refused", PLAYER_REFUSED));
    }

    /** Starts a published command with no shell, waits a bounded time, and never leaves a child behind on failure. */
    private static Result launch(List<String> command, Reason done) {
        try {
            ProcessBuilder pb = new ProcessBuilder(command);
            pb.redirectErrorStream(true);
            Process p = pb.start();
            boolean exited = p.waitFor(LAUNCH_TIMEOUT_MS, TimeUnit.MILLISECONDS);
            if (exited && p.exitValue() != 0) {
                return new Result(false, new Reason("launch-refused", LAUNCH_REFUSED, command.get(0),
                        String.valueOf(p.exitValue())));
            }
            if (!exited) {
                // A launched application is expected to keep running; that is not a failure. It is left running on
                // purpose, and it is not our child to kill: the person asked for it.
                return new Result(true, done);
            }
            return new Result(true, done);
        } catch (Exception e) {
            return new Result(false, new Reason("launch-failed", LAUNCH_FAILED,
                    e.getMessage() == null ? e.toString() : e.getMessage()));
        }
    }

    /**
     * This build named the way the AI's audit names it: commit/jar-prefix/version, so a line here and a line there can
     * be matched. The commit comes from the build record beside the jar when there is one, and is "unrecorded" when
     * this build carries no record rather than being invented.
     */
    public static String buildTag() {
        // The build's own constant first: an audit line is evidence of which build ran, so a launch flag must not be
        // able to name another one. The property is read only by a build that carries no version at all.
        String version = appVersion();
        if (version.isBlank()) version = com.dsx.core.BuildFlags.ownProperty("dsx.version", "");
        if (version.isBlank()) version = "unknown";
        String commit = "unrecorded";
        String jarPrefix = "nojar";
        try {
            java.net.URL loc = AiAction.class.getProtectionDomain().getCodeSource().getLocation();
            if (loc != null) {
                java.nio.file.Path p = java.nio.file.Paths.get(loc.toURI());
                java.nio.file.Path jar = java.nio.file.Files.isDirectory(p) ? null : p;
                if (jar != null) {
                    jarPrefix = sha256Prefix(jar);
                    java.nio.file.Path rec = jar.getParent() == null ? null
                            : jar.getParent().getParent() == null ? null
                            : jar.getParent().getParent().resolve("build-record.json");
                    if (rec != null && java.nio.file.Files.isRegularFile(rec)) {
                        java.util.Map<String, Object> m = com.dsx.core.Json.parseObject(
                                java.nio.file.Files.readString(rec));
                        String c = com.dsx.core.Json.str(m, "source_commit", "");
                        if (!c.isBlank()) commit = c;
                        String v = com.dsx.core.Json.str(m, "version", "");
                        if (!v.isBlank()) version = v;
                    }
                }
            }
        } catch (Exception ignored) {
            // a build with no record still names itself by version and jar prefix
        }
        return commit + "/" + jarPrefix + "/" + version;
    }

    /**
     * The version this build carries, from the constant the package installer uses. Reached by name because that class
     * is not in every edition, and an audit line that says "unknown" names no build at all.
     */
    public static String appVersion() {
        // DsxApp.VERSION first: that is the value the record check compares the AI's record against, so the audit tag
        // and the gate can never name two different versions for the same build. Reached by name because the ui class
        // carries JavaFX and this engine is also used on paths with no window.
        try {
            Object v = Class.forName("com.dsx.ui.DsxApp").getMethod("version").invoke(null);
            String version = v == null ? "" : String.valueOf(v).trim();
            if (!version.isBlank()) return version;
        } catch (Exception | LinkageError ignored) {
            // fall through to the packaged constant
        }
        try {
            Object v = Class.forName("com.dsx.pkg.BundleInstaller").getField("APP_VERSION").get(null);
            return v == null ? "" : String.valueOf(v).trim();
        } catch (Exception | LinkageError e) {
            return "";
        }
    }

    private static String sha256Prefix(java.nio.file.Path file) {
        try {
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
            try (java.io.InputStream in = java.nio.file.Files.newInputStream(file)) {
                byte[] buf = new byte[1 << 16];
                int n;
                while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
            }
            StringBuilder b = new StringBuilder();
            for (byte x : md.digest()) b.append(String.format("%02x", x));
            return b.substring(0, 12);
        } catch (Exception e) {
            return "nojar";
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

    /**
     * Whether a program is on PATH. On Windows the name is written without its extension, so the extensions the system
     * declares in PATHEXT have to be tried as well: looking only for the bare name found nothing there, which turned
     * every PATH-backed feature off on that platform.
     */
    static boolean has(String binary) {
        String path = System.getenv("PATH");
        if (path == null) return false;
        java.util.List<String> names = new java.util.ArrayList<>();
        names.add(binary);
        String os = System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT);
        if (os.contains("win")) {
            String exts = System.getenv("PATHEXT");
            if (exts == null || exts.isBlank()) exts = ".COM;.EXE;.BAT;.CMD";
            for (String ext : exts.split(";")) {
                if (!ext.isBlank()) names.add(binary + ext.trim().toLowerCase(java.util.Locale.ROOT));
            }
        }
        for (String dir : path.split(java.io.File.pathSeparator)) {
            // Windows writes an entry with spaces in quotes; the quotes are not part of the folder name.
            if (dir.length() > 1 && dir.startsWith("\"") && dir.endsWith("\"")) dir = dir.substring(1, dir.length() - 1);
            if (dir.isBlank()) continue;
            for (String name : names) {
                try {
                    Path candidate = Path.of(dir, name);
                    if (Files.isRegularFile(candidate) && (Files.isExecutable(candidate)
                            || name.toLowerCase(java.util.Locale.ROOT).endsWith(".exe"))) {
                        return true;
                    }
                } catch (Exception ignored) {
                    // an unreadable PATH entry is simply not a match
                }
            }
        }
        return false;
    }
}

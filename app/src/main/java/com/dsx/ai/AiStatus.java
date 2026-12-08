package com.dsx.ai;

import com.dsx.ai.llm.EngineManifest;
import com.dsx.core.AppPaths;
import com.dsx.core.PlatformInfo;
import com.dsx.core.Settings;
import com.dsx.net.Net;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * What the AI can do on this machine right now, and why not when it cannot.
 *
 * <p>The point of this class is that no page has to say "coming soon" or stay silent: every state it can be in
 * has a sentence attached to it, and the sentence is the reason, not a restatement of the state.
 */
public final class AiStatus {

    public enum State { READY, NOT_INSTALLED, INCOMPLETE, RUNTIME_MISSING, WORKING, FAILED }

    public static final class Status {
        public final State state;
        public final String reason;
        public final EngineManifest.Engine engine;
        public Status(State state, String reason, EngineManifest.Engine engine) {
            this.state = state; this.reason = reason; this.engine = engine;
        }
        public boolean ready() { return state == State.READY; }
        public String sentence() { return reason; }
    }

    private AiStatus() { }

    /** The engine this install is set to use: the one the settings name, or the small one. */
    public static EngineManifest.Engine selected(Settings s) {
        String id = s.getString("ai.engine", EngineManifest.SMALL.id);
        EngineManifest.Engine e = EngineManifest.byId(id);
        return e == null ? EngineManifest.SMALL : e;
    }

    public static Path dir() {
        return AppPaths.root().resolve("llm");
    }

    /** The runtime the engine runs on, beside the app unless the settings point elsewhere. */
    public static Path runtime() {
        return AppPaths.root().resolve("llm").resolve(PlatformInfo.WINDOWS ? "llama-cli.exe" : "llama-cli");
    }

    /** Reads the disk and answers, in a sentence a person can act on. */
    public static Status check(Settings s) {
        EngineManifest.Engine e = selected(s);
        Path d = dir();
        int missing = 0;
        for (EngineManifest.Part p : e.parts) {
            Path f = d.resolve(p.name);
            if (!Files.isRegularFile(f)) { missing++; continue; }
            try {
                if (Files.size(f) != p.bytes) missing++;
            } catch (Exception io) {
                missing++;
            }
        }
        if (missing == e.parts.size()) {
            return new Status(State.NOT_INSTALLED,
                    "The AI engine (" + e.label + ") is not installed. It is " + mb(e.bytes())
                            + " to download, and once it is here the assistant answers with no key and no network.",
                    e);
        }
        if (missing > 0) {
            return new Status(State.INCOMPLETE,
                    missing + " of " + e.parts.size() + " files of the AI engine (" + e.label
                            + ") are missing or the wrong size. Installing it again replaces them.", e);
        }
        if (!Files.isRegularFile(runtime())) {
            return new Status(State.RUNTIME_MISSING,
                    "The engine files are here, but the program that runs them is not: " + runtime()
                            + ". The assistant cannot answer until it is in place.", e);
        }
        return new Status(State.READY, "The AI engine (" + e.label + ") is installed and ready.", e);
    }

    /** Downloads and verifies the selected engine. Returns "" on success, otherwise the reason it failed. */
    public static String install(Settings s, Net.Progress progress) {
        EngineManifest.Engine e = selected(s);
        String err = Net.downloadSet(e.parts, dir(), progress);
        if (!err.isEmpty()) return err;
        return "";
    }

    /** Chooses an engine, and says whether its files are already here. */
    public static Status choose(Settings s, String engineId) {
        EngineManifest.Engine e = EngineManifest.byId(engineId);
        if (e == null) return check(s);
        s.set("ai.engine", e.id);
        s.save();
        return check(s);
    }

    private static String mb(long bytes) {
        long mb = Math.round(bytes / 1048576.0);
        return mb >= 1024 ? (Math.round(mb / 102.4) / 10.0) + " GB" : mb + " MB";
    }
}

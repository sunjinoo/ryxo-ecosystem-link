package com.dsx.theme;

import com.dsx.core.BundleAssets;
import com.dsx.core.Log;
import javafx.scene.media.AudioClip;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

/**
 * Sound packs: short original audio synthesised by this project, played by the application for its own events.
 *
 * <p>Nothing here touches the Windows sound scheme. A pack is a folder of WAVs plus a manifest, the running theme names
 * the pack, and sound is off unless the user turns it on, because an interface that starts making noise on its own is
 * not a gift.
 */
public final class SoundPacks {

    /** The events a pack carries, in the order the Studio lists them. */
    public static final String[] EVENTS = {"open", "close", "minimise", "error", "notification"};

    private static final Map<String, AudioClip> CACHE = new ConcurrentHashMap<>();
    private static volatile String activePack = "";
    private static volatile boolean enabled = false;

    private SoundPacks() {
    }

    /** Turns playback on or off. Off is the default, and the setting that carries it is ui.sounds. */
    public static void setEnabled(boolean on) {
        enabled = on;
    }

    public static boolean enabled() {
        return enabled;
    }

    /** The pack the running theme asks for. Empty means silence even when sound is enabled. */
    public static void setPack(String pack) {
        activePack = pack == null ? "" : pack;
    }

    public static String activePack() {
        return activePack;
    }

    private static Path root() {
        Path assets = BundleAssets.root();
        return assets == null ? null : assets.resolve("sounds");
    }

    public static List<String> packs() {
        List<String> out = new ArrayList<>();
        Path root = root();
        if (root == null || !Files.isDirectory(root)) return out;
        try (Stream<Path> s = Files.list(root)) {
            s.filter(Files::isDirectory)
                    .filter(p -> Files.exists(p.resolve("manifest.json")))
                    .map(p -> p.getFileName().toString())
                    .sorted()
                    .forEach(out::add);
        } catch (Exception e) {
            Log.warn("sound packs: could not list the packs: " + Log.describe(e));
        }
        return out;
    }

    public static boolean exists(String pack) {
        return pack != null && !pack.isBlank() && packs().contains(pack);
    }

    /** True when a pack carries every event this build knows. */
    public static boolean complete(String pack) {
        if (!exists(pack)) return false;
        for (String event : EVENTS) {
            if (!Files.isRegularFile(root().resolve(pack).resolve(event + ".wav"))) return false;
        }
        return true;
    }

    private static AudioClip clip(String pack, String event) {
        String key = pack + "/" + event;
        AudioClip cached = CACHE.get(key);
        if (cached != null) return cached;
        Path file = root().resolve(pack).resolve(event + ".wav");
        if (!Files.isRegularFile(file)) return null;
        try {
            AudioClip made = new AudioClip(file.toUri().toString());
            CACHE.put(key, made);
            return made;
        } catch (Throwable t) {
            Log.warn("sound pack " + pack + " " + event + " did not load: " + Log.describe(t));
            return null;
        }
    }

    /** Plays one event from the active pack. Silent unless the user turned sound on and the theme names a pack. */
    public static void play(String event) {
        if (!enabled || activePack.isBlank() || event == null) return;
        try {
            AudioClip c = clip(activePack, event);
            if (c != null) c.play();
        } catch (Throwable t) {
            Log.warn("sound " + event + " could not play: " + Log.describe(t));
        }
    }
}

package com.dsx.tools;

import com.dsx.core.BundleAssets;
import com.dsx.theme.SoundPacks;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Checks that the sound packs are real files a player can open: every pack carries every event, and each WAV has a RIFF
 * header and audio in it. Runs without a display, so it belongs in the plain gate.
 *
 * Run: java -Ddsx.bundleAssets=<repo>/assets -cp ... com.dsx.tools.SoundPackTest
 */
public final class SoundPackTest {

    private static final AtomicInteger FAILED = new AtomicInteger();

    private SoundPackTest() {
    }

    public static void main(String[] args) throws Exception {
        List<String> packs = SoundPacks.packs();
        check("sound packs are found", packs.size() >= 3, "found " + packs);
        Path root = BundleAssets.root() == null ? null : BundleAssets.root().resolve("sounds");
        for (String pack : packs) {
            check("pack " + pack + " carries every event", SoundPacks.complete(pack), "");
            if (root == null) continue;
            for (String event : SoundPacks.EVENTS) {
                Path wav = root.resolve(pack).resolve(event + ".wav");
                if (!Files.isRegularFile(wav)) {
                    fail(pack + "/" + event + " is missing");
                    continue;
                }
                byte[] head = new byte[44];
                int n;
                try (var in = Files.newInputStream(wav)) {
                    n = in.readNBytes(head, 0, 44);
                }
                String riff = n >= 12 ? new String(head, 0, 4) : "";
                String wave = n >= 12 ? new String(head, 8, 4) : "";
                long bytes = Files.size(wav);
                check(pack + "/" + event + " is a WAV with audio in it",
                        riff.equals("RIFF") && wave.equals("WAVE") && bytes > 2000,
                        "header " + riff + "/" + wave + " bytes " + bytes);
            }
        }
        System.out.println(FAILED.get() == 0 ? "sound-pack-check: 0 failed" : "sound-pack-check: " + FAILED.get() + " failed");
        System.exit(FAILED.get() == 0 ? 0 : 1);
    }

    private static void check(String what, boolean ok, String detail) {
        if (ok) System.out.println("PASS  " + what);
        else fail(what + (detail.isBlank() ? "" : " (" + detail + ")"));
    }

    private static void fail(String what) {
        FAILED.incrementAndGet();
        System.out.println("FAIL  " + what);
    }
}

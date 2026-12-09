package com.ryxo.ai.bridge;

import com.ryxo.ai.core.AppPaths;

import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Runs the desktop bridge on its own, with no window, for a pairing test against a real RYXO Desktop.
 *
 * <p>This is not how a person starts RYXO AI: the product starts the bridge from its own window, behind the switch in
 * Settings. This entry exists so the other side of the pair can be exercised against the real code on a machine with
 * no display, and it starts with the pins the build carries, so a shipped Desktop record can reach Full.
 *
 * <p>Usage: {@code BridgeMain [--data DIR] [--edition infinity|max|lite] [--seconds N]}
 */
public final class BridgeMain {

    private BridgeMain() { }

    /** The pins the jar itself carries, so a run from any folder is pinned without an install layout. */
    private static java.util.List<String> packagedPins() {
        java.util.List<String> out = new java.util.ArrayList<>();
        try (java.io.InputStream in = BridgeMain.class.getResourceAsStream("/integration-pins.txt")) {
            if (in == null) return out;
            for (String line : new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).split("\n")) {
                String t = line.trim();
                if (t.length() == 64 && t.matches("[0-9a-fA-F]{64}")) out.add(t.toLowerCase(java.util.Locale.ROOT));
            }
        } catch (java.io.IOException e) {
            System.err.println("could not read the pins in the jar: " + e.getMessage());
        }
        return out;
    }

    public static void main(String[] args) throws Exception {
        Path data = Paths.get(System.getProperty("user.home"), ".local", "share", "ryxo-ai");
        String edition = "infinity";
        int seconds = 0;
        for (int i = 0; i < args.length; i++) {
            if ("--data".equals(args[i]) && i + 1 < args.length) data = Paths.get(args[++i]);
            else if ("--edition".equals(args[i]) && i + 1 < args.length) edition = args[++i];
            else if ("--seconds".equals(args[i]) && i + 1 < args.length) seconds = Integer.parseInt(args[++i]);
        }
        AppPaths.init(data);
        java.nio.file.Files.createDirectories(data);
        // The pins this build carries, plus any in the data folder, so the run is pinned the same way the product is
        // and a test can add one without a rebuild.
        java.util.List<String> pins = new java.util.ArrayList<>(IntegrationRecord.pinnedKeys(
                com.ryxo.ai.core.PackagedEdition.installDir()));
        for (String k : IntegrationRecord.pinnedKeys(data)) if (!pins.contains(k)) pins.add(k);
        for (String k : packagedPins()) if (!pins.contains(k)) pins.add(k);
        Path audit = data.resolve("audit");
        java.nio.file.Files.createDirectories(audit);
        IntegrationBridge bridge = IntegrationBridge.start(audit, edition, true, true, true, pins);
        // No window here, so no chat service: a question answers with answer_error and its reason. The voice is asked
        // for by name, the way the window asks for it, so an edition without it still starts and says why.
        com.ryxo.ai.core.Speech speech = null;
        try {
            Object made = com.ryxo.ai.core.Ports.create("com.ryxo.ai.voice.VoiceService",
                    com.ryxo.ai.core.Settings.load(data.resolve("settings.json")),
                    data.resolve("runtimes"), data.resolve("models"));
            if (made instanceof com.ryxo.ai.core.Speech sp) speech = sp;
        } catch (Throwable noVoice) {
            System.out.println("voice: " + noVoice.getMessage());
        }
        bridge.setAssistant(new BridgeAssistant(null, speech));
        System.out.println("voice=" + (speech != null && speech.canSpeak() ? "ready"
                : speech == null ? "none" : "none (" + speech.speechReason() + ")"));
        System.out.println("bridge listening on 127.0.0.1:" + bridge.port());
        System.out.println("edition=" + edition + " pins=" + pins.size() + " audit=" + audit.resolve("integration.log"));
        if (seconds > 0) {
            Thread.sleep(seconds * 1000L);
        } else {
            Thread.currentThread().join();
        }
        bridge.close();
    }
}

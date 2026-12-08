package com.dsx.tools;

import com.dsx.sensors.MangoHudProvider;
import com.dsx.sensors.Reading;

import java.nio.charset.StandardCharsets;
import java.nio.file.attribute.FileTime;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Headless proof of the Linux frame counter: the MangoHud log reader, the 1% low arithmetic over real log rows, and
 * the absent path on a machine with no MangoHud. The game itself needs MangoHud installed and a running game, which
 * this machine does not have, so what is exercised here is the reading of a log in MangoHud's own format plus the
 * refusal to invent a figure when no log is being written.
 */
public final class MangoHudTest {

    private static int failures = 0;

    private static int check(String what, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        if (!ok) failures++;
        return ok ? 0 : 1;
    }

    public static void main(String[] args) throws Exception {
        Path dir = Files.createTempDirectory("ryxo-fps");
        System.setProperty("ryxo.fps.dir", dir.toString());

        MangoHudProvider empty = new MangoHudProvider();
        failures += check("with no log there is no frame rate", !empty.available());
        failures += check("the reason names the directory it looked in: " + empty.unavailableReason(),
                empty.unavailableReason().contains(dir.toString()));
        failures += check("an unavailable provider reports nothing at all", empty.read().isEmpty());

        // A log in MangoHud's own shape: 185 frames at 16.667 ms then the last 15 at 33.333 ms.
        StringBuilder sb = new StringBuilder("fps,frametime,cpu_load,gpu_load\n");
        for (int i = 0; i < 185; i++) sb.append("60.0,16.667,10,20\n");
        for (int i = 0; i < 15; i++) sb.append("30.0,33.333,10,20\n");
        Path log = dir.resolve("game-1.csv");
        Files.writeString(log, sb.toString(), StandardCharsets.UTF_8);

        MangoHudProvider live = new MangoHudProvider();
        failures += check("a log written just now counts as a game writing frames", live.available());
        Map<String, Reading> by = new HashMap<>();
        for (Reading r : live.read()) by.put(r.metric, r);
        failures += check("four frame readings come out of the log", by.size() == 4);

        Reading current = by.get("fps.current");
        failures += check("the current figure is the last frames, not the whole run: " + (current == null ? "none" : current.value),
                current != null && current.measured && Math.abs(current.value - 30.0) < 0.2);

        double meanMs = (185 * 16.667 + 15 * 33.333) / 200.0;
        Reading average = by.get("fps.average");
        failures += check("the average is over every frame in the window: " + (average == null ? "none" : average.value),
                average != null && average.measured && Math.abs(average.value - 1000.0 / meanMs) < 0.2);

        Reading frametime = by.get("frametime.average");
        failures += check("frame time is the same window in milliseconds: " + (frametime == null ? "none" : frametime.value),
                frametime != null && frametime.measured && Math.abs(frametime.value - meanMs) < 0.2);

        Reading low = by.get("fps.low1");
        failures += check("the 1% low is the slowest frames, not the average: " + (low == null ? "none" : low.value),
                low != null && low.measured && Math.abs(low.value - 30.0) < 0.5);

        failures += check("every reading names the log it came from: " + (current == null ? "" : current.source),
                current != null && current.source.contains("game-1.csv"));

        // A log that stopped a minute ago is a game that stopped: no live figure, and the reason says how old it is.
        Files.setLastModifiedTime(log, FileTime.fromMillis(System.currentTimeMillis() - 60_000L));
        MangoHudProvider stale = new MangoHudProvider();
        failures += check("a log that stopped a minute ago is not a live frame rate", !stale.available());
        failures += check("the reason gives the age of the newest log: " + stale.unavailableReason(),
                stale.unavailableReason().contains("seconds old"));

        System.out.println(failures == 0 ? "ALL PASS" : failures + " FAILED");
        System.exit(failures == 0 ? 0 : 1);
    }
}

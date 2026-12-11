package com.dsx.tools;

import com.dsx.hwmon.FrameCapture;

/**
 * Headless proof of the start path: a capture follows the program a game profile names, wherever that program was
 * started from, and it stops when that program goes.
 *
 * <p>What cannot be checked here is the launch itself: PresentMon, a running game and a Windows trace session are none
 * of them on this machine. The decision the tick makes, and the sentence the page prints, are what is checked.
 */
public final class FrameCaptureTest {

    private static int failures = 0;

    public static void main(String[] args) {
        // ---- start
        failures += check("a profiled program that is running starts a capture, whoever launched it",
                FrameCapture.decide("game.exe", false, "", false) == FrameCapture.Action.START);
        failures += check("a program named with its folder and case still matches the running one",
                FrameCapture.decide("C:\\Games\\GAME.EXE", false, "", false) == FrameCapture.Action.START);
        failures += check("nothing running starts nothing",
                FrameCapture.decide("", false, "", false) == FrameCapture.Action.NOTHING);

        // ---- leave it alone
        failures += check("the program already being captured is not started twice",
                FrameCapture.decide("game.exe", true, "game.exe", false) == FrameCapture.Action.NOTHING);
        failures += check("a capture Windows refused is not retried on its own",
                FrameCapture.decide("game.exe", false, "", true) == FrameCapture.Action.NOTHING);

        // ---- stop
        failures += check("the capture stops when the program exits",
                FrameCapture.decide("", true, "game.exe", false) == FrameCapture.Action.STOP);
        failures += check("a different game stops the capture so the next tick starts the new one",
                FrameCapture.decide("other.exe", true, "game.exe", false) == FrameCapture.Action.STOP);

        // ---- what the page says
        FrameCapture none = new FrameCapture(null, null);
        String said = none.describe();
        failures += check("a build with no frame source says so instead of showing nothing", said != null && !said.isBlank());
        failures += check("with no frame source there is no retry offered", !none.canRetryAsAdministrator());
        failures += check("a retry with no frame source answers with a sentence, not an empty string",
                !none.retryAsAdministrator().isEmpty());

        System.out.println(failures == 0 ? "ALL PASS" : failures + " FAILED");
        System.exit(failures == 0 ? 0 : 1);
    }

    private static int check(String what, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        return ok ? 0 : 1;
    }
}

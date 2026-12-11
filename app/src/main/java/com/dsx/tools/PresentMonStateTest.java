package com.dsx.tools;

import com.dsx.sensors.PresentMonProvider;
import com.dsx.sensors.PresentMonProvider.CaptureState;
import com.dsx.sensors.Reading;

import java.util.List;

/**
 * Headless proof that a frame capture that is not reading frames says which of the four things it is doing.
 *
 * <p>PresentMon itself cannot run on this machine, so the two things that can be wrong without it running are checked
 * here: the rule that decides the state from what the process is doing, and the sentence each state prints. What is not
 * covered here is named in the report: an actual refused trace session on Windows.
 */
public final class PresentMonStateTest {

    private static int failures = 0;

    public static void main(String[] args) {
        // ---- the state, from the facts that decide it
        failures += check("nothing started and nothing stopped is NOT STARTED",
                PresentMonProvider.decide(false, false, 0, CaptureState.NOT_STARTED) == CaptureState.NOT_STARTED);
        failures += check("a capture with frames is READING",
                PresentMonProvider.decide(true, true, 3, CaptureState.NOT_STARTED) == CaptureState.READING);
        failures += check("a live process with no frames is RUNNING WITH NO FRAMES",
                PresentMonProvider.decide(true, true, 0, CaptureState.NOT_STARTED) == CaptureState.RUNNING_NO_FRAMES);
        failures += check("a process that has gone with no frames is a REFUSAL, never a capture that is running",
                PresentMonProvider.decide(true, false, 0, CaptureState.NOT_STARTED) == CaptureState.REFUSED);
        failures += check("frames that arrived before the process went keep it READING",
                PresentMonProvider.decide(true, false, 5, CaptureState.NOT_STARTED) == CaptureState.READING);
        failures += check("a stopped capture keeps the reason it stopped instead of resetting to NOT STARTED",
                PresentMonProvider.decide(false, false, 0, CaptureState.REFUSED) == CaptureState.REFUSED);

        // ---- the four sentences
        PresentMonProvider p = new PresentMonProvider();
        String notStarted = p.sentenceFor(CaptureState.NOT_STARTED);
        String refused = p.sentenceFor(CaptureState.REFUSED);
        String noFrames = p.sentenceFor(CaptureState.RUNNING_NO_FRAMES);
        String reading = p.sentenceFor(CaptureState.READING);

        failures += check("READING has no sentence: the frame readings are the answer", reading.isEmpty());
        failures += check("NOT STARTED says a game profile is what a capture follows",
                notStarted.contains("game profile"));
        failures += check("REFUSED names the privilege it needs", refused.contains("administrator"));
        failures += check("REFUSED gives the second way out, the group that grants the session once",
                refused.contains("Performance Log Users"));
        failures += check("RUNNING WITH NO FRAMES names the APIs PresentMon cannot trace",
                noFrames.contains("Vulkan") && noFrames.contains("OpenGL") && noFrames.contains("Direct3D"));
        failures += check("the three sentences a person can see are three different sentences",
                !notStarted.equals(refused) && !refused.equals(noFrames) && !notStarted.equals(noFrames));
        failures += check("no state sentence is empty except READING",
                !notStarted.isBlank() && !refused.isBlank() && !noFrames.isBlank());

        // ---- an absent capture is never a zero
        List<Reading> absent = p.read();
        failures += check("all five frame metrics are reported when no capture is reading", absent.size() == 5);
        int zeros = 0, reasons = 0;
        for (Reading r : absent) {
            if (r.measured) zeros++;
            if (r.display() != null && r.display().equals(p.stateSentence()) && !p.stateSentence().isEmpty()) reasons++;
        }
        failures += check("not one frame metric is reported as measured with no capture running", zeros == 0);
        failures += check("every frame metric carries the state sentence as its reason", reasons == 5);
        failures += check("no frame metric draws a zero in place of its reason",
                absent.stream().noneMatch(r -> r.display() != null && r.display().trim().equals("0")));

        System.out.println(failures == 0 ? "ALL PASS" : failures + " FAILED");
        System.exit(failures == 0 ? 0 : 1);
    }

    private static int check(String what, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        return ok ? 0 : 1;
    }
}

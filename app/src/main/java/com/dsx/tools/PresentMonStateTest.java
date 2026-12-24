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
        // The refusal is a reason now, not an instruction: it says what Windows did. The instruction lives with the
        // retry control, because a reason that carries a task is what made this card eight lines tall on a shipped run.
        failures += check("REFUSED says what was refused, in one line",
                refused.contains("refused") && refused.length() < 70);
        failures += check("REFUSED carries no instruction of its own",
                !refused.contains("run RYXO") && !refused.contains("Performance Log Users"));
        // The sentence used to name a cause - Vulkan or OpenGL, or a program that had not presented - and on a machine
        // whose display cannot be tracked both were false while the program presented through DXGI. It now describes
        // the two attempts and claims no cause, so the check asserts the absence of a claim as well as the presence of
        // the facts.
        // Keyed to the rung: before the retry the sentence must not claim two attempts, and it must not promise the
        // second one will work. After the retry it reports both and their outcome.
        String beforeRetry = PresentMonProvider.noFramesSentence("game.exe", false);
        String afterRetry = PresentMonProvider.noFramesSentence("game.exe", true);
        failures += check("before the retry the sentence says a second attempt follows",
                beforeRetry.contains("A second attempt follows"));
        failures += check("before the retry the sentence does not claim two attempts",
                !beforeRetry.contains("Two capture attempts"));
        failures += check("before the retry the sentence does not promise the second will produce frames",
                !beforeRetry.toLowerCase().contains("will produce") && !beforeRetry.toLowerCase().contains("should produce"));
        failures += check("after the retry the sentence reports both attempts and their outcome",
                afterRetry.contains("Two capture attempts") && afterRetry.contains("neither produced a frame"));
        failures += check("neither sentence names a cause that was not observed",
                !beforeRetry.contains("Vulkan") && !afterRetry.contains("Vulkan")
                        && !beforeRetry.contains("OpenGL") && !afterRetry.contains("OpenGL")
                        && !afterRetry.contains("has not presented a frame since"));
        failures += check("the two rung sentences are different sentences", !beforeRetry.equals(afterRetry));
        failures += check("the three sentences a person can see are three different sentences",
                !notStarted.equals(refused) && !refused.equals(noFrames) && !notStarted.equals(noFrames));
        failures += check("no state sentence is empty except READING",
                !notStarted.isBlank() && !refused.isBlank() && !noFrames.isBlank());

        // ---- the handover between the rungs is not a refusal
        PresentMonProvider handover = new PresentMonProvider();
        failures += check("a provider that is not retrying reports its own state",
                !handover.retrying());

        // ---- the fallback ladder's two argument lists
        List<String> first = PresentMonProvider.captureArgs("game.exe", false);
        List<String> second = PresentMonProvider.captureArgs("game.exe", true);
        failures += check("the first attempt keeps display and GPU tracking",
                !first.contains("--no_track_display") && !first.contains("--no_track_gpu"));
        failures += check("the second attempt turns both trackers off",
                second.contains("--no_track_display") && second.contains("--no_track_gpu"));
        failures += check("both attempts name the process and stop an older session",
                first.contains("--process_name") && second.contains("--process_name")
                        && first.contains("--stop_existing_session") && second.contains("--stop_existing_session"));
        failures += check("the second attempt differs from the first only by the two trackers",
                second.size() == first.size() + 2 && second.containsAll(first));
        failures += check("a capture that reports nothing is retried after a delay, not immediately",
                PresentMonProvider.RELAX_AFTER_MS >= 3000);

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

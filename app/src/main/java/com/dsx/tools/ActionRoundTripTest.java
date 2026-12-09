package com.dsx.tools;

import com.dsx.integration.AiAction;
import com.dsx.integration.AiLink;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * One real command round trip over the real link: the desktop pairs, sends an action on the same session, the AI app
 * answers, and only then does the desktop run anything. Run against a live AI app (see tools/action-roundtrip.sh);
 * every check prints what it saw, so a failure says which half answered wrongly.
 *
 * Usage: ActionRoundTripTest [port] [edition]
 */
public final class ActionRoundTripTest {

    private static int failures = 0;

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        if (!ok) failures++;
    }

    public static void main(String[] args) throws Exception {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : AiLink.PORT;
        String edition = args.length > 1 ? args[1] : "infinity";
        System.out.println("port=" + port + " desktop=" + edition);

        String published = String.join(",", AiAction.publishedHere());
        System.out.println("published actions: " + published);
        check("the desktop publishes media-next", AiAction.published(AiAction.MEDIA_NEXT));
        check("an id outside the published set is refused before anything runs",
                !AiAction.run("open-file", "x").ok);

        try (AiLink.Session s = AiLink.Session.open(port, edition, null, "r0und7rip")) {
            System.out.println("pair: state=" + s.answer.state + " reason=" + s.answer.reason
                    + " ai=" + s.answer.edition + " control=" + s.answer.control);
            check("the AI answered the pair and granted a session", s.usable());

            AiLink.Answer unconfirmed = s.control(AiAction.MEDIA_NEXT, "this-player", false);
            System.out.println("action confirm=false -> ok=" + unconfirmed.ok + " result=" + unconfirmed.result);
            check("an action without the person's confirmation does not run",
                    !unconfirmed.ok && "needs-confirmation".equals(unconfirmed.result));

            AiLink.Answer confirmed = s.control(AiAction.MEDIA_NEXT, "this-player", true);
            System.out.println("action confirm=true  -> ok=" + confirmed.ok + " result=" + confirmed.result);
            check("the same action with the confirmation is allowed", confirmed.ok && "allowed".equals(confirmed.result));

            if (confirmed.ok) {
                String resolved = AiAction.resolved(AiAction.MEDIA_NEXT, "this-player");
                System.out.println("resolved command: " + resolved);
                Path log = Path.of(System.getenv().getOrDefault("FAKE_MPRIS_LOG", "/tmp/fake-mpris.log"));
                String before = Files.exists(log) ? Files.readString(log) : "";
                AiAction.Result r = AiAction.run(AiAction.MEDIA_NEXT, "this-player");
                Thread.sleep(1200);
                String after = Files.exists(log) ? Files.readString(log) : "";
                System.out.println("ran: ok=" + r.ok + " " + r.message);
                check("the action reached the real player", after.length() > before.length() && after.contains("Next"));
            }

            // The AI grants control as a session, not per action id, so it may answer "allowed" for anything. The gate
            // that matters is on this side: an id this desktop does not publish never reaches a program.
            AiLink.Answer unknown = s.control("open-file", "/etc/passwd", true);
            System.out.println("AI answered an unpublished id with: ok=" + unknown.ok + " result=" + unknown.result);
            check("the desktop refuses an action id it does not publish, whatever the AI answered",
                    !AiAction.run("open-file", "/etc/passwd").ok);
            check("the desktop refuses a target it did not publish for a published action",
                    !AiAction.run(AiAction.MEDIA_NEXT, "/bin/sh").ok);
        }

        System.out.println(failures == 0 ? "ACTION ROUND TRIP: all checks passed"
                : "ACTION ROUND TRIP: " + failures + " check(s) failed");
        if (failures > 0) System.exit(1);
    }
}

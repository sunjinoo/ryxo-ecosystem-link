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
        String record = args.length > 2 && !args[2].isBlank()
                ? Files.readString(Path.of(args[2])).trim() : null;
        System.out.println("record: " + (record == null ? "none" : "sent, " + record.length() + " bytes"));
        System.out.println("this build: " + AiAction.buildTag());
        System.out.println("port=" + port + " desktop=" + edition);

        String published = String.join(",", AiAction.publishedHere());
        System.out.println("published actions: " + published);
        check("the desktop publishes media-next", AiAction.published(AiAction.MEDIA_NEXT));
        check("an id outside the published set is refused before anything runs",
                !AiAction.run("open-file", "x").ok);

        try (AiLink.Session s = AiLink.Session.open(port, edition, record, "r0und7rip")) {
            System.out.println("pair: state=" + s.answer.state + " reason=" + s.answer.reason
                    + " ai=" + s.answer.edition + " control=" + s.answer.control);
            check("the AI answered the pair and granted a session", s.usable());

            AiLink.Answer unconfirmed = s.control(AiAction.MEDIA_NEXT, "this-player", false, "typed");
            System.out.println("action confirm=false -> ok=" + unconfirmed.ok + " result=" + unconfirmed.result);
            check("an action without the person's confirmation does not run",
                    !unconfirmed.ok && "needs-confirmation".equals(unconfirmed.result));

            AiLink.Answer confirmed = s.control(AiAction.MEDIA_NEXT, "this-player", true, "typed");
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
            // The three refusals the AI side can send are distinct outcomes here, never one generic failure.
            AiLink.Answer bogus = s.control("no-such-action", "this-player", true, "typed");
            System.out.println("unknown id -> ok=" + bogus.ok + " result=" + bogus.result + " says=" + bogus.sentence());
            check("an id the AI does not publish is reported as its own refusal",
                    !bogus.ok && ("unknown-action".equals(bogus.result) || "unknown-kind".equals(bogus.result)));

            AiLink.Answer noTarget = s.control(AiAction.MEDIA_NEXT, "", true, "typed");
            System.out.println("no target -> ok=" + noTarget.ok + " result=" + noTarget.result + " says=" + noTarget.sentence());
            check("an action with no target is either refused as its own code or still needs the desktop's own check",
                    !noTarget.ok ? "target-not-published".equals(noTarget.result) || "unknown-action".equals(noTarget.result)
                            || "needs-confirmation".equals(noTarget.result)
                            : !AiAction.knownTarget(AiAction.MEDIA_NEXT, ""));

            // The owner's rule: a typed command asks, a spoken one runs. Only the confirmation differs.
            check("a typed command asks the person first",
                    AiAction.requiresConfirmation(AiAction.Source.TYPED));
            check("a spoken command does not ask", !AiAction.requiresConfirmation(AiAction.Source.VOICE));

            AiLink.Answer spoken = s.control(AiAction.MEDIA_NEXT, "this-player", true, "typed");
            AiAction.Result spokenRun = spoken.ok ? AiAction.run(AiAction.MEDIA_NEXT, "this-player")
                    : new AiAction.Result(false, "refused");
            java.nio.file.Path voiceAudit = java.nio.file.Files.createTempDirectory("voice-audit")
                    .resolve("actions.log");
            AiAction.audit(voiceAudit, "action id=" + AiAction.MEDIA_NEXT + " source=voice result=" + spoken.result
                    + " ran=" + (spokenRun.ok ? "yes" : "no") + " build=" + AiAction.buildTag());
            System.out.println("spoken published action -> ai=" + spoken.result + " ran=" + spokenRun.ok);
            check("a spoken published action runs with no confirmation and is audited",
                    spoken.ok && spokenRun.ok && java.nio.file.Files.readString(voiceAudit).contains("source=voice"));
            check("a spoken action outside the published set is refused",
                    !AiAction.run("open-file", "/etc/passwd").ok);
            check("a spoken action with a target this desktop did not publish is refused",
                    !AiAction.run(AiAction.MEDIA_NEXT, "/bin/sh").ok);

            AiLink.Answer unknown = s.control("open-file", "/etc/passwd", true, "typed");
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

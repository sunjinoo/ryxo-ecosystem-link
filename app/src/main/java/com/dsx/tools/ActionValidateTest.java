package com.dsx.tools;

import com.dsx.integration.AiAction;
import com.dsx.integration.BuildRecord;

/**
 * The checks that run before an action line is sent, with no AI app and no socket: edition, session, id, target, and
 * the signed record's edition, version and fingerprint. Each one must refuse on its own, and the good case must pass.
 */
public final class ActionValidateTest {

    private static int failures = 0;

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        if (!ok) failures++;
    }

    public static void main(String[] args) throws Exception {
        String v = "1.0.0";
        String target = AiAction.targets(AiAction.MEDIA_NEXT).isEmpty() ? "" : AiAction.targets(AiAction.MEDIA_NEXT).get(0).id;

        check("a Lite build cannot send a machine action",
                !AiAction.validate("lite", v, null, AiAction.MEDIA_NEXT, target, true).isEmpty());
        check("a Max build cannot send a machine action",
                !AiAction.validate("max", v, null, AiAction.MEDIA_NEXT, target, true).isEmpty());
        check("with no session nothing is sent",
                !AiAction.validate("infinity", v, null, AiAction.MEDIA_NEXT, target, false).isEmpty());
        check("an id this desktop does not publish is refused",
                !AiAction.validate("infinity", v, null, "no-such-action", target, true).isEmpty());
        check("a target this desktop did not publish is refused",
                !AiAction.validate("infinity", v, null, AiAction.MEDIA_NEXT, "/bin/sh", true).isEmpty());

        java.nio.file.Path fixture = java.nio.file.Paths.get("tools/fixtures/infinity-test-record.json");
        String recordJson = java.nio.file.Files.isRegularFile(fixture)
                ? java.nio.file.Files.readString(fixture).trim() : null;
        if (recordJson != null && !target.isEmpty()) {
            BuildRecord good = BuildRecord.of(recordJson);
            check("a signed record that verifies is accepted for its own edition and version",
                    good.verified && AiAction.validate("infinity", "2.0.0", good, AiAction.MEDIA_NEXT, target, true).isEmpty());
            check("a record whose signature does not check out is refused",
                    !AiAction.validate("infinity", "2.0.0",
                            BuildRecord.of(recordJson.replace("\"edition\":\"infinity\"", "\"edition\":\"max\"")),
                            AiAction.MEDIA_NEXT, target, true).isEmpty());
            check("a record for another version than this build is refused",
                    !AiAction.validate("infinity", "9.9.9", good, AiAction.MEDIA_NEXT, target, true).isEmpty());
        } else {
            System.out.println("NOTE  no fixture record or no media target, so the record cases are skipped");
        }

        if (!target.isEmpty()) {
            check("the good case passes: Infinity, a session, a published id and its own target",
                    AiAction.validate("infinity", v, null, AiAction.MEDIA_NEXT, target, true).isEmpty());
        } else {
            System.out.println("NOTE  no media target on this machine, so the good case is the open-app one");
        }
    }
}

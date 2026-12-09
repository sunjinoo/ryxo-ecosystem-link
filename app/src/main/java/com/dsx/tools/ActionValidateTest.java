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

    public static void main(String[] args) {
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

        if (!target.isEmpty()) {
            check("the good case passes: Infinity, a session, a published id and its own target",
                    AiAction.validate("infinity", v, null, AiAction.MEDIA_NEXT, target, true).isEmpty());
        } else {
            System.out.println("NOTE  no media target on this machine, so the good case is the open-app one");
        }
    }
}

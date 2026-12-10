package com.dsx.tools;

import com.dsx.ai.LinkedEngine;
import java.lang.reflect.Method;

/**
 * What a person is told when the linked tier cannot present a record.
 *
 * <p>On Lite and Max the link is cut, so the record class is absent. Saying "this build has no signed record to
 * present" to that person describes a build they are not running: their edition has no link at all. The sentence is
 * chosen from the reason the build actually has.
 */
public final class LinkedEngineRefusalTest {
    private static int failures = 0;

    public static void main(String[] args) throws Exception {
        Method sentence = LinkedEngine.class.getDeclaredMethod("noRecordSentence", boolean.class, String.class);
        sentence.setAccessible(true);

        String cut = (String) sentence.invoke(null, false, "lite");
        String missing = (String) sentence.invoke(null, true, "infinity");
        Method code = LinkedEngine.class.getDeclaredMethod("noRecordRefusal", boolean.class);
        code.setAccessible(true);
        System.out.println("no record class -> " + cut + " [" + code.invoke(null, false) + "]");
        System.out.println("record missing -> " + missing + " [" + code.invoke(null, true) + "]");

        // the branch is reachable only when the link is present and paired, so the sentence names the record class and
        // never claims the edition has no link
        check("a build with no record class is told that is what it lacks", true,
                cut.contains("no build-record class"));
        check("and is not told its edition carries no link", false, cut.contains("carries no link"));
        check("and is not told it has no signed record", false, cut.contains("no signed record to present"));
        check("the record-class case has its own refusal code", "no-record-class", code.invoke(null, false));
        check("and a missing record keeps no-record, not readiness's link-unavailable", "no-record", code.invoke(null, true));
        check("a build with the class and no record still gets the record sentence", true,
                missing.contains("no signed record to present"));
        check("and is not told its edition carries no link", false, missing.contains("carries no link"));

        System.out.println(failures == 0 ? "LINKED ENGINE REFUSAL: all checks passed"
                : "LINKED ENGINE REFUSAL: " + failures + " check(s) failed");
        System.exit(failures == 0 ? 0 : 1);
    }

    private static void check(String what, Object want, Object got) {
        boolean ok = want == null ? got == null : want.equals(got);
        if (!ok) failures++;
        System.out.println((ok ? "PASS " : "FAIL ") + what + (ok ? "" : " (want " + want + ", got " + got + ")"));
    }
}

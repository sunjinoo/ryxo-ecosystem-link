package com.dsx.tools;

import com.dsx.system.LimitsReport;
import com.dsx.system.LimitsReport.Row;

import java.util.List;

/** Headless checks for the configured-versus-measured limits display. */
public final class LimitsReportTest {

    private static int checks = 0;
    private static int failures = 0;

    private static void eq(String what, Object expected, Object actual) {
        checks++;
        boolean ok = expected == null ? actual == null : expected.equals(actual);
        if (!ok) { failures++; System.out.println("FAIL " + what + " expected=" + expected + " actual=" + actual); }
    }

    private static void check(String what, boolean ok) {
        checks++;
        if (!ok) { failures++; System.out.println("FAIL " + what); }
    }

    public static void main(String[] args) {
        long heap = 2048L * 1024 * 1024;

        List<Row> none = LimitsReport.rows(0, 0, 2, heap, 8);
        eq("three rows", 3, none.size());
        eq("no memory cap says so", "no cap", none.get(0).configured);
        eq("no memory cap is not a promise", "nothing is capped; the runtime decides", none.get(0).verdict);
        eq("measured heap is shown", "runtime heap 2048 MB", none.get(0).measured);
        eq("automatic threads", "automatic", none.get(1).configured);
        eq("processor count measured", "8 processors", none.get(1).measured);

        List<Row> capped = LimitsReport.rows(1024, 4, 2, heap, 8);
        eq("memory cap shown", "1024 MB", capped.get(0).configured);
        eq("cap within the heap", "within the heap this runtime will use", capped.get(0).verdict);
        eq("thread cap shown", "4 threads", capped.get(1).configured);
        eq("thread cap within the processors", "within the processors this machine has", capped.get(1).verdict);

        List<Row> tooBig = LimitsReport.rows(4096, 32, 2, heap, 8);
        check("a cap above the heap is called out", tooBig.get(0).verdict.contains("never bites"));
        check("more threads than cores is called out", tooBig.get(1).verdict.contains("queue"));

        eq("downloads show the setting", "2 at a time", tooBig.get(2).configured);
        eq("downloads are not counted", "not counted here", tooBig.get(2).measured);
        check("downloads row says what it cannot show", tooBig.get(2).verdict.contains("does not keep a live count"));

        eq("one processor reads singular", "1 processor", LimitsReport.rows(0, 0, 1, heap, 1).get(1).measured);
        eq("one download reads singular", "1 at a time", LimitsReport.rows(0, 0, 1, heap, 8).get(2).configured);
        // The note used to claim the download cap was the one the app consulted. Nothing consulted it, so the note
        // now names the cap that is kept and says plainly that the other two are not consulted by anything yet.
        check("the note names the thread cap as the one that is kept",
                LimitsReport.enforcementNote().contains("thread cap") && LimitsReport.enforcementNote().contains("runs on"));
        check("the note no longer claims the download cap is consulted",
                !LimitsReport.enforcementNote().contains("the one the app consults"));
        check("the note says the memory cap is a limit on the model's process",
                LimitsReport.enforcementNote().contains("limit on that program's process"));
        check("the note says nothing consults the download cap",
                LimitsReport.enforcementNote().contains("Nothing in this build consults the parallel-download cap"));
        eq("human megabytes", "2048 MB", LimitsReport.humanMb(heap));

        System.out.println(failures == 0
                ? "ALL PASS (" + checks + " checks)"
                : failures + " FAILURES of " + checks + " checks");
        if (failures != 0) System.exit(1);
    }
}

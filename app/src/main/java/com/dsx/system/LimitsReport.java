package com.dsx.system;

import com.dsx.i18n.T;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * What the user configured against what this machine actually reports.
 *
 * <p>A limit shown on its own invites the reader to assume it is being honoured. Each row here carries the configured
 * value, the measured value and a verdict, and a value that cannot be measured says so instead of borrowing a number
 * from somewhere else.
 */
public final class LimitsReport {

    /** One line: the setting, what was asked for, what the machine says, and how those compare. */
    public static final class Row {
        public final String label;
        public final String configured;
        public final String measured;
        public final String verdict;

        Row(String label, String configured, String measured, String verdict) {
            this.label = label;
            this.configured = configured;
            this.measured = measured;
            this.verdict = verdict;
        }
    }

    private LimitsReport() { }

    public static List<Row> rows(ResourceLimits limits) {
        return rows(limits.memoryMb(), limits.threads(), limits.downloads(),
                Runtime.getRuntime().maxMemory(), Runtime.getRuntime().availableProcessors());
    }

    /**
     * The same rows from plain numbers, so they can be checked without a settings file or a running machine.
     *
     * @param memoryMb  the configured memory cap in MB, 0 for none
     * @param threads   the configured thread cap, 0 for automatic
     * @param downloads the configured parallel downloads
     * @param maxHeap   the heap the runtime reports, in bytes
     * @param cores     the processors the runtime reports
     */
    public static List<Row> rows(int memoryMb, int threads, int downloads, long maxHeap, int cores) {
        List<Row> out = new ArrayList<>();
        long heapMb = maxHeap / (1024L * 1024L);

        out.add(new Row("Memory cap",
                memoryMb <= 0 ? "no cap" : T.fmt("{0} MB", memoryMb),
                T.fmt("runtime heap {0} MB", heapMb),
                memoryMb <= 0 ? "nothing is capped; the runtime decides"
                        : memoryMb > heapMb ? "the cap is larger than the heap this runtime will use, so it never bites"
                        : "within the heap this runtime will use"));

        out.add(new Row("Thread cap",
                threads <= 0 ? "automatic" : T.count(threads, "{0} thread", "{0} threads"),
                cores == 1 ? T.fmt("{0} processor", cores) : T.fmt("{0} processors", cores),
                threads <= 0 ? "the app picks from the processors it sees"
                        : threads > cores ? "more threads than processors: the work will queue"
                        : "within the processors this machine has"));

        out.add(new Row("Parallel downloads",
                T.fmt("{0} at a time", downloads),
                T.t("not counted here"),
                "the app does not keep a live count of downloads in flight, so this row shows the setting only"));
        return out;
    }

    /**
     * What these rows do and do not promise, in the interface's own words.
     *
     * <p>Showing a cap beside a measured value reads as a promise that the cap is being kept. Only the thread cap is
     * kept today, so this says which one is and which ones are not rather than leaving the reader to assume.
     */
    public static String enforcementNote() {
        return "The thread cap is passed to the program that runs the model, so the model runs on that many threads. "
                + "The memory cap is a limit on that program's process on Linux. Nothing in this build consults the "
                + "parallel-download cap.";
    }

    public static String humanMb(long bytes) {
        return String.format(Locale.ROOT, "%d MB", bytes / (1024L * 1024L));
    }
}

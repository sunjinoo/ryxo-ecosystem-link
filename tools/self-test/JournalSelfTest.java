import com.dsx.system.SystemJournal;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Proves the restore path without a desktop: record, crash-detect, restore newest-first, verify. */
public final class JournalSelfTest {

    public static void main(String[] args) throws Exception {
        Path dir = Files.createTempDirectory("dsx-journal");
        List<String> order = new ArrayList<>();

        SystemJournal j = new SystemJournal(dir);
        j.load();
        SystemJournal.Entry a = j.record("wallpaper.set", "desktop", "old.png", "SPI_GETDESKWALLPAPER");
        SystemJournal.Entry b = j.record("shell.accent", "taskbar", "#0080ff", "registry read-back");
        check(a != null && b != null, "two entries recorded");
        check(Files.size(dir.resolve("journal.jsonl")) > 0, "journal flushed to disk before the change");

        SystemJournal after = new SystemJournal(dir);
        after.load();
        check(after.previousRunCrashed(), "an unclean exit is detected");
        check(after.pending() == 2, "both changes are still pending");

        List<SystemJournal.Entry> failed = after.restoreAll(e -> { order.add(e.capability); return true; });
        check(failed.isEmpty(), "nothing failed to restore");
        check(order.equals(List.of("shell.accent", "wallpaper.set")), "restored newest-first");
        check(after.pending() == 0, "journal empty after restore");

        after.markCleanExit();
        SystemJournal third = new SystemJournal(dir);
        third.load();
        check(!third.previousRunCrashed(), "a clean exit is recorded");

        SystemJournal.Entry c = after.record("window.frames", "hwnd:0x1a2b", "system-default", "DwmGetWindowAttribute");
        List<SystemJournal.Entry> keep = after.restoreAll(e -> false);
        check(c != null && keep.size() == 1 && after.pending() == 1, "a failed restore keeps its entry for the next start");

        System.out.println("journal self-test: all checks passed (" + dir + ")");
    }

    private static void check(boolean ok, String what) {
        if (!ok) { System.out.println("FAILED: " + what); System.exit(1); }
        System.out.println("  ok  " + what);
    }
}

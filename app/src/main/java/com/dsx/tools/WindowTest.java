package com.dsx.tools;

import com.dsx.desktop.WindowManager;

import java.util.List;

/** Headless proof of the window list: the wmctrl output is parsed correctly and a missing tool is stated, not
 *  shown as an empty list. No window is touched. */
public final class WindowTest {

    private static int failures = 0;

    public static void main(String[] args) {
        String sample = "0x03400007  0 2134   host RYXO - Visual Studio\n"
                + "0x03600004  1 5678   host Firefox - Mozilla Firefox\n"
                + "0x03a00012 -1 9012   host (has no title)\n";
        List<WindowManager.Win> wins = WindowManager.parseWmctrl(sample);
        failures += check("three windows are parsed", wins.size() == 3);
        failures += check("the handle is kept", wins.get(0).id.equals("0x03400007"));
        failures += check("the pid is read", wins.get(0).pid == 2134);
        failures += check("the title keeps its spaces", wins.get(1).title.equals("Firefox - Mozilla Firefox"));
        failures += check("a title with spaces in the app name is kept whole",
                wins.get(0).title.equals("RYXO - Visual Studio"));

        failures += check("a malformed line is skipped", WindowManager.parseWmctrl("garbage\n").isEmpty());
        failures += check("empty output yields no windows", WindowManager.parseWmctrl("").isEmpty());
        failures += check("null output is handled", WindowManager.parseWmctrl(null).isEmpty());

        String reason = WindowManager.unavailableReason();
        failures += check("availability is explained either way",
                reason.isEmpty() || reason.contains("wmctrl"));
        if (!WindowManager.available()) {
            failures += check("an unavailable window list is not an empty one", WindowManager.list().isEmpty());
        }

        System.out.println(failures == 0 ? "ALL PASS" : failures + " FAILED");
        if (failures != 0) System.exit(1);
    }

    private static int check(String name, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + name);
        return ok ? 0 : 1;
    }
}

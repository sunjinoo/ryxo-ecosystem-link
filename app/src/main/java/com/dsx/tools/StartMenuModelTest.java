package com.dsx.tools;

import com.dsx.launcher.AppEntry;
import com.dsx.startx.StartMenuModel;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Checks the Start menu's ordering, filtering and keyboard walk without opening a window. */
public final class StartMenuModelTest {

    private static int failures;

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        if (!ok) failures++;
    }

    private static AppEntry app(String name, String exec) {
        return new AppEntry(name, exec, "", "", "", "", "test");
    }

    public static void main(String[] a) {
        AppEntry firefox = app("Firefox", "firefox %u");
        AppEntry files = app("Files", "nautilus --new-window");
        AppEntry code = app("Code", "code");
        AppEntry music = app("Music", "rhythmbox");
        AppEntry terminal = app("Terminal", "gnome-terminal");
        List<AppEntry> all = List.of(firefox, files, code, music, terminal);

        StartMenuModel m = new StartMenuModel();
        m.update(all, List.of(firefox.key()), List.of(music.key(), files.key()), Map.of());
        List<StartMenuModel.Row> rows = m.rows();
        check("every application appears once: " + rows.size(), rows.size() == 5);
        check("the first row starts the pinned section", rows.get(0).section.equals("Pinned") && rows.get(0).name().equals("Firefox"));
        check("the row after a single pin starts the next section", rows.get(1).section.equals("Recent"));
        check("recent comes next: " + rows.get(1).name(), rows.get(1).name().equals("Music"));
        check("recent keeps its own order", rows.get(2).name().equals("Files"));
        check("the rest is under its own header", rows.get(3).section.equals("All applications"));
        check("the pinned entry is not repeated later",
                rows.stream().filter(r -> r.name().equals("Firefox")).count() == 1);

        check("the keyboard starts on the first row", m.selection() == 0);
        m.move(1);
        check("down moves one row", m.selection() == 1 && m.selected().name().equals("Music"));
        m.move(-1);
        m.move(-1);
        check("up from the top wraps to the last row", m.selection() == 4 && m.selected().name().equals("Terminal"));
        m.move(1);
        check("down from the bottom wraps to the first", m.selection() == 0 && m.selected().name().equals("Firefox"));

        m.setQuery("fi");
        List<StartMenuModel.Row> found = m.rows();
        check("a search flattens the sections: " + found.size(), found.size() == 2);
        check("a search has no section headers", found.stream().allMatch(r -> r.section.isEmpty()));
        check("the search matches the name", found.get(0).name().equals("Firefox"));
        check("the search also matches the command", found.get(1).name().equals("Files"));
        check("a search resets the selection to the first match", m.selection() == 0);

        m.setQuery("code");
        check("a search for a command finds the application", m.rows().size() == 1 && m.selected().name().equals("Code"));
        m.setQuery("nothing-here");
        check("a search with no match gives no rows", m.rows().isEmpty());
        check("an empty menu has no selection", m.selected() == null);
        m.move(1);
        check("the keyboard does not fall off an empty menu", m.selection() == 0);

        m.setQuery("");
        check("clearing the search brings the sections back", m.rows().size() == 5);

        // a group is its own section, and its members are not repeated in the pins or in the rest
        Map<String, List<String>> groups = new LinkedHashMap<>();
        groups.put("Work", List.of(code.key(), files.key()));
        m.update(all, List.of(code.key(), firefox.key()), List.of(music.key()), groups);
        List<StartMenuModel.Row> grouped = m.rows();
        check("the group gets its own header", grouped.stream().anyMatch(r -> r.section.equals("Work")));
        check("a grouped pin is not listed twice: " + grouped.size(), grouped.size() == 5);
        check("the loose pin stays under Pinned", grouped.get(0).section.equals("Pinned") && grouped.get(0).name().equals("Firefox"));
        check("the group's first row is Code", grouped.get(1).name().equals("Code") && grouped.get(1).section.equals("Work"));
        check("the group's second row is Files", grouped.get(2).name().equals("Files"));
        check("the recent entry is still there", grouped.get(3).name().equals("Music"));

        StartMenuModel empty = new StartMenuModel();
        empty.update(new ArrayList<>(), List.of(), List.of(), Map.of());
        check("a machine with no applications shows nothing rather than an invention", empty.rows().isEmpty() && empty.total() == 0);

        System.out.println(failures == 0 ? "StartMenuModelTest: all checks passed" : "StartMenuModelTest: " + failures + " failed");
        if (failures > 0) System.exit(1);
    }
}

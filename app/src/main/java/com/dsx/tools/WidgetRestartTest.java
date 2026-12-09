package com.dsx.tools;

import com.dsx.core.Settings;
import com.dsx.widgets.Widget;
import com.dsx.widgets.WidgetKind;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Headless proof that widget positions survive a restart: the host writes widgets to settings through
 * {@code desktop.widgets} (WidgetHost.save), so this test writes them the same way, drops the whole Settings object,
 * builds a new one from the same file, and checks every field comes back.
 */
public final class WidgetRestartTest {

    private static int failures = 0;

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        if (!ok) failures++;
    }

    private static Widget widget(String id, WidgetKind kind, double x, double y, double w, double h,
                                 boolean visible, String text) {
        Widget k = new Widget();
        k.id = id;
        k.kind = kind;
        k.x = x; k.y = y; k.w = w; k.h = h;
        k.visible = visible;
        k.text = text;
        return k;
    }

    @SuppressWarnings("unchecked")
    private static List<Widget> readWidgets(Settings s) {
        List<Widget> out = new ArrayList<>();
        for (Object o : s.getList("desktop.widgets")) {
            if (o instanceof Map) out.add(Widget.fromMap((Map<String, Object>) o));
        }
        return out;
    }

    private static void writeWidgets(Settings s, List<Widget> widgets) {
        List<Object> list = new ArrayList<>();
        for (Widget w : widgets) list.add(w.toMap());
        s.set("desktop.widgets", list);
    }

    public static void main(String[] args) throws Exception {
        Path dir = Files.createTempDirectory("ryxo-widget-restart");
        Path file = dir.resolve("settings.json");

        List<Widget> placed = List.of(
                widget("clock-a", WidgetKind.CLOCK, 300, 180, 280, 200, true, ""),
                widget("cpu-a", WidgetKind.CPU, 760, 260, 300, 150, true, ""),
                widget("media-a", WidgetKind.MUSIC, 420, 470, 420, 170, false, "pinned track"));

        Settings first = new Settings(file);
        first.load();
        writeWidgets(first, placed);
        first.save();

        String raw = Files.readString(file);
        check("positions reach the file on disk, not just memory",
                raw.contains("300") && raw.contains("760") && raw.contains("470"));

        // Restart: a brand new Settings over the same file, nothing carried over in memory.
        Settings second = new Settings(file);
        second.load();
        List<Widget> back = readWidgets(second);
        check("all three widgets come back after a restart: " + back.size(), back.size() == 3);
        if (back.size() == 3) {
            for (int i = 0; i < 3; i++) {
                Widget a = placed.get(i), b = back.get(i);
                check("widget " + a.id + " keeps id, kind, place, size, visibility and text",
                        a.id.equals(b.id) && a.kind == b.kind
                                && a.x == b.x && a.y == b.y && a.w == b.w && a.h == b.h
                                && a.visible == b.visible && a.pinned == b.pinned
                                && a.text.equals(b.text));
            }
        }

        // A user drags one widget, then restarts again: the moved place is what comes back.
        if (back.size() == 3) {
            back.get(1).x = 1024;
            back.get(1).y = 96;
            writeWidgets(second, back);
            second.save();

            Settings third = new Settings(file);
            third.load();
            List<Widget> again = readWidgets(third);
            check("a widget moved before the restart comes back where it was dropped",
                    again.size() == 3 && again.get(1).x == 1024 && again.get(1).y == 96);
            check("the widget that was not moved keeps its own place",
                    again.size() == 3 && again.get(0).x == 300 && again.get(0).y == 180
                            && again.get(2).x == 420 && again.get(2).y == 470);
            check("a hidden widget stays hidden across the restart",
                    again.size() == 3 && !again.get(2).visible);
        }

        // A hand-edited or damaged entry must not take the rest of the desktop with it.
        Files.writeString(file, "{\"desktop\":{\"widgets\":[{\"id\":\"bad\",\"kind\":\"NOT_A_KIND\",\"x\":\"oops\"},"
                + "{\"id\":\"clock-b\",\"kind\":\"CLOCK\",\"x\":640,\"y\":320}]}}");
        Settings damaged = new Settings(file);
        damaged.load();
        List<Widget> recovered = readWidgets(damaged);
        check("a damaged widget entry does not lose the good one next to it",
                recovered.size() == 2 && "clock-b".equals(recovered.get(1).id)
                        && recovered.get(1).x == 640 && recovered.get(1).y == 320);

        System.out.println(failures == 0 ? "WIDGET RESTART: all checks passed"
                : "WIDGET RESTART: " + failures + " check(s) failed");
        if (failures > 0) System.exit(1);
    }
}

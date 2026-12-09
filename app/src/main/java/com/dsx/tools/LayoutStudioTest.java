package com.dsx.tools;

import com.dsx.widgets.Widget;
import com.dsx.widgets.WidgetHost;
import com.dsx.widgets.WidgetKind;
import javafx.geometry.Rectangle2D;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The layout studio's one real job: what a person arranges on the canvas becomes where the widget actually sits.
 * The page and this program call the same method, so a pass here is a pass for the page.
 */
public final class LayoutStudioTest {

    private static int failed;

    public static void main(String[] args) {
        List<Rectangle2D> screens = List.of(new Rectangle2D(0, 0, 1280, 1000));

        Widget clock = widget("clock-1", WidgetKind.CLOCK, 40, 40, 240, 110);
        Widget cpu = widget("cpu-1", WidgetKind.CPU, 320, 40, 230, 120);
        List<Widget> live = new ArrayList<>(List.of(clock, cpu));

        Map<String, double[]> rects = new LinkedHashMap<>();
        rects.put("clock-1", new double[]{120, 200, 300, 140});
        int moved = WidgetHost.applyRects(live, rects, screens);
        check("a moved panel moves the widget", moved == 1 && clock.x == 120 && clock.y == 200 && clock.w == 300 && clock.h == 140);
        check("a panel not in the layout is left alone", cpu.x == 320 && cpu.y == 40);

        moved = WidgetHost.applyRects(live, rects, screens);
        check("applying the same layout twice changes nothing the second time", moved == 0);

        Map<String, double[]> off = new LinkedHashMap<>();
        off.put("clock-1", new double[]{5000, 5000, 240, 110});
        WidgetHost.applyRects(live, off, screens);
        check("a panel dragged past the edge lands on the screen, not off it",
                clock.x + clock.w <= 1280 && clock.y + clock.h <= 1000 && clock.x >= 0 && clock.y >= 0);

        Map<String, double[]> unknown = new LinkedHashMap<>();
        unknown.put("not-a-widget", new double[]{10, 10, 10, 10});
        moved = WidgetHost.applyRects(live, unknown, screens);
        check("a layout naming a widget that is gone changes nothing", moved == 0 && live.size() == 2);

        Map<String, double[]> resize = new LinkedHashMap<>();
        resize.put("cpu-1", new double[]{320, 40, 400, 200});
        WidgetHost.applyRects(live, resize, screens);
        check("resizing a panel resizes the widget", cpu.w == 400 && cpu.h == 200);

        if (failed > 0) {
            System.out.println(failed + " FAILED");
            System.exit(1);
        }
        System.out.println("ALL PASS (" + 6 + " checks)");
    }

    private static Widget widget(String id, WidgetKind kind, double x, double y, double width, double height) {
        Widget made = new Widget();
        made.id = id;
        made.kind = kind;
        made.x = x;
        made.y = y;
        made.w = width;
        made.h = height;
        return made;
    }

    private static void check(String what, boolean ok) {
        if (!ok) failed++;
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
    }
}

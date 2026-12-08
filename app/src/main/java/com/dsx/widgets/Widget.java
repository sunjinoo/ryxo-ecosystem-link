package com.dsx.widgets;

import com.dsx.core.Json;

import java.util.LinkedHashMap;
import java.util.Map;

/** Persisted widget state: which kind, where, how big, visible or not. */
public final class Widget {
    public String id;
    public WidgetKind kind;
    public double x = 120, y = 120, w = 240, h = 140;
    public boolean visible = true;
    /** Pinned means the widget stays above other windows; unpinned lets it fall behind them. */
    public boolean pinned = true;
    /** Pass-through means the window ignores the mouse so clicks reach the desktop underneath it. */
    public boolean passThrough = false;
    public String text = "";

    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("kind", kind.name());
        m.put("x", x); m.put("y", y); m.put("w", w); m.put("h", h);
        m.put("visible", visible);
        m.put("pinned", pinned);
        m.put("passThrough", passThrough);
        m.put("text", text);
        return m;
    }

    public static Widget fromMap(Map<String, Object> m) {
        Widget w = new Widget();
        w.id = Json.str(m, "id", "w" + System.currentTimeMillis());
        try { w.kind = WidgetKind.valueOf(Json.str(m, "kind", "CLOCK")); } catch (Exception e) { w.kind = WidgetKind.CLOCK; }
        w.x = Json.dbl(m, "x", w.x); w.y = Json.dbl(m, "y", w.y);
        w.w = Json.dbl(m, "w", w.w); w.h = Json.dbl(m, "h", w.h);
        w.visible = Json.bool(m, "visible", true);
        w.pinned = Json.bool(m, "pinned", true);
        w.passThrough = Json.bool(m, "passThrough", false);
        w.text = Json.str(m, "text", "");
        return w;
    }
}

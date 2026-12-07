package com.dsx.widgets;

import com.dsx.core.Log;
import com.dsx.metrics.Snapshot;
import com.dsx.ui.AppContext;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.stage.Stage;
import javafx.stage.StageStyle;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Desktop widgets: small always-on-top frameless windows that sit over the desktop.
 * They read the same live metrics as the dashboard; none of them invent values.
 */
public final class WidgetHost {
    private final AppContext ctx;
    private final Map<String, Stage> stages = new LinkedHashMap<>();
    private final Map<String, Label> valueLabels = new HashMap<>();
    private final Map<String, TextArea> notes = new HashMap<>();
    private final List<Widget> widgets = new ArrayList<>();

    public WidgetHost(AppContext ctx) {
        this.ctx = ctx;
        load();
        ctx.metrics.addListener(s -> Platform.runLater(() -> render(s)));
        javafx.animation.Timeline clock = new javafx.animation.Timeline(
                new javafx.animation.KeyFrame(javafx.util.Duration.seconds(1), e -> renderClock()));
        clock.setCycleCount(javafx.animation.Timeline.INDEFINITE);
        clock.play();
    }

    public List<Widget> widgets() { return widgets; }

    /** Reads the widgets saved in settings. Called at startup, so the desktop comes back as he left it. */
    public void load() {
        for (Object o : ctx.settings.getList("desktop.widgets")) {
            if (o instanceof Map) {
                @SuppressWarnings("unchecked") Map<String, Object> m = (Map<String, Object>) o;
                widgets.add(Widget.fromMap(m));
            }
        }
    }

    public void save() {
        List<Object> list = new ArrayList<>();
        for (Widget w : widgets) list.add(w.toMap());
        ctx.settings.set("desktop.widgets", list);
        ctx.settings.save();
    }

    public Widget add(WidgetKind kind) {
        Widget w = new Widget();
        w.kind = kind;
        w.id = kind.name().toLowerCase() + "-" + (System.currentTimeMillis() % 100000);
        w.x = 140 + (widgets.size() % 5) * 40;
        w.y = 140 + (widgets.size() % 5) * 40;
        switch (kind) {
            case CLOCK: w.w = 240; w.h = 110; break;
            case CALENDAR: w.w = 260; w.h = 240; break;
            case NOTES: w.w = 260; w.h = 200; break;
            default: w.w = 230; w.h = 120;
        }
        widgets.add(w);
        save();
        open(w);
        return w;
    }

    public void remove(Widget w) {
        Stage s = stages.remove(w.id);
        if (s != null) s.close();
        widgets.remove(w);
        save();
    }

    /**
     * Replaces every widget with the given set, closing the windows that are open.
     * Used when a saved profile puts a different desktop back.
     */
    public void replaceAll(List<Widget> next) {
        for (Stage s : new ArrayList<>(stages.values())) s.close();
        stages.clear();
        widgets.clear();
        for (Widget w : next) {
            if (w.id == null || w.id.isBlank()) w.id = w.kind.name().toLowerCase() + "-" + (System.currentTimeMillis() % 100000);
            widgets.add(w);
        }
        save();
        openAll();
    }

    public void toggle(Widget w) {
        w.visible = !w.visible;
        save();
        if (w.visible) open(w); else {
            Stage s = stages.remove(w.id);
            if (s != null) s.close();
        }
    }

    public void openAll() {
        for (Widget w : widgets) if (w.visible) open(w);
    }

    private void open(Widget w) {
        if (stages.containsKey(w.id)) return;
        if (!w.kind.functional) {
            ctx.notifications.warn(w.kind.label + " unavailable",
                    w.kind.description);
            return;
        }
        Stage s = new Stage(StageStyle.TRANSPARENT);
        s.initOwner(null);
        s.setAlwaysOnTop(true);
        s.setTitle("Ryxo " + w.kind.label);

        VBox box = new VBox(4);
        box.setPadding(new Insets(12, 14, 12, 14));
        box.setStyle("-fx-background-color: rgba(12,14,20,0.82); -fx-background-radius: 14; -fx-border-radius: 14; -fx-border-color: rgba(255,255,255,0.12);");
        Label title = new Label(w.kind.label.toUpperCase());
        title.setStyle("-fx-text-fill: rgba(255,255,255,0.55); -fx-font-size: 9.5px; -fx-font-weight: bold;");
        Label value = new Label("");
        value.setStyle("-fx-text-fill: #ffffff; -fx-font-size: 22px; -fx-font-weight: bold;");
        value.setWrapText(true);
        box.getChildren().addAll(title, value);
        valueLabels.put(w.id, value);

        if (w.kind == WidgetKind.NOTES) {
            TextArea area = new TextArea(w.text);
            area.setPrefRowCount(6);
            area.setStyle("-fx-control-inner-background: rgba(255,255,255,0.06); -fx-text-fill: #ffffff; -fx-background-color: transparent;");
            area.textProperty().addListener((o, a, b) -> { w.text = b; save(); });
            box.getChildren().add(area);
            notes.put(w.id, area);
        }
        if (w.kind == WidgetKind.CALENDAR) {
            Label month = new Label(monthText());
            month.setStyle("-fx-text-fill: rgba(255,255,255,0.85); -fx-font-size: 12px;");
            month.setWrapText(true);
            box.getChildren().add(month);
        }

        final double[] drag = new double[2];
        box.setOnMousePressed(e -> { drag[0] = e.getSceneX(); drag[1] = e.getSceneY(); });
        box.setOnMouseDragged(e -> {
            s.setX(e.getScreenX() - drag[0]);
            s.setY(e.getScreenY() - drag[1]);
            w.x = s.getX();
            w.y = s.getY();
        });
        box.setOnMouseReleased(e -> save());

        Scene scene = new Scene(box, w.w, w.h, Color.TRANSPARENT);
        s.setScene(scene);
        s.setX(w.x);
        s.setY(w.y);
        s.setWidth(w.w);
        s.setHeight(w.h);
        s.show();
        stages.put(w.id, s);
        Log.info("widget opened: " + w.kind.label + " at " + (int) w.x + "," + (int) w.y);
        render(ctx.metrics.latest());
        renderClock();
    }

    private void renderClock() {
        String time = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"));
        String date = LocalDate.now().format(DateTimeFormatter.ofPattern("EEE, dd MMM yyyy"));
        for (Widget w : widgets) {
            Label l = valueLabels.get(w.id);
            if (l == null) continue;
            if (w.kind == WidgetKind.CLOCK) l.setText(time + "\n" + date);
        }
    }

    private void render(Snapshot s) {
        if (s == null) return;
        for (Widget w : widgets) {
            Label l = valueLabels.get(w.id);
            if (l == null) continue;
            switch (w.kind) {
                case CPU:
                    l.setText(String.format(Locale.ROOT, "%.1f%%", s.cpuLoad) + "\n" + s.cores + " threads");
                    break;
                case MEMORY:
                    l.setText(String.format(Locale.ROOT, "%.1f%%", s.ramUsedPct()) + "\n"
                            + String.format(Locale.ROOT, "%.1f GB free", s.ramAvailable / (1024.0 * 1024 * 1024)));
                    break;
                case NETWORK:
                    l.setText(rate(s.netRxPerSec) + " down\n" + rate(s.netTxPerSec) + " up");
                    break;
                case STORAGE:
                    l.setText(String.format(Locale.ROOT, "%.1f%%", s.diskUsedPct()) + "\n"
                            + String.format(Locale.ROOT, "%.1f GB free", s.diskUsable / (1024.0 * 1024 * 1024)));
                    break;
                default:
                    break;
            }
        }
    }

    private static String rate(double bps) {
        if (bps < 1024) return String.format(Locale.ROOT, "%.0f B/s", bps);
        if (bps < 1024 * 1024) return String.format(Locale.ROOT, "%.0f KB/s", bps / 1024);
        return String.format(Locale.ROOT, "%.1f MB/s", bps / (1024 * 1024));
    }

    private static String monthText() {
        LocalDate today = LocalDate.now();
        LocalDate first = today.withDayOfMonth(1);
        StringBuilder b = new StringBuilder();
        b.append(today.getMonth().name().charAt(0)).append(today.getMonth().name().substring(1).toLowerCase()).append(' ').append(today.getYear()).append('\n');
        b.append("Mo Tu We Th Fr Sa Su\n");
        int shift = (first.getDayOfWeek().getValue() + 6) % 7;
        for (int i = 0; i < shift; i++) b.append("   ");
        for (int d = 1; d <= today.lengthOfMonth(); d++) {
            String cell = (d == today.getDayOfMonth()) ? "[" + d + "]" : String.valueOf(d);
            b.append(String.format("%3s", cell));
            if ((shift + d) % 7 == 0) b.append('\n');
        }
        return b.toString();
    }

    public void closeAll() {
        for (Stage s : stages.values()) s.close();
        stages.clear();
    }
}

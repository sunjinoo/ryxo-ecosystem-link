package com.dsx.ui.views;

import com.dsx.hwmon.AlertRule;
import com.dsx.hwmon.GameMonitorProfile;
import com.dsx.hwmon.HardwareMonitor;
import com.dsx.i18n.T;
import com.dsx.sensors.Metric;
import com.dsx.sensors.Reading;
import com.dsx.sensors.SensorHub;
import com.dsx.ui.AppContext;
import com.dsx.ui.Shell;
import com.dsx.ui.View;
import com.dsx.ui.components.Card;
import com.dsx.ui.components.Sparkline;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Slider;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Hardware: the live readings, the recent history, the session's own figures, the alerts, and the per-game overlay
 * profiles, all reading from the one sampler in {@link HardwareMonitor}.
 *
 * <p>Every value on this page carries where it came from. A metric this machine cannot provide is shown as
 * NOT SUPPORTED with the reason the source gave, and one that is simply absent this second is shown as UNAVAILABLE,
 * because those two mean different things to the person reading them. Nothing here fills a gap with a zero.
 */
public final class HardwareView implements View {

    private final AppContext ctx;
    private final ScrollPane root = new ScrollPane();
    private final VBox content = new VBox(14);
    private final Map<String, Label> values = new LinkedHashMap<>();
    private final Map<String, Sparkline> graphs = new LinkedHashMap<>();
    private final Map<String, VBox> bars = new LinkedHashMap<>();
    private final Label summary = new Label();
    private final Label overhead = new Label();
    /** What the overlay itself costs: refresh count, average and worst build time, and its own frame time. */
    private final Label overlayCost = new Label();
    /** What the frame capture is doing right now, in one sentence, and the one way out of a refused capture. */
    private final Label capture = new Label();
    private final Button retryCapture = new Button(T.t("Retry as administrator"));
    private final GridPane table = new GridPane();
    private final GridPane session = new GridPane();
    private Consumer<HardwareMonitor.Sample> listener;
    private boolean built;

    public HardwareView(AppContext ctx, Shell shell) {
        this.ctx = ctx;
        root.setFitToWidth(true);
        content.setPadding(new Insets(18, 20, 26, 20));
        root.setContent(content);
    }

    @Override public String id() { return "hardware"; }

    @Override public String title() { return "Hardware"; }

    @Override public Node node() { return root; }

    @Override public void onShow() {
        if (!built) {
            build();
            built = true;
        }
        if (listener == null) {
            listener = this::sampleArrived;
            ctx.hwmon.addListener(listener);
        }
        HardwareMonitor.Sample s = ctx.hwmon.latest();
        if (s != null) apply(s);
        else summary.setText(T.t("The monitor is taking its first sample."));
    }

    @Override public void onHide() {
        if (listener != null) {
            ctx.hwmon.removeListener(listener);
            listener = null;
        }
    }

    private void build() {
        Label title = new Label(T.t("Hardware"));
        title.getStyleClass().add("section-title");
        Label sub = new Label(T.t("Live readings from this machine, with the source of every figure. Monitoring only: nothing on this page changes a clock, a voltage or a fan."));
        sub.getStyleClass().add("metric-note");
        sub.setWrapText(true);
        content.getChildren().addAll(new VBox(4, title, sub));

        summary.getStyleClass().add("metric-value");
        content.getChildren().add(summary);

        content.getChildren().add(tiles());
        content.getChildren().add(perCoreCard());
        content.getChildren().add(tableCard());
        content.getChildren().add(sessionCard());
        content.getChildren().add(alertsCard());
        content.getChildren().add(profilesCard());
        content.getChildren().add(overlayCard());
        content.getChildren().add(captureCard());
        content.getChildren().add(overheadCard());
        // The card says what the capture is doing before the first sample arrives, so it is never a blank row waiting
        // for the sampler.
        refreshCapture();
    }

    // ---- live tiles -----------------------------------------------------------------------------------------

    private Node tiles() {
        FlowPane pane = new FlowPane(12, 12);
        addTile(pane, "cpu.load.total", T.t("CPU usage"), true);
        addTile(pane, "gpu.load", T.t("GPU usage"), true);
        addTile(pane, "ram.percent", T.t("Memory in use"), true);
        addTile(pane, "cpu.temp", T.t("CPU temperature"), false);
        addTile(pane, "gpu.temp", T.t("GPU temperature"), false);
        addTile(pane, "gpu.mem.used", T.t("VRAM used"), false);
        addTile(pane, "fps.current", T.t("Frame rate"), false);
        return pane;
    }

    private void addTile(FlowPane pane, String metricId, String label, boolean graph) {
        Card card = new Card(label).withAccentBar();
        card.setPrefWidth(210);
        Label value = new Label(T.t("-"));
        value.getStyleClass().add("metric-value");
        value.setWrapText(true);
        values.put(metricId, value);
        VBox box = new VBox(6, value);
        if (graph) {
            Sparkline sp = new Sparkline(90);
            sp.setPrefHeight(34);
            graphs.put(metricId, sp);
            box.getChildren().add(sp);
        }
        card.setBody(box);
        pane.getChildren().add(card);
    }

    // ---- per core -------------------------------------------------------------------------------------------

    private Card perCoreCard() {
        Card card = new Card(T.t("Per core")).withAccentBar();
        card.subtitle(T.t("Each logical processor as the operating system counts it. A machine that reports one core per package shows what it has."));
        VBox box = new VBox(4);
        card.setBody(box);
        card.setUserData(box);
        return card;
    }

    private void drawCores(List<Reading> readings, Card card) {
        VBox box = (VBox) card.getUserData();
        if (box == null) return;
        int shown = 0;
        for (Reading r : readings) {
            if (!Metric.isPerCore(r.metric)) continue;
            VBox bar = bars.computeIfAbsent(r.metric, id -> {
                Label name = new Label(T.t(Metric.describe(id).label));
                name.getStyleClass().add("metric-note");
                Region fill = new Region();
                fill.setStyle("-fx-background-color: #4cc9f0; -fx-background-radius: 3;");
                Region track = new Region();
                track.setStyle("-fx-background-color: rgba(255,255,255,0.08); -fx-background-radius: 3;");
                StackPane stack = new StackPane(track, fill);
                stack.setAlignment(Pos.CENTER_LEFT);
                stack.setPrefHeight(6);
                StackPane.setAlignment(fill, Pos.CENTER_LEFT);
                Label pct = new Label();
                pct.getStyleClass().add("metric-note");
                HBox row = new HBox(8, name, stack, pct);
                row.setAlignment(Pos.CENTER_LEFT);
                HBox.setHgrow(stack, Priority.ALWAYS);
                name.setMinWidth(90);
                pct.setMinWidth(52);
                VBox holder = new VBox(row);
                holder.setUserData(new Object[]{fill, pct});
                box.getChildren().add(holder);
                return holder;
            });
            Object[] parts = (Object[]) bar.getUserData();
            Region fill = (Region) parts[0];
            Label pct = (Label) parts[1];
            double p = r.measured ? Math.max(0, Math.min(100, r.value)) : 0;
            fill.setMaxWidth(Math.max(1, 240 * p / 100.0));
            fill.setPrefWidth(Math.max(1, 240 * p / 100.0));
            pct.setText(r.measured ? Math.round(p) + " %" : readingState(r));
            shown++;
        }
        if (shown == 0) {
            Label none = new Label(T.t("This machine does not report per-core usage."));
            none.getStyleClass().add("metric-note");
            if (box.getChildren().isEmpty()) box.getChildren().add(none);
        }
    }

    // ---- the full table -------------------------------------------------------------------------------------

    private Card tableCard() {
        Card card = new Card(T.t("Every metric")).withAccentBar();
        card.subtitle(T.t("Readings, their sources, and their current status."));
        table.setHgap(14);
        table.setVgap(6);
        Label h1 = new Label(T.t("Metric"));
        Label h2 = new Label(T.t("Value"));
        Label h3 = new Label(T.t("Source or reason"));
        h1.getStyleClass().add("metric-note");
        h2.getStyleClass().add("metric-note");
        h3.getStyleClass().add("metric-note");
        table.addRow(0, h1, h2, h3);
        card.setBody(table);
        return card;
    }

    private void drawTable(List<Reading> readings) {
        table.getChildren().removeIf(n -> GridPane.getRowIndex(n) != null && GridPane.getRowIndex(n) > 0);
        int row = 1;
        for (Reading r : readings) {
            Metric m = Metric.describe(r.metric);
            Label name = new Label(m == null ? r.metric : T.t(m.label));
            Label value = new Label(r.measured ? r.display() : readingState(r));
            Label why = new Label(T.t(r.measured ? r.source : r.reason));
            why.setWrapText(true);
            why.getStyleClass().add("metric-note");
            if (!r.measured) value.setStyle("-fx-text-fill: #f4a261;");
            table.addRow(row++, name, value, why);
            if (row > 60) break;
        }
    }

    // ---- session --------------------------------------------------------------------------------------------

    private Card sessionCard() {
        Card card = new Card(T.t("This session")).withAccentBar();
        card.subtitle(T.t("Lowest, average and highest of every metric measured since the app started. Absent samples are not counted as zero."));
        session.setHgap(14);
        session.setVgap(6);
        card.setBody(session);
        return card;
    }

    private void drawSession() {
        session.getChildren().clear();
        Label h1 = new Label(T.t("Metric"));
        Label h2 = new Label(T.t("Low"));
        Label h3 = new Label(T.t("Average"));
        Label h4 = new Label(T.t("High"));
        for (Label l : new Label[]{h1, h2, h3, h4}) l.getStyleClass().add("metric-note");
        session.addRow(0, h1, h2, h3, h4);
        int row = 1;
        for (String id : ctx.hwmon.trackedMetrics()) {
            Metric m = Metric.describe(id);
            com.dsx.hwmon.MetricHistory h = ctx.hwmon.history(id);
            if (h.empty()) continue;
            String unit = m == null ? "" : m.unit;
            session.addRow(row++,
                    new Label(m == null ? id : T.t(m.label)),
                    new Label(num(h.sessionMin(), unit)),
                    new Label(num(h.average(), unit)),
                    new Label(num(h.sessionMax(), unit)));
            if (row > 30) break;
        }
        if (row == 1) {
            Label none = new Label(T.t("Nothing measured yet."));
            none.getStyleClass().add("metric-note");
            session.addRow(1, none);
        }
    }

    // ---- alerts ---------------------------------------------------------------------------------------------

    private Card alertsCard() {
        Card card = new Card(T.t("Alerts")).withAccentBar();
        card.subtitle(T.t("An alert is raised once when a metric stays past its threshold, then stays quiet for its cooldown. A sensor that stops answering never raises one."));
        VBox box = new VBox(8);
        VBox list = new VBox(6);
        Runnable[] redraw = new Runnable[1];
        redraw[0] = () -> {
            list.getChildren().clear();
            for (AlertRule r : ctx.hwmon.alerts().rules()) {
                Label line = new Label(r.describe());
                line.getStyleClass().add("metric-note");
                line.setWrapText(true);
                HBox.setHgrow(line, Priority.ALWAYS);
                Button off = new Button(T.t("Remove"));
                off.setOnAction(e -> {
                    ctx.hwmon.alerts().removeRule(r);
                    ctx.hwmon.store().removeAlert(r);
                    redraw[0].run();
                });
                HBox row = new HBox(10, line, off);
                row.setAlignment(Pos.CENTER_LEFT);
                list.getChildren().add(row);
            }
            if (list.getChildren().isEmpty()) {
                Label none = new Label(T.t("No alerts are set."));
                none.getStyleClass().add("metric-note");
                list.getChildren().add(none);
            }
        };
        redraw[0].run();

        ComboBox<String> metric = new ComboBox<>();
        for (Metric m : Metric.catalogue()) {
            if (m.unit.isEmpty() || m.unit.equals("B") || m.unit.equals("B/s")) continue;
            metric.getItems().add(m.id);
        }
        metric.setValue("gpu.temp");
        ComboBox<String> direction = new ComboBox<>();
        direction.setId("a11y-alert-direction");
        direction.getItems().addAll("above", "below");
        direction.setValue("above");
        TextField threshold = new TextField("85");
        threshold.setId("a11y-alert-threshold");
        threshold.setPrefColumnCount(5);
        Button add = new Button(T.t("Add"));
        add.setOnAction(e -> {
            double t;
            try {
                t = Double.parseDouble(threshold.getText().trim());
            } catch (Exception bad) {
                ctx.notifications.warn(T.t("That threshold is not a number"), T.t("Write the figure the alert compares against, for example 85."));
                return;
            }
            AlertRule rule = new AlertRule(metric.getValue(), "below".equals(direction.getValue())
                    ? AlertRule.Direction.BELOW : AlertRule.Direction.ABOVE, t, 5000, 120_000, true);
            ctx.hwmon.alerts().addRule(rule);
            ctx.hwmon.store().addAlert(rule);
            redraw[0].run();
        });
        HBox form = new HBox(8, new Label(T.t("When")), metric, direction, threshold, add);
        form.setAlignment(Pos.CENTER_LEFT);
        box.getChildren().addAll(list, form);
        card.setBody(box);
        return card;
    }

    // ---- per game profiles ----------------------------------------------------------------------------------

    private Card profilesCard() {
        Card card = new Card(T.t("Per-game overlay profiles")).withAccentBar();
        card.subtitle(T.t("What the overlay shows, where it sits and how big it is, for one game at a time. A profile matches a game by its executable name."));
        VBox box = new VBox(8);
        VBox list = new VBox(6);
        Runnable[] redraw = new Runnable[1];
        redraw[0] = () -> {
            list.getChildren().clear();
            for (GameMonitorProfile p : ctx.hwmon.store().profiles()) {
                Label line = new Label(p.displayName + " (" + p.exe + ") - " + p.metrics.size() + " " + T.t("metrics")
                        + ", " + p.anchor.name().toLowerCase(Locale.ROOT).replace('_', ' ')
                        + ", " + Math.round(p.scale * 100) + "% " + T.t("size")
                        + ", " + Math.round(p.opacity * 100) + "% " + T.t("opaque"));
                line.getStyleClass().add("metric-note");
                line.setWrapText(true);
                HBox.setHgrow(line, Priority.ALWAYS);
                Button remove = new Button(T.t("Remove"));
                remove.setOnAction(e -> {
                    ctx.hwmon.store().removeProfile(p.exe);
                    redraw[0].run();
                });
                HBox row = new HBox(10, line, remove);
                row.setAlignment(Pos.CENTER_LEFT);
                list.getChildren().add(row);
            }
            if (list.getChildren().isEmpty()) {
                Label none = new Label(T.t("No game has its own profile yet. The overlay uses the global settings."));
                none.getStyleClass().add("metric-note");
                none.setWrapText(true);
                list.getChildren().add(none);
            }
        };
        redraw[0].run();

        TextField exe = new TextField();
        // the placeholder reads as a sentence to a screen reader, so the field is named for what it is instead
        exe.setId("a11y-game-path");
        exe.setPromptText(T.t("game executable, for example eldenring.exe"));
        exe.setPrefColumnCount(22);
        ComboBox<String> anchor = new ComboBox<>();
        for (GameMonitorProfile.Anchor a : GameMonitorProfile.Anchor.values()) {
            anchor.getItems().add(a.name());
        // It decides where the overlay is pinned, and it has no label of its own: "anchor" is our word, not a person's.
        anchor.setAccessibleText(T.t("Overlay position"));
        }
        anchor.setValue(GameMonitorProfile.Anchor.TOP_LEFT.name());
        Slider scale = new Slider(0.7, 2.0, 1.0);
        Slider opacity = new Slider(0.25, 1.0, 0.9);
        Button create = new Button(T.t("Create profile"));
        create.setMinWidth(Region.USE_PREF_SIZE);
        create.setOnAction(e -> {
            String name = exe.getText() == null ? "" : exe.getText().trim();
            if (name.isEmpty()) {
                ctx.notifications.warn(T.t("Name the game"), T.t("Write the executable name the game runs as, for example eldenring.exe."));
                return;
            }
            GameMonitorProfile p = new GameMonitorProfile(name);
            p.anchor = GameMonitorProfile.Anchor.parse(anchor.getValue());
            p.scale = scale.getValue();
            p.opacity = opacity.getValue();
            ctx.hwmon.store().put(p);
            exe.clear();
            redraw[0].run();
        });
        HBox form = new HBox(8, exe, anchor, new Label(T.t("size")), scale, new Label(T.t("opacity")), opacity, create);
        form.setAlignment(Pos.CENTER_LEFT);
        box.getChildren().addAll(list, form);
        card.setBody(box);
        return card;
    }

    // ---- what the monitor costs ------------------------------------------------------------------------------

    // ---- the frame capture ------------------------------------------------------------------------------------

    /**
     * What is being captured right now, and why it is not, in the words of the state the capture is actually in. The
     * four states are kept apart here because they mean four different things to the person reading: nothing started,
     * Windows refused the trace session, running but no frames from this program, and reading frames.
     *
     * <p>The retry button exists only for a refusal, and only on Windows, because that is the one state where pressing
     * something helps. It is the one place this app asks for privilege, and it asks by the person's hand.
     */
    private Card captureCard() {
        Card card = new Card(T.t("Frame capture")).withAccentBar();
        card.subtitle(T.t("Frame rate is measured by watching the program a game profile names, however it was started. This says what is being captured right now and why."));
        capture.getStyleClass().add("metric-note");
        capture.setWrapText(true);
        retryCapture.setVisible(false);
        retryCapture.setManaged(false);
        retryCapture.setOnAction(e -> {
            com.dsx.hwmon.FrameCapture fc = ctx.hwmon.frameCapture();
            if (fc == null) return;
            String why = fc.retryAsAdministrator();
            refreshCapture();
            if (!why.isEmpty()) capture.setText(why);
        });
        VBox box = new VBox(8, capture, retryCapture);
        card.setBody(box);
        return card;
    }

    private void refreshCapture() {
        com.dsx.hwmon.FrameCapture fc = ctx.hwmon.frameCapture();
        if (fc == null) {
            capture.setText(T.t("This build has no frame capture, so frame rate is not measured."));
            retryCapture.setVisible(false);
            retryCapture.setManaged(false);
            return;
        }
        capture.setText(fc.describe());
        boolean can = fc.canRetryAsAdministrator();
        retryCapture.setVisible(can);
        retryCapture.setManaged(can);
    }

    private Card overheadCard() {
        Card card = new Card(T.t("What monitoring costs")).withAccentBar();
        card.subtitle(T.t("Measured, not estimated: the sampler's own time per sample, the app's processor use and the memory it holds."));
        overhead.getStyleClass().add("metric-note");
        overhead.setWrapText(true);
        overlayCost.getStyleClass().add("metric-note");
        overlayCost.setWrapText(true);
        VBox box = new VBox(6, overhead, overlayCost);
        card.setBody(box);
        return card;
    }

    // ---- the overlay's own settings --------------------------------------------------------------------------

    /**
     * What the overlay draws and how often. The fields come from OverlayFields, which is also what the overlay itself
     * reads, so the page cannot offer a field the strip does not know. A choice that would leave the strip empty is
     * refused here rather than saved: an overlay with no lines is a window that shows nothing.
     */
    private Card overlayCard() {
        Card card = new Card(T.t("On-screen overlay")).withAccentBar();
        card.subtitle(T.t("What the overlay shows and how often it refreshes. A field with no source on this machine draws its reason instead of a zero."));
        VBox box = new VBox(10);

        javafx.scene.layout.FlowPane fields = new javafx.scene.layout.FlowPane(14, 6);
        for (com.dsx.hwmon.OverlayFields.Field f : com.dsx.hwmon.OverlayFields.ALL) {
            CheckBox cb = new CheckBox(T.t(f.label));
            cb.setSelected(ctx.overlay.chosenFields().stream().anyMatch(x -> x.id.equals(f.id)));
            cb.selectedProperty().addListener((o, was, is) -> {
                List<String> ids = new ArrayList<>();
                for (com.dsx.hwmon.OverlayFields.Field x : com.dsx.hwmon.OverlayFields.ALL) {
                    boolean on = x.id.equals(f.id) ? is
                            : ctx.overlay.chosenFields().stream().anyMatch(y -> y.id.equals(x.id));
                    if (on) ids.add(x.id);
                }
                if (ids.isEmpty()) {
                    cb.setSelected(true);
                    return;
                }
                ctx.overlay.setRows(ids);
                refreshOverlayCost();
            });
            fields.getChildren().add(cb);
        }
        box.getChildren().add(fields);

        javafx.scene.layout.HBox line = new javafx.scene.layout.HBox(10);
        line.setAlignment(Pos.CENTER_LEFT);
        javafx.scene.control.ComboBox<String> preset = new javafx.scene.control.ComboBox<>();
        preset.getItems().addAll(new ArrayList<>(com.dsx.hwmon.OverlayFields.PRESETS.keySet()));
        preset.setPromptText(T.t("Preset"));
        preset.setOnAction(e -> {
            String name = preset.getValue();
            if (name == null) return;
            List<String> ids = com.dsx.hwmon.OverlayFields.PRESETS.get(name);
            if (ids == null || ids.isEmpty()) return;
            ctx.overlay.setRows(new ArrayList<>(ids));
            for (javafx.scene.Node n : fields.getChildren()) {
                if (!(n instanceof CheckBox cb)) continue;
                cb.setSelected(ids.contains(idOf(cb)));
            }
            refreshOverlayCost();
        });
        javafx.scene.control.ComboBox<Integer> interval = new javafx.scene.control.ComboBox<>();
        interval.getItems().addAll(250, 500, 1000, 2000, 5000);
        interval.setValue(ctx.overlay.intervalMs());
        interval.valueProperty().addListener((o, was, is) -> {
            if (is != null) {
                ctx.overlay.setIntervalMs(is);
                refreshOverlayCost();
            }
        });
        line.getChildren().addAll(new Label(T.t("Preset")), preset, new Label(T.t("Refresh every")), interval, new Label(T.t("ms")));
        box.getChildren().add(line);

        card.setBody(box);
        return card;
    }

    /** The field a checkbox stands for, read back from the label it shows, so the preset can tick the right boxes. */
    private static String idOf(CheckBox cb) {
        for (com.dsx.hwmon.OverlayFields.Field f : com.dsx.hwmon.OverlayFields.ALL) {
            if (T.t(f.label).equals(cb.getText())) return f.id;
        }
        return "";
    }

    private void refreshOverlayCost() {
        overlayCost.setText(ctx.overlay.selfCost());
    }

    private static String readingState(Reading reading) {
        return reading.state == Reading.State.UNSUPPORTED ? T.t("NOT SUPPORTED") : T.t("Unavailable");
    }

    /**
     * A sample reaches the page through here, never straight into the labels. The monitor takes its samples on its own
     * daemon thread, so applying one directly threw IllegalStateException on every tick and the page kept its dashes
     * while the failure was logged as a warning - a page that looked normal and showed nothing.
     *
     * <p>A failure is not swallowed: the summary says the page could not draw the sample and names the reason, so the
     * screen stops claiming readings it does not have.
     */
    public static void deliver(java.util.function.Consumer<HardwareMonitor.Sample> target, HardwareMonitor.Sample s,
                        java.util.function.Consumer<Throwable> onFailure) {
        Runnable work = () -> {
            try {
                target.accept(s);
            } catch (Throwable e) {
                onFailure.accept(e);
            }
        };
        if (javafx.application.Platform.isFxApplicationThread()) work.run();
        else javafx.application.Platform.runLater(work);
    }

    private void sampleArrived(HardwareMonitor.Sample s) {
        deliver(this::apply, s, e -> {
            com.dsx.core.Log.warn("the hardware page could not draw a sample: " + com.dsx.core.Log.describe(e));
            summary.setText(T.fmt("This page could not draw the latest sample ({0}). The readings below are the last ones it managed to show.",
                    com.dsx.core.Log.describe(e)));
        });
    }

    // ---- one sample into the page ----------------------------------------------------------------------------

    private void apply(HardwareMonitor.Sample s) {
        int measured = 0, unsupported = 0, unavailable = 0;
        for (Reading r : s.readings) {
            if (r.measured) measured++;
            else if (r.state == Reading.State.UNSUPPORTED) unsupported++;
            else unavailable++;
        }
        summary.setText(T.fmt("{0} measured, {1} not supported on this machine, {2} not available right now.",
                measured, unsupported, unavailable));

        for (Reading r : s.readings) {
            Label v = values.get(r.metric);
            if (v != null) v.setText(r.measured ? r.display() : readingState(r));
            Sparkline g = graphs.get(r.metric);
            if (g != null && r.measured) g.push(r.value);
        }

        drawCores(s.readings, (Card) content.getChildren().get(3));
        drawTable(s.readings);
        drawSession();

        refreshOverlayCost();
        refreshCapture();
        HardwareMonitor.Overhead o = ctx.hwmon.overhead();
        String cpu = o.appCpuPercent < 0 ? T.t("not reported by this runtime") : String.format(Locale.ROOT, "%.1f%%", o.appCpuPercent);
        overhead.setText(T.fmt("Sampling every {0} ms costs about {1} ms of one core, which is {2} of the time between samples. The app is using {3} of the processor and {4} MB of memory. {5} of {6} sensor sources are answering.",
                o.intervalMs, String.format(Locale.ROOT, "%.1f", o.sampleMicros / 1000.0),
                String.format(Locale.ROOT, "%.2f%%", 100.0 * o.sampleMicros / (o.intervalMs * 1000.0)),
                cpu, Math.max(1, o.heapBytes / 1048576), o.activeProviderCount, o.providerCount));
    }

    private static String num(double v, String unit) {
        String shown = Math.abs(v - Math.rint(v)) < 0.05 ? String.valueOf((long) Math.rint(v))
                : String.format(Locale.ROOT, "%.1f", v);
        return unit == null || unit.isEmpty() ? shown : shown + " " + unit;
    }
}

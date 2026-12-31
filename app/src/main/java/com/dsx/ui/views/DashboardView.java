package com.dsx.ui.views;

import com.dsx.core.Log;
import com.dsx.i18n.T;
import com.dsx.core.Notifications;
import com.dsx.core.PlatformInfo;
import com.dsx.metrics.Snapshot;
import com.dsx.theme.Theme;
import com.dsx.ui.AppContext;
import com.dsx.ui.Shell;
import com.dsx.ui.View;
import com.dsx.ui.components.Card;
import com.dsx.ui.components.Sparkline;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Live control-centre. Every number here comes from the metrics sampler, never from a mock. */
public final class DashboardView implements View {
    private final AppContext ctx;
    private final Shell shell;
    private final ScrollPane root = new ScrollPane();
    private final VBox content = new VBox(14);
    private final FlowPane grid = new FlowPane(14, 14);

    private final Label cpuValue = new Label(T.t("--"));
    private final Label cpuNote = new Label(T.t(""));
    private final Label gpuValue = new Label(T.t("--"));
    private final Label gpuNote = new Label(T.t(""));
    private final Label ramValue = new Label(T.t("--"));
    private final Label ramNote = new Label(T.t(""));
    private final Label diskValue = new Label(T.t("--"));
    private final Label diskNote = new Label(T.t(""));
    private final Label netValue = new Label(T.t("--"));
    private final Label netNote = new Label(T.t(""));
    private final Map<String, Node> cards = new LinkedHashMap<>();

    /** A reading this machine does not have is not a card with a disclaimer in it: the card is not there. */
    private void hideCard(String key) {
        javafx.scene.Node n = cards.get(key);
        if (n != null) { n.setVisible(false); n.setManaged(false); }
    }

    private void showCard(String key) {
        javafx.scene.Node n = cards.get(key);
        if (n != null) { n.setVisible(true); n.setManaged(true); }
    }

    private final Label tempValue = new Label(T.t("--"));
    private final Label tempNote = new Label(T.t(""));
    private final Label healthValue = new Label(T.t("--"));
    private final Label healthNote = new Label(T.t(""));

    private final ProgressBar ramBar = new ProgressBar(0);
    private final ProgressBar diskBar = new ProgressBar(0);

    private final Sparkline cpuSpark = new Sparkline(60);
    private final Sparkline netSpark = new Sparkline(60);
    private final Sparkline ramSpark = new Sparkline(60);
    private final Sparkline diskSpark = new Sparkline(60);
    private final Sparkline tempSpark = new Sparkline(60);
    private final Label fanValue = new Label(T.t("--"));
    private final Label fanNote = new Label(T.t(""));
    private final Sparkline fanSpark = new Sparkline(60);
    private com.dsx.system.Sensors lastSensors;
    private long lastSensorsAt;
    private final Sparkline gpuSpark = new Sparkline(60);

    private final Sparkline chartCpu = new Sparkline(90);
    private final Sparkline chartRam = new Sparkline(90);
    private final Label chartCpuNow = new Label(T.t("--"));
    private final Label chartRamNow = new Label(T.t("--"));

    private final VBox activityBox = new VBox(6);
    private final VBox notesBox = new VBox(6);
    private final Label themeName = new Label(T.t("--"));
    private final HBox swatches = new HBox(6);

    private boolean built;

    public DashboardView(AppContext ctx, Shell shell) {
        this.ctx = ctx;
        this.shell = shell;
        root.setFitToWidth(true);
        root.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        content.setPadding(new Insets(18, 20, 26, 20));
        // The column fills the viewport (fitToWidth above), so its own minimum only needs to be its padding. Left at
        // its computed minimum it was 40 px wider than the viewport in Arabic and 32 in English, because the grid
        // inside it will not shrink; a ScrollPane places its content against the viewport's leading edge, so that
        // surplus ran off the right in English - clipped and invisible - and off the LEFT in Arabic, where the
        // dashboard's column is the leftmost thing in the window. Measured: at a 700-wide window the hero sat at
        // x=-5 in Arabic and x=249 in English, and the platform note at x=-350 on the reporting machine.
        content.setMinWidth(0);
        root.setContent(content);

        // The dashboard is the page the app opens on, it redraws a shadowed, many-card scene, and it is redrawn on
        // every sample. While the person is looking at it that is one redraw a second, which is what the page says it
        // does. While the window is not the focused one it is work nobody is watching, so the same counters are
        // redrawn at most every second-and-a-half and the whole page catches up the moment the window is focused
        // again. Measured on a machine with no GPU, where each redraw costs the render thread about half a second.
        root.sceneProperty().addListener((o, a, b) -> {
            if (b == null || b.getWindow() == null) return;
            b.getWindow().focusedProperty().addListener((o2, wasFocused, isFocused) -> {
                if (isFocused) { lastRender = 0L; render(ctx.metrics.latest()); }
            });
        });
        ctx.metrics.addListener(s -> {
            latest = s;
            if (renderPending) return;
            if (!focused() && System.nanoTime() - lastRender < QUIET_NANOS) return;
            renderPending = true;
            Platform.runLater(() -> {
                renderPending = false;
                lastRender = System.nanoTime();
                render(latest);
            });
        });
        ctx.notifications.onNote(n -> Platform.runLater(this::renderNotes));
        Log.onEntry(e -> Platform.runLater(this::renderActivity));
        ctx.themeEngine.addListener(t -> Platform.runLater(() -> {
            applyThemeColours(t);
            if (built) buildGrid();
            com.dsx.ui.SkinText.paint(content, ctx.appSkins.current(), ctx.appSkins.darkMode());
        }));
    }

    @Override public String id() { return "dashboard"; }
    @Override public String title() { return T.t("Dashboard"); }
    @Override public Node node() { return root; }

    @Override
    public void onShow() {
        if ("dashboard-cards".equals(com.dsx.core.BuildFlags.testProperty("dsx.dialog", ""))) {
            javafx.application.Platform.runLater(this::openCustomise);
        }
        if (!built) build();
        lastRender = 0L;
        render(ctx.metrics.latest());
        renderActivity();
        renderNotes();
        applyThemeColours(ctx.themeEngine.paint());
        com.dsx.ui.SkinText.paint(content, ctx.appSkins.current(), ctx.appSkins.darkMode());
    }

    @Override
    public void onLanguage() {
        // This page builds its labels once, so a language change has to throw them away and build them again.
        if (!built) return;
        content.getChildren().clear();
        built = false;
        build();
    }

    private void build() {
        built = true;
        content.getChildren().clear();

        HBox head = new HBox(12);
        VBox titles = new VBox(2);
        Label t = new Label(T.t("System dashboard"));
        t.getStyleClass().add("section-title");
        Label sub = new Label(T.fmt("Real counters sampled from this machine every {0}s", ctx.settings.getInt("metrics.intervalMs", 1000) / 1000.0));
        sub.getStyleClass().add("section-sub");
        titles.getChildren().addAll(t, sub);
        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);
        Button customise = new Button(T.t("Customise cards"));
        customise.getStyleClass().add("ghost-button");
        customise.setOnAction(e -> openCustomise());
        head.setAlignment(Pos.CENTER_LEFT);
        head.getChildren().addAll(titles, sp, customise);

        content.getChildren().addAll(head, buildHealthHero(), grid, buildChartCard(), buildBottomRow());
        buildGrid();
        renderActivity();
        renderNotes();
    }

    private Node buildHealthHero() {
        HBox hero = new HBox(18);
        hero.getStyleClass().add("hero");
        hero.setPadding(new Insets(16, 20, 16, 20));
        hero.setAlignment(Pos.CENTER_LEFT);

        VBox left = new VBox(2);
        Label cap = new Label(T.t("SYSTEM HEALTH"));
        cap.getStyleClass().add("card-title");
        healthValue.getStyleClass().add("metric-value");
        healthNote.getStyleClass().add("metric-note");
        healthNote.setWrapText(true);
        left.getChildren().addAll(cap, healthValue, healthNote);

        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);

        VBox right = new VBox(2);
        right.setAlignment(Pos.CENTER_RIGHT);
        Label osCap = new Label(T.t("PLATFORM"));
        osCap.getStyleClass().add("card-title");
        Label osVal = new Label(PlatformInfo.describe());
        osVal.getStyleClass().add("metric-small");
        Label osNote = new Label(PlatformInfo.WINDOWS ? T.t("Windows-specific features use the Win32 API path")
                : PlatformInfo.LINUX ? T.t("Linux desktop")
                : T.t("This platform has no desktop integration in this build"));
        osNote.getStyleClass().add("metric-note");
        right.getChildren().addAll(osCap, osVal, osNote);

        hero.getChildren().addAll(left, sp, right);
        return hero;
    }

    /** Sensor reads are cached for a few seconds: the driver files are cheap but not free. */
    private com.dsx.system.Sensors sensors() {
        long now = System.currentTimeMillis();
        if (lastSensors == null || now - lastSensorsAt > 3000) {
            lastSensors = com.dsx.system.Sensors.read();
            lastSensorsAt = now;
        }
        return lastSensors;
    }

    private Card metricCard(String title, Label value, Label note, Sparkline spark) {
        Card c = new Card(title).withAccentBar();
        c.setPrefWidth(368);
        c.setPrefHeight(178);
        value.getStyleClass().add("metric-value");
        note.getStyleClass().add("metric-note");
        note.setWrapText(true);
        note.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
        note.setTextOverrun(javafx.scene.control.OverrunStyle.CLIP);
        com.dsx.appskin.AppSkin skin = com.dsx.appskin.AppSkinEngine.activeSkin();
        VBox box = new VBox(6, new com.dsx.ui.components.MetricDisplay(
                skin == null ? com.dsx.appskin.AppSkin.MetricForm.BAR : skin.metricForm, value, spark), note);
        VBox.setVgrow(spark, Priority.ALWAYS);
        box.getChildren().add(spark);
        c.setBody(box);
        return c;
    }

    /** Sizes the metric cards to the width available, so no skin's typography can leave an empty column. */
    private void fitCards() {
        double w = grid.getWidth();
        if (w <= 0) return;
        com.dsx.appskin.AppSkin skin = com.dsx.appskin.AppSkinEngine.activeSkin();
        com.dsx.appskin.AppSkin.LayoutForm layout = skin == null ? null : skin.layoutForm;
        // No skin yet is not the same thing as a one-column skin. Before the first paint the skin engine has not
        // answered, and treating that moment as SINGLE_COLUMN put seven cards one per row - a page 560 px taller than
        // the one that appears a second later, so everything below the fold jumped up once the first sample landed.
        // Without an answer the width decides, which is what the skin does anyway.
        int cols = layout == null ? (w >= 1000 ? 3 : (w >= 700 ? 2 : 1)) : switch (layout) {
            case SINGLE_COLUMN -> 1;
            case TWO_COLUMN -> 2;
            case FLOATING_PANELS -> 3;
            case RAIL_TOP, BAR_BOTTOM -> w >= 1000 ? 3 : (w >= 700 ? 2 : 1);
        };
        if (w < 640) cols = 1;
        double cw = Math.floor((w - 14.0 * (cols - 1)) / cols);
        for (javafx.scene.Node n : grid.getChildren()) {
            if (n instanceof javafx.scene.layout.Region r) {
                r.setPrefWidth(cw);
                r.setMinWidth(Math.min(cw, 240));
            }
        }
    }

    private void buildGrid() {
        grid.getChildren().clear();
        Map<String, Node> cards = this.cards;
        cards.clear();
        cards.put("cpu", metricCard(T.t("CPU USAGE"), cpuValue, cpuNote, cpuSpark));
        cards.put("gpu", metricCard(T.t("GRAPHICS"), gpuValue, gpuNote, gpuSpark));
        cards.put("ram", metricCard(T.t("MEMORY"), ramValue, ramNote, ramSpark));
        cards.put("storage", metricCard(T.t("STORAGE"), diskValue, diskNote, diskSpark));
        cards.put("network", metricCard(T.t("NETWORK"), netValue, netNote, netSpark));
        cards.put("temp", metricCard(T.t("TEMPERATURE"), tempValue, tempNote, tempSpark));
        cards.put("fans", metricCard(T.t("FANS"), fanValue, fanNote, fanSpark));

        List<Object> order = ctx.settings.getList("ui.dashboardOrder");
        List<Object> hidden = ctx.settings.getList("ui.dashboardHidden");
        List<String> keys = new ArrayList<>();
        for (Object o : order) if (cards.containsKey(String.valueOf(o))) keys.add(String.valueOf(o));
        for (String k : cards.keySet()) if (!keys.contains(k)) keys.add(k);
        for (String k : keys) {
            if (hidden.contains(k)) continue;
            grid.getChildren().add(cards.get(k));
        }
        // The three cards a machine may not have start hidden and are revealed by the first sample that reports the
        // reading. Built visible, the page was taller at first paint than it settled to, and everything below the fold
        // jumped up when the sample landed: at 1024x720 the page measured 1352 and then 984. A machine without a GPU
        // name, a temperature sensor and fans - the one this was measured on - now keeps one height from first paint.
        hideCard("gpu");
        hideCard("temp");
        hideCard("fans");
        // the cards fill the width they are given: three across when there is room, two when there is not.
        // A fixed card width left a bare gutter on the right as soon as a skin's typography widened the rail.
        grid.widthProperty().addListener((o, a, b) -> fitCards());
        fitCards();

        Theme t = ctx.themeEngine.paint();
        cpuSpark.setLineColor(Color.web(t.accent));
        ramSpark.setLineColor(Color.web(t.accent2));
        diskSpark.setLineColor(Color.web(t.warn));
        netSpark.setLineColor(Color.web(t.success));
        tempSpark.setLineColor(Color.web(t.danger));
        fanSpark.setLineColor(Color.web(t.accent));
        gpuSpark.setLineColor(Color.web(t.accent2));
        chartCpu.setLineColor(Color.web(t.accent));
        chartRam.setLineColor(Color.web(t.accent2));
    }

    private Card buildChartCard() {
        Card c = new Card(T.t("PERFORMANCE, LAST 90 SECONDS")).withAccentBar();
        chartCpuNow.getStyleClass().add("metric-small");
        chartRamNow.getStyleClass().add("metric-small");
        Label cpuLab = new Label(T.t("CPU"));
        cpuLab.getStyleClass().add("card-subtitle");
        Label ramLab = new Label(T.t("Memory"));
        ramLab.getStyleClass().add("card-subtitle");
        HBox legend = new HBox(8, cpuLab, chartCpuNow, new Label(T.t("   ")), ramLab, chartRamNow);
        legend.setAlignment(Pos.CENTER_LEFT);
        c.headerRight(legend);

        VBox body = new VBox(4, chartCpu, chartRam);
        body.setPrefHeight(132);
        chartCpu.setPrefHeight(62);
        chartRam.setPrefHeight(62);
        c.setBody(body);
        return c;
    }

    private Node buildBottomRow() {
        HBox row = new HBox(14);

        Card theme = new Card(T.t("ACTIVE THEME")).withAccentBar();
        themeName.getStyleClass().add("metric-small");
        Button change = new Button(T.t("Open theme engine"));
        change.getStyleClass().add("ghost-button");
        change.setOnAction(e -> shell.show("themes"));
        VBox tb = new VBox(8, themeName, swatches, change);
        theme.setBody(tb);
        theme.setPrefWidth(330);

        Card activity = new Card(T.t("RECENT ACTIVITY")).withAccentBar();
        activityBox.setFillWidth(true);
        activity.setBody(activityBox);
        HBox.setHgrow(activity, Priority.ALWAYS);

        Card notes = new Card(T.t("NOTIFICATIONS")).withAccentBar();
        Button clear = new Button(T.t("Mark read"));
        clear.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        clear.getStyleClass().add("ghost-button");
        clear.setOnAction(e -> { ctx.notifications.markAllRead(); renderNotes(); });
        notes.headerRight(clear);
        notesBox.setFillWidth(true);
        notes.setBody(notesBox);
        notes.setPrefWidth(380);

        row.getChildren().addAll(theme, activity, notes);
        return row;
    }

    private void openCustomise() {
        Dialog<Void> d = new Dialog<>();
        d.setTitle(T.t("Dashboard cards"));
        d.initOwner(shell.stage());
        VBox box = new VBox(10);
        box.setPadding(new Insets(16));
        Label hint = new Label(T.t("Choose which cards appear on the dashboard."));
        hint.getStyleClass().add("section-sub");
        box.getChildren().add(hint);
        String[][] all = {{"cpu", "CPU usage"}, {"gpu", "Graphics"}, {"ram", "Memory"}, {"storage", "Storage"},
                {"network", "Network"}, {"temp", "Temperature"}};
        List<Object> hidden = new ArrayList<>(ctx.settings.getList("ui.dashboardHidden"));
        for (String[] pair : all) {
            CheckBox cb = new CheckBox(pair[1]);
            cb.setSelected(!hidden.contains(pair[0]));
            cb.setOnAction(e -> {
                List<Object> h = new ArrayList<>(ctx.settings.getList("ui.dashboardHidden"));
                if (cb.isSelected()) h.remove(pair[0]);
                else if (!h.contains(pair[0])) h.add(pair[0]);
                ctx.settings.set("ui.dashboardHidden", h);
                ctx.settings.save();
                buildGrid();
            });
            box.getChildren().add(cb);
        }
        d.getDialogPane().setContent(box);
        d.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        if (root.getScene() != null) d.getDialogPane().getStylesheets().addAll(root.getScene().getStylesheets());
        d.showAndWait();
    }

    /** The newest sample, so a redraw draws what is true now rather than what was true when it was queued. */
    private Snapshot latest;
    private boolean renderPending;
    private long lastRender;
    /** Redraws while the window is not the focused one are held to this, and a focus brings the page up to date. */
    private static final long QUIET_NANOS = 1_500_000_000L;

    /** True when this page is showing in a window that has the focus. */
    private boolean focused() {
        Node n = node();
        if (n == null || n.getScene() == null || n.getScene().getWindow() == null) return false;
        javafx.stage.Window w = n.getScene().getWindow();
        return w.isShowing() && w.isFocused();
    }

    private void render(Snapshot s) {
        if (s == null || !built) return;
        cpuValue.setText(fmt1(s.cpuLoad) + "%");
        cpuNote.setText(s.cores == 1
                ? T.fmt("{0} / {1} thread", shorten(s.cpuName, 34), s.cores)
                : T.fmt("{0} / {1} threads", shorten(s.cpuName, 34), s.cores));
        cpuSpark.push(s.cpuLoad);
        chartCpu.push(s.cpuLoad);
        chartCpuNow.setText(fmt1(s.cpuLoad) + "%");

        if (s.gpuName == null) {
            hideCard("gpu");
            gpuSpark.push(0);
        } else {
            showCard("gpu");
            boolean hasLoad = s.gpuLoadPct >= 0;
            gpuValue.setText(hasLoad ? Math.round(s.gpuLoadPct) + "%" : shorten(s.gpuName, 22));
            gpuValue.setStyle("-fx-font-size:15px;");
            StringBuilder note = new StringBuilder();
            if (hasLoad) note.append(shorten(s.gpuName, 30));
            if (s.gpuVram > 0) {
                if (note.length() > 0) note.append(" - ");
                note.append(s.gpuVram / (1024 * 1024)).append(" MB");
            }
            gpuNote.setText(note.toString());
            gpuSpark.push(hasLoad ? s.gpuLoadPct : 0);
        }

        ramValue.setText(T.fmt("{0} / {1} GB", gb(s.ramUsed()), gb(s.ramTotal)));
        ramNote.setText(T.fmt("{0}% used, {1} GB free", fmt1(s.ramUsedPct()), gb(s.ramAvailable)));
        ramSpark.push(s.ramUsedPct());
        chartRam.push(s.ramUsedPct());
        chartRamNow.setText(fmt1(s.ramUsedPct()) + "%");
        ramBar.setProgress(s.ramUsedPct() / 100.0);

        diskValue.setText(T.fmt("{0} / {1} GB", gb(s.diskUsed()), gb(s.diskTotal)));
        diskNote.setText(T.fmt("{0}% used on {1}", fmt1(s.diskUsedPct()), s.diskLabel));
        diskSpark.push(s.diskUsedPct());
        diskBar.setProgress(s.diskUsedPct() / 100.0);

        netValue.setText(T.fmt("{0} down", rate(s.netRxPerSec)));
        netNote.setText(T.fmt("{0} up - {1} GB received in total", rate(s.netTxPerSec), gb(s.netRxTotal)));
        netSpark.push(Math.min(100, s.netRxPerSec / (1024.0 * 1024.0) * 4));

        if (s.cpuTemp == null) {
            hideCard("temp");
            tempSpark.push(0);
        } else {
            showCard("temp");
            tempValue.setText(fmt1(s.cpuTemp) + " C");
            tempValue.setStyle("");
            tempNote.setText(T.t("CPU package temperature from the system sensor"));
            tempSpark.push(Math.min(100, s.cpuTemp));
        }

        com.dsx.system.Sensors sn = sensors();
        java.util.List<com.dsx.system.Sensors.Reading> fans = sn.of("fan");
        if (fans.isEmpty()) {
            hideCard("fans");
            fanSpark.push(0);
        } else {
            showCard("fans");
            StringBuilder b = new StringBuilder();
            for (com.dsx.system.Sensors.Reading r : fans) {
                if (b.length() > 0) b.append("  ");
                b.append(r.chip).append(" ").append(r.label).append(" ").append(Math.round(r.value)).append(" RPM");
            }
            fanValue.setText(Math.round(fans.get(0).value) + " RPM");
            fanValue.setStyle("");
            fanNote.setText(b.toString());
            fanSpark.push(Math.min(100, fans.get(0).value / 30.0));
        }

        double load = s.cpuLoad;
        String health;
        String detail;
        if (load > 85 || s.ramUsedPct() > 90 || s.diskUsedPct() > 95) {
            health = T.t("Under pressure");
            detail = T.t("One or more resources are close to their limit right now.");
        } else if (load > 55 || s.ramUsedPct() > 75 || s.diskUsedPct() > 85) {
            // "Busy" on a dashboard reads as trouble before anyone reads the sentence under it. The state is a
            // machine doing its job with headroom left, so it says that.
            health = T.t("Working");
            detail = T.t("The machine is working and nothing is close to its limit.");
        } else {
            health = T.t("Healthy");
            detail = T.t("CPU, memory and storage all have headroom.");
        }
        healthValue.setText(health);
        healthNote.setText(T.fmt("{0}  Uptime {1}, {2} processes running.", detail, uptime(s.uptimeSec), s.processCount));
    }

    private void renderActivity() {
        if (!built) return;
        activityBox.getChildren().clear();
        List<Log.Entry> entries = Log.recent(40);
        int shown = 0;
        for (int i = entries.size() - 1; i >= 0 && shown < 7; i--) {
            Log.Entry e = entries.get(i);
            if (!e.message.startsWith(Log.USER_PREFIX)) continue;
            shown++;
            String text = e.message.substring(Log.USER_PREFIX.length());
            HBox row = new HBox(8);
            Label time = new Label(e.timeText());
            time.getStyleClass().add("metric-note");
            time.setMinWidth(58);
            Label msg = new Label(shorten(text, 90));
            msg.getStyleClass().add("metric-note");
            if (e.level == Log.Level.ERROR || e.level == Log.Level.CRASH) msg.setStyle("-fx-text-fill: -dsx-danger;");
            row.getChildren().addAll(time, msg);
            activityBox.getChildren().add(row);
        }
        if (activityBox.getChildren().isEmpty()) activityBox.getChildren().add(new Label(T.t("No activity yet.")));
    }

    private void renderNotes() {
        if (!built) return;
        notesBox.getChildren().clear();
        List<Notifications.Note> list = ctx.notifications.recent(4);
        for (Notifications.Note n : list) {
            VBox b = new VBox(1);
            Label title = new Label(n.title());
            title.getStyleClass().add("metric-small");
            title.setStyle("-fx-font-size:12px;");
            Label text = new Label(shorten(n.text(), 100));
            text.getStyleClass().add("metric-note");
            text.setWrapText(true);
            b.getChildren().addAll(title, text);
            notesBox.getChildren().add(b);
        }
        if (list.isEmpty()) {
            Label l = new Label(T.t("Nothing to report."));
            l.getStyleClass().add("metric-note");
            notesBox.getChildren().add(l);
        }
    }

    private void applyThemeColours(Theme t) {
        themeName.setText(t.name);
        swatches.getChildren().clear();
        if (com.dsx.ui.components.ThemePreview.CHIPS) {
            for (String hex : new String[]{t.bg, t.surface, t.accent, t.accent2, t.text}) {
                Region r = new Region();
                r.getStyleClass().add("swatch");
                r.setPrefSize(26, 18);
                r.setStyle("-fx-background-color: " + hex + ";");
                swatches.getChildren().add(r);
            }
        } else {
            // the active theme shows itself as a rendered sample, the same way the theme cards do
            swatches.getChildren().add(new com.dsx.ui.components.ThemePreview(t, 286, 104));
        }
        if (built) buildGrid();
    }

    private static String fmt1(double d) { return String.format(Locale.ROOT, "%.1f", d); }

    private static String gb(long bytes) { return String.format(Locale.ROOT, "%.1f", bytes / (1024.0 * 1024 * 1024)); }

    private static String rate(double bps) {
        if (bps < 1024) return String.format(Locale.ROOT, "%.0f B/s", bps);
        if (bps < 1024 * 1024) return String.format(Locale.ROOT, "%.0f KB/s", bps / 1024);
        return String.format(Locale.ROOT, "%.1f MB/s", bps / (1024 * 1024));
    }

    private static String uptime(long sec) {
        long d = sec / 86400, h = (sec % 86400) / 3600, m = (sec % 3600) / 60;
        // The units are rows, not letters glued on: "14m" put a Latin m inside an Arabic sentence, and a unit is a
        // word in the reader's language like any other.
        if (d > 0) return T.fmt("{0}d {1}h", d, h);
        if (h > 0) return T.fmt("{0}h {1}m", h, m);
        return T.fmt("{0}m", m);
    }

    private static String shorten(String s, int n) {
        if (s == null) return "";
        return s.length() <= n ? s : s.substring(0, n - 1) + "\u2026";
    }
}

package com.dsx.ui.views;

import com.dsx.i18n.T;

import com.dsx.core.Log;
import com.dsx.core.PlatformInfo;
import com.dsx.gaming.GameDetector;
import com.dsx.gaming.GameLibrary;
import com.dsx.gaming.GamingMode;
import com.dsx.metrics.Snapshot;
import com.dsx.ui.AppContext;
import com.dsx.ui.Shell;
import com.dsx.ui.View;
import com.dsx.ui.components.Card;
import com.dsx.ui.components.Sparkline;
import javafx.animation.KeyFrame;
import javafx.application.Platform;
import javafx.animation.Timeline;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.FileChooser;
import javafx.util.Duration;

import java.io.File;
import java.util.Map;

import java.util.ArrayList;
import java.util.List;

/** Gaming mode: honest detection, a manual switch, per-game profiles and safe app closing. */
public final class GamingView implements View {
    private final AppContext ctx;
    private final Shell shell;
    private final ScrollPane root = new ScrollPane();
    private final VBox content = new VBox(14);
    private final Label detectionLabel = new Label(T.t("-"));
    private final Label modeLabel = new Label(T.t("Off"));
    private final VBox appList = new VBox(6);
    private final VBox whitelistBox = new VBox(4);
    private Timeline poll;
    private boolean built;
    private final GameLibrary library;
    private final VBox libraryRows = new VBox(8);
    private final VBox monitorBox = new VBox(6);
    private volatile boolean monitorLive;
    private final Label monCpu = new Label(T.t("-"));
    private final Label monRam = new Label(T.t("-"));
    private final Label monNet = new Label(T.t("-"));
    private final Label monTemp = new Label(T.t("-"));
    private final Label monGpu = new Label(T.t("-"));
    private final Label monFps = new Label(T.t("-"));
    private final com.dsx.sensors.SensorHub sensors = com.dsx.sensors.SensorHub.standard();
    private final VBox sensorBox = new VBox(6);
    private final VBox sourceBox = new VBox(4);
    private final Label monGame = new Label(T.t("-"));
    /** Refreshes the frame-rate card from the page's own poll, so its state line cannot go stale. */
    private Runnable frameRefresh;
    /** Refreshes the graphics-card rows from the same poll. */
    private Runnable gpuRefresh;

    // the centre at the top of the page: five tiles fed by the same readings as the cards below
    private final Label gcCpu = new Label(T.t("-"));
    private final Label gcRam = new Label(T.t("-"));
    private final Label gcGpu = new Label(T.t("-"));
    private final Label gcTemp = new Label(T.t("-"));
    private final Label gcFps = new Label(T.t("-"));
    private final Label gcCpuNote = new Label();
    private final Label gcRamNote = new Label();
    private final Label gcGpuNote = new Label();
    private final Label gcTempNote = new Label();
    private final Label gcFpsNote = new Label();
    private final Sparkline spCpu = new Sparkline(60);
    private final Sparkline spRam = new Sparkline(60);
    private final Sparkline spGpu = new Sparkline(60);
    private final Sparkline spTemp = new Sparkline(60);
    private final Sparkline spFps = new Sparkline(60);
    private final VBox gcGames = new VBox(10);

    public GamingView(AppContext ctx, Shell shell) {
        this.ctx = ctx;
        this.shell = shell;
        this.library = new GameLibrary(ctx.settings);
        // Gaming mode is where the capture belongs: when a game starts and the switch is on, the frame rate is measured
        // for that game without anyone pressing anything. Registered once here, not on every page build.
        ctx.gaming.onGameStart(name -> {
            if (!ctx.settings.getBool("gaming.fps.capture", false)) return;
            com.dsx.sensors.PresentMonProvider pm = sensors.presentMon();
            if (pm == null || !pm.available()) return;
            String proc = name == null ? "" : name.trim();
            if (proc.isBlank()) proc = ctx.settings.getString("gaming.fps.process", "");
            if (proc.isBlank()) return;
            pm.start(proc);
        });
        root.setFitToWidth(true);
        content.setPadding(new Insets(18, 20, 26, 20));
        root.setContent(content);
    }

    @Override public String id() { return "gaming"; }
    @Override public String title() { return "Gaming Center"; }
    @Override public Node node() { return root; }

    @Override
    public void onShow() {
        if (!built) build();
        poll = new Timeline(new KeyFrame(Duration.seconds(4), e -> { refreshDetection(); refreshSensors(); if (frameRefresh != null) frameRefresh.run(); if (gpuRefresh != null) gpuRefresh.run(); }));
        poll.setCycleCount(Timeline.INDEFINITE);
        poll.play();
        monitorLive = true;
        refreshSensors();
        refreshDetection();
        refreshWhitelist();
        refreshMode();
        refreshLibrary();
        refreshRestore();
    }

    @Override
    public void onHide() {
        monitorLive = false;
        if (poll != null) { poll.stop(); poll = null; }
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
        content.getChildren().addAll(statusCard(), liveTiles(), frameRateCard(), gpuCard(), fanLimitsCard(), afterburnerCard(), gamesCard(), libraryCard(), monitorCard(), sensorsCard(), overlayCard(), windowsCard(), aggressiveCard(), restoreCard(), profileCard(), appsCard(), limitsCard());
        fillGames();
    }

    private Card statusCard() {
        Card c = new Card(T.t("GAMING CENTER")).withAccentBar();
        c.subtitle(T.t("Detects a fullscreen game where the operating system allows it, applies your profile, and restores everything when it ends."));
        modeLabel.getStyleClass().add("metric-value");
        modeLabel.setStyle("-fx-font-size: 24px;");
        detectionLabel.getStyleClass().add("metric-note");
        detectionLabel.setWrapText(true);

        ToggleButton manual = new ToggleButton(T.t("Activate gaming mode"));
        manual.getStyleClass().add("primary-button");
        manual.setOnAction(e -> {
            if (ctx.gaming.active()) ctx.gaming.deactivate("turned off manually");
            else ctx.gaming.activate("activated manually", "");
            refreshMode();
            manual.setSelected(ctx.gaming.active());
        });

        // A control the person reads at a glance carries a short label; how often it checks is a note beside it, not
        // part of the label. The full sentence in the label was drawn clipped, and a clipped label is unreadable.
        CheckBox auto = new CheckBox(T.t("Detect automatically"));
        auto.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        auto.setSelected(ctx.settings.getBool("gaming.autoDetect", false));
        auto.setOnAction(e -> {
            ctx.settings.set("gaming.autoDetect", auto.isSelected());
            ctx.settings.save();
            ctx.notifications.info("Automatic detection " + (auto.isSelected() ? "on" : "off"),
                    auto.isSelected() ? "A fullscreen game starts gaming mode." : "Gaming mode is manual only.");
        });

        Label cap = new Label(T.fmt("Detection support: {0} - {1}",
                T.t(PlatformInfo.label(PlatformInfo.capability("fullscreen.detect"))),
                PlatformInfo.note("fullscreen.detect")));
        cap.getStyleClass().add("metric-note");
        cap.setWrapText(true);

        Button refresh = new Button(T.t("Check now"));
        refresh.getStyleClass().add("ghost-button");
        refresh.setOnAction(e -> refreshDetection());

        VBox left = new VBox(6, modeLabel, detectionLabel);
        HBox.setHgrow(left, Priority.ALWAYS);
        Label autoNote = new Label(T.t("Checks every 4 seconds while this page is open."));
        autoNote.getStyleClass().add("metric-note");
        autoNote.setWrapText(true);
        VBox right = new VBox(8, manual, refresh, auto, autoNote);
        right.setAlignment(Pos.TOP_RIGHT);
        HBox top = new HBox(18, left, right);
        top.setAlignment(Pos.TOP_LEFT);
        c.setBody(new VBox(10, top, cap));
        return c;
    }

    /**
     * Frame rate from PresentMon, Intel's MIT-licensed capture tool. It traces presentation through the operating
     * system, so the game is not touched: no injection and no hooking, which is what makes it safe next to anti-cheat.
     *
     * <p>Off by default. It is a second process reading a trace session, and nothing here pretends that is free: the
     * card says what it is doing in the four states PresentMon can be in, and never reports a zero for a frame rate it
     * could not read.
     */
    private Card frameRateCard() {
        Card c = new Card(T.t("FRAME RATE")).withAccentBar();
        com.dsx.sensors.PresentMonProvider pm = sensors.presentMon();
        Label note = new Label(T.t("PresentMon is Intel's MIT-licensed capture tool. It traces presentation through the "
                + "operating system, so the game is not touched: no injection, no hooking. It is off by default."));
        note.getStyleClass().add("metric-note");
        note.setWrapText(true);

        CheckBox on = new CheckBox(T.t("Measure frame rate while a game runs"));
        on.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        on.setSelected(ctx.settings.getBool("gaming.fps.capture", false));
        boolean present = pm != null && pm.available();
        on.setDisable(!present);
        on.setOnAction(e -> {
            ctx.settings.set("gaming.fps.capture", on.isSelected());
            ctx.settings.save();
        });

        TextField game = new TextField(ctx.settings.getString("gaming.fps.process", ""));
        game.setPromptText(T.t("Game process name, for example game"));
        game.setPrefWidth(220);
        game.setDisable(!present);
        game.textProperty().addListener((o, was, now) -> {
            ctx.settings.set("gaming.fps.process", now == null ? "" : now.trim());
            ctx.settings.save();
        });

        Label state = new Label("");
        state.getStyleClass().add("metric-note");
        state.setWrapText(true);
        Label live = new Label(T.t("-"));
        live.getStyleClass().add("metric-value");

        Runnable refresh = () -> {
            if (pm == null) {
                state.setText(T.t("This build carries no PresentMon provider."));
                live.setText(T.t("-"));
                return;
            }
            if (!pm.available()) {
                state.setText(pm.unavailableReason());
                live.setText(T.t("-"));
                return;
            }
            state.setText(pm.stateSentence());
            com.dsx.sensors.Reading fps = sensors.get("fps.current");
            com.dsx.sensors.Reading frame = sensors.get("frametime.average");
            com.dsx.sensors.Reading low = sensors.get("fps.low1");
            if (fps != null && fps.measured) {
                // Built from strings the tables already carry, so the line is translated in every language rather
                // than being one new composite sentence that falls back to English everywhere.
                live.setText(T.fmt("{0} fps", String.format(java.util.Locale.ROOT, "%.0f", fps.value))
                        + "   ·   " + T.fmt("{0} ms", frame != null && frame.measured
                                ? String.format(java.util.Locale.ROOT, "%.1f", frame.value) : "-")
                        + "   ·   " + T.t("1% low") + " "
                        + (low != null && low.measured ? String.format(java.util.Locale.ROOT, "%.0f", low.value) : "-")
                        + " fps");
            } else {
                live.setText(T.t("-"));
            }
        };

        Button start = new Button(T.t("Measure now"));
        start.getStyleClass().add("primary-button");
        start.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        start.setDisable(!present);
        start.setOnAction(e -> {
            if (pm == null) return;
            String name = game.getText() == null ? "" : game.getText().trim();
            String problem = pm.start(name);
            refresh.run();
            if (!problem.isEmpty()) {
                // A refused trace session is the one case that asks for privilege, and the person is the one who asks:
                // nothing here elevates on its own.
                ctx.notifications.warn(T.t("The frame capture could not start"), problem);
            }
        });

        Button stop = new Button(T.t("Stop measuring"));
        stop.getStyleClass().add("ghost-button");
        stop.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        stop.setDisable(!present);
        stop.setOnAction(e -> {
            if (pm == null) return;
            pm.stop();
            refresh.run();
        });

        javafx.scene.layout.HBox controls = new javafx.scene.layout.HBox(10, on, game, start, stop);
        controls.setAlignment(Pos.CENTER_LEFT);
        javafx.scene.layout.VBox body = new javafx.scene.layout.VBox(8, note, controls, live, state);
        c.setBody(body);
        refresh.run();
        frameRefresh = refresh;
        return c;
    }

    /**
     * MSI Afterburner and RivaTuner, as they are on this machine.
     *
     * <p>Neither is bundled and neither is started from here: Guru3D's own download page says only Guru3D and MSI may
     * distribute MSI Afterburner, so a package that carried it would be redistributing software it has no right to.
     * What this does is read the files Afterburner wrote - its profile, the overclock that profile carries, and the
     * switches that decide whether its overlay draws - and say where to get it when it is not here.
     */
    /**
     * The graphics card, read live from the vendor's own driver interface: NVML where the NVIDIA driver installs it,
     * the hardware monitor elsewhere. Every row is either a measured value or the reason there is none - a card that
     * cannot report its fan speed says so instead of showing a zero that looks like a stopped fan.
     *
     * <p>This stage only reads. Nothing here changes a clock, a fan or a limit.
     */
    private Card gpuCard() {
        Card c = new Card(T.t("GRAPHICS CARD")).withAccentBar();
        Label note = new Label(T.t("Read from the card's own driver interface: NVML where the NVIDIA driver installs it, "
                + "and the hardware monitor otherwise. This stage only reads; nothing here overclocks anything."));
        note.getStyleClass().add("metric-note");
        note.setWrapText(true);

        String[] ids = {"gpu.name", "gpu.load", "gpu.clock", "gpu.mem.clock", "gpu.temp", "gpu.power",
                "gpu.fan", "gpu.fan.rpm", "gpu.mem.used", "gpu.mem.total"};
        VBox rows = new VBox(3);
        rows.getStyleClass().add("metric-note");
        Label source = new Label("");
        source.getStyleClass().add("metric-note");
        source.setWrapText(true);
        Runnable fill = () -> {
            rows.getChildren().clear();
            java.util.LinkedHashSet<String> answered = new java.util.LinkedHashSet<>();
            // A label is used once. Two metrics that measure the same thing in different units (the fan's percentage
            // and its revolutions) used to print the same words twice, so the card showed what looked like a
            // duplicated line and a reader could not tell the two apart.
            java.util.HashSet<String> usedLabels = new java.util.HashSet<>();
            for (String id : ids) {
                com.dsx.sensors.Reading r = sensors.get(id);
                String label = id;
                String unit = "";
                for (com.dsx.sensors.Metric m : com.dsx.sensors.Metric.catalogue())
                    if (m.id.equals(id)) { label = m.label; unit = m.unit; break; }
                if (!usedLabels.add(label)) label = unit.isBlank() ? label + " (2)" : label + " (" + unit + ")";
                Label row = new Label(line(T.t(label), r));
                row.setWrapText(true);
                row.getStyleClass().add("metric-note");
                rows.getChildren().add(row);
                if (r != null && r.measured && r.source != null && !r.source.isBlank()) answered.add(r.source.trim());
            }
            // Which interface actually answered, named: a person reading a number should be able to see where it came
            // from, and a card that answered through none of them says that instead of leaving it to be guessed.
            source.setText(answered.isEmpty()
                    ? T.t("No graphics interface answered on this machine.")
                    : T.t("Read from") + ": " + String.join(", ", answered));
        };
        fill.run();
        gpuRefresh = fill;
        c.setBody(new VBox(8, note, source, rows));
        return c;
    }

    /**
     * The fan and the power limit: the two things a card lets a program set through its own driver, and nothing else.
     *
     * <p>Every write is bounded by the driver's own constraints, which are read first. A change runs on probation the
     * same way the taskbar switches and the wallpaper do: applied, ten seconds to keep it, and if it is not kept the
     * driver's own values go back by themselves. The marker is written before the change, so a session that dies in the
     * middle of the countdown puts them back on the next start rather than leaving an unstable setting behind.
     */
    private Card fanLimitsCard() {
        Card c = new Card(T.t("FAN AND POWER LIMIT")).withAccentBar();
        com.dsx.gaming.GpuControl.Limits l = com.dsx.gaming.GpuControl.limits();
        Label note = new Label(T.t("Set through the card's own driver, inside the range the driver itself states. A change "
                + "is kept only if you keep it: ten seconds later the driver's own values go back."));
        note.getStyleClass().add("metric-note");
        note.setWrapText(true);

        VBox rows = new VBox(3);
        rows.getStyleClass().add("metric-note");
        java.util.function.Supplier<String> readback = () -> {
            com.dsx.gaming.GpuControl.Limits now = com.dsx.gaming.GpuControl.limits();
            if (!now.available) return now.reason;
            StringBuilder b = new StringBuilder();
            b.append(T.t("Power limit")).append(": ")
                    .append(now.hasPower ? String.format(java.util.Locale.ROOT, "%.0f W", now.currentWatts) : T.t("-"))
                    .append("   ·   ").append(T.t("Allowed")).append(": ")
                    .append(now.hasPower ? String.format(java.util.Locale.ROOT, "%.0f - %.0f W", now.minWatts, now.maxWatts) : T.t("-"))
                    .append("\n").append(T.t("Fan")).append(": ")
                    .append(now.hasFan ? now.fanPercent + "%" : T.t("-"))
                    .append("   ·   ").append(now.fanManual ? T.t("set by a program") : T.t("the driver's own curve"))
                    .append("\n").append(T.t("Thermal limits")).append(": ")
                    .append(now.slowdownC > 0 ? T.t("slows at {0} C").replace("{0}", String.valueOf(now.slowdownC)) : T.t("-"))
                    .append("   ·   ")
                    .append(now.shutdownC > 0 ? T.t("shuts down at {0} C").replace("{0}", String.valueOf(now.shutdownC)) : T.t("-"))
                    .append("\n").append(T.t("Clocks")).append(": ")
                    .append(now.lockedGraphicsMax > 0 || now.lockedMemoryMax > 0
                            ? T.t("held at {0} / {1} MHz").replace("{0}", String.valueOf(now.lockedGraphicsMax))
                                    .replace("{1}", String.valueOf(now.lockedMemoryMax))
                            : T.t("the driver's own"));
            return b.toString();
        };
        Label state = new Label(readback.get());
        state.setWrapText(true);
        state.getStyleClass().add("metric-note");

        javafx.scene.control.Spinner<Integer> watts = new javafx.scene.control.Spinner<>(
                (int) Math.round(l.minWatts), (int) Math.round(Math.max(l.minWatts, l.maxWatts)),
                (int) Math.round(l.hasPower && l.currentWatts > 0 ? l.currentWatts : Math.max(l.minWatts, l.defaultWatts)));
        watts.setEditable(true);
        watts.setPrefWidth(110);
        javafx.scene.control.Spinner<Integer> fan = new javafx.scene.control.Spinner<>(0, 100, Math.max(0, l.fanPercent));
        fan.setEditable(true);
        fan.setPrefWidth(90);
        javafx.scene.control.Spinner<Integer> gfx = new javafx.scene.control.Spinner<>(0,
                Math.max(100, l.maxGraphicsMhz > 0 ? l.maxGraphicsMhz : 4000), 0);
        gfx.setEditable(true);
        gfx.setPrefWidth(100);
        javafx.scene.control.Spinner<Integer> mem = new javafx.scene.control.Spinner<>(0,
                Math.max(100, l.maxMemoryMhz > 0 ? l.maxMemoryMhz : 12000), 0);
        mem.setEditable(true);
        mem.setPrefWidth(100);
        gfx.setDisable(!l.available);
        mem.setDisable(!l.available);
        Label wattLabel = new Label(T.t("Power limit (W)"));
        Label fanLabel = new Label(T.t("Fan (%)"));
        Label gfxLabel = new Label(T.t("Graphics clock (MHz)"));
        Label memLabel = new Label(T.t("Memory clock (MHz)"));
        for (Label lab : new Label[]{wattLabel, fanLabel, gfxLabel, memLabel}) lab.getStyleClass().add("metric-note");
        watts.setDisable(!l.available || !l.hasPower);
        fan.setDisable(!l.available || !l.hasFan);

        Label report = new Label("");
        report.setWrapText(true);
        report.getStyleClass().add("metric-note");
        report.setVisible(false);
        report.setManaged(false);
        java.util.function.Consumer<String> say = text -> {
            report.setText(text);
            boolean has = text != null && !text.isBlank();
            report.setVisible(has);
            report.setManaged(has);
        };

        Label countdown = new Label("");
        countdown.getStyleClass().add("picker-value");
        Button keep = new Button(T.t("Keep it"));
        keep.getStyleClass().add("ghost-button");
        HBox keepBar = new HBox(12, countdown, keep);
        keepBar.setAlignment(Pos.CENTER_LEFT);
        keepBar.setVisible(false);
        keepBar.setManaged(false);
        final int[] left = {0};
        final Timeline[] tick = new Timeline[1];
        Runnable stopCountdown = () -> {
            if (tick[0] != null) tick[0].stop();
            keepBar.setVisible(false);
            keepBar.setManaged(false);
        };
        Runnable undo = () -> {
            String problem = com.dsx.gaming.GpuControl.restoreDefaults();
            stopCountdown.run();
            state.setText(readback.get());
            say.accept(problem.isEmpty() ? T.t("The driver's own values are back.") : problem);
        };
        Runnable startCountdown = () -> {
            stopCountdown.run();
            left[0] = 10;
            countdown.setText(T.t("Going back to the driver's values in {0} seconds unless you keep this.")
                    .replace("{0}", String.valueOf(left[0])));
            keepBar.setVisible(true);
            keepBar.setManaged(true);
            tick[0] = new Timeline(new KeyFrame(Duration.seconds(1), e -> {
                left[0]--;
                if (left[0] <= 0) {
                    undo.run();
                } else {
                    countdown.setText(T.t("Going back to the driver's values in {0} seconds unless you keep this.")
                            .replace("{0}", String.valueOf(left[0])));
                }
            }));
            tick[0].setCycleCount(Timeline.INDEFINITE);
            tick[0].play();
        };
        keep.setOnAction(e -> {
            com.dsx.gaming.GpuControl.confirmPending();
            stopCountdown.run();
            say.accept(T.t("Kept. These are the card's values now."));
        });

        Button apply = new Button(T.t("Apply"));
        apply.getStyleClass().add("primary-button");
        apply.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        apply.setDisable(!l.available);
        apply.setOnAction(e -> {
            com.dsx.gaming.GpuControl.Applied a = new com.dsx.gaming.GpuControl.Applied();
            a.at = System.currentTimeMillis();
            a.powerSet = l.hasPower;
            a.powerWatts = watts.getValue() == null ? 0 : watts.getValue();
            a.fanSet = l.hasFan;
            a.fanPercent = fan.getValue() == null ? 0 : fan.getValue();
            a.clocksSet = (gfx.getValue() != null && gfx.getValue() > 0) || (mem.getValue() != null && mem.getValue() > 0);
            a.graphicsMhz = gfx.getValue() == null ? 0 : gfx.getValue();
            a.memoryMhz = mem.getValue() == null ? 0 : mem.getValue();
            com.dsx.gaming.GpuControl.markPending(a);
            StringBuilder problems = new StringBuilder();
            if (a.powerSet) {
                String problem = com.dsx.gaming.GpuControl.setPowerLimit(a.powerWatts);
                if (!problem.isEmpty()) problems.append(problem).append("\n");
            }
            if (a.fanSet) {
                String problem = com.dsx.gaming.GpuControl.setFan(a.fanPercent);
                if (!problem.isEmpty()) problems.append(problem).append("\n");
            }
            if (a.clocksSet) {
                String problem = com.dsx.gaming.GpuControl.setClockLock(a.graphicsMhz, a.memoryMhz);
                if (!problem.isEmpty()) problems.append(problem).append("\n");
            }
            state.setText(readback.get());
            if (problems.length() > 0) {
                com.dsx.gaming.GpuControl.clearPending();
                say.accept(problems.toString().trim());
                return;
            }
            say.accept(T.t("Applied."));
            startCountdown.run();
        });

        Button restore = new Button(T.t("Restore the driver's own values"));
        restore.getStyleClass().add("ghost-button");
        restore.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        restore.setDisable(!l.available);
        restore.setOnAction(e -> undo.run());

        HBox controls = new HBox(10, wattLabel, watts, fanLabel, fan, apply, restore);
        controls.setAlignment(Pos.CENTER_LEFT);
        HBox clockControls = new HBox(10, gfxLabel, gfx, memLabel, mem);
        clockControls.setAlignment(Pos.CENTER_LEFT);
        rows.getChildren().addAll(controls, clockControls, state, keepBar, report);
        c.setBody(new VBox(8, note, rows));
        return c;
    }

    private Card afterburnerCard() {
        Card c = new Card(T.t("AFTERBURNER")).withAccentBar();
        Label note = new Label(T.t("MSI Afterburner is not bundled with this application. Guru3D's own page states that "
                + "only Guru3D and MSI may distribute it, so this reads what you installed yourself and changes nothing."));
        note.getStyleClass().add("metric-note");
        note.setWrapText(true);

        Label state = new Label("");
        state.getStyleClass().add("metric-note");
        state.setWrapText(true);
        Label detail = new Label("");
        detail.getStyleClass().add("metric-value");

        Runnable refresh = () -> {
            com.dsx.gaming.Afterburner.State st = com.dsx.gaming.Afterburner.read();
            if (!st.installed) {
                state.setText(T.t("Not installed on this machine."));
                detail.setText("");
                return;
            }
            StringBuilder b = new StringBuilder();
            b.append(T.t("Installed here")).append(": ").append(st.installDir);
            if (!st.version.isEmpty()) b.append("   ·   ").append(st.version);
            b.append("\n").append(T.t("Profile")).append(": ")
                    .append(st.profileName.isEmpty() ? "-" : st.profileName);
            if (!st.values.isEmpty()) {
                b.append("\n");
                boolean first = true;
                for (java.util.Map.Entry<String, String> e : st.values.entrySet()) {
                    if (!first) b.append("   ·   ");
                    b.append(e.getKey()).append(" ").append(e.getValue());
                    first = false;
                }
            }
            b.append("\n").append(T.t("RivaTuner Statistics Server")).append(": ")
                    .append(st.rtssInstalled ? st.rtssDir : "-");
            for (String u : st.unreadable) b.append("\n").append(u);
            state.setText("");
            detail.setText(b.toString());
        };

        Button again = new Button(T.t("Refresh"));
        again.getStyleClass().add("ghost-button");
        again.setOnAction(e -> refresh.run());
        Button where = new Button(T.t("Where to get it"));
        where.getStyleClass().add("ghost-button");
        where.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        where.setOnAction(e -> {
            // The page opens in the person's own browser. Nothing is downloaded or installed from here.
            try {
                java.awt.Desktop.getDesktop().browse(java.net.URI.create(com.dsx.gaming.Afterburner.downloadPage()));
            } catch (Exception ex) {
                ctx.notifications.warn(T.t("The page could not be opened"),
                        com.dsx.gaming.Afterburner.downloadPage());
            }
        });
        javafx.scene.layout.HBox actions = new javafx.scene.layout.HBox(10, again, where);
        actions.setAlignment(Pos.CENTER_LEFT);
        c.setBody(new javafx.scene.layout.VBox(8, note, detail, state, actions));
        refresh.run();
        return c;
    }

    private Card profileCard() {
        Card c = new Card(T.t("PROFILE APPLIED IN GAMING MODE")).withAccentBar();
        CheckBox effects = new CheckBox(T.t("Reduce visual effects and pause this app's animations"));
        effects.setSelected(ctx.settings.getBool("gaming.profile.reduceEffects", true));
        effects.setOnAction(e -> { ctx.settings.set("gaming.profile.reduceEffects", effects.isSelected()); ctx.settings.save(); });

        CheckBox hideWidgets = new CheckBox(T.t("Hide desktop widgets so they cannot overlap the game"));
        hideWidgets.setSelected(ctx.settings.getBool("gaming.profile.hideWidgets", true));
        hideWidgets.setOnAction(e -> { ctx.settings.set("gaming.profile.hideWidgets", hideWidgets.isSelected()); ctx.settings.save(); });

        CheckBox notify = new CheckBox(T.t("Stay quiet: suppress this app's own notifications"));
        notify.setSelected(ctx.settings.getBool("gaming.profile.quiet", true));
        notify.setOnAction(e -> { ctx.settings.set("gaming.profile.quiet", notify.isSelected()); ctx.settings.save(); });

        // The tile above reads a real frame rate from an external capture, and these two sentences used to say the
        // build could not measure frame rate at all - so the page argued with its own tile. What is true is narrower:
        // it cannot hook a renderer itself, and it reads frame rate while a capture is running. No promise to improve
        // it is made, because it cannot measure that.
        Label note = new Label(T.t("No frame-rate promises. This build measures CPU and memory before and after the mode changes, and reads frame rate only while an external capture is running, because it cannot hook a game's renderer itself."));
        note.getStyleClass().add("metric-note");
        note.setWrapText(true);

        c.setBody(new VBox(8, effects, hideWidgets, notify, note));
        return c;
    }

    private Card appsCard() {
        Card c = new Card(T.t("APPLICATIONS TO CLOSE WHEN A GAME STARTS")).withAccentBar();
        Label note = new Label(T.t("Pick from running applications. Closing is graceful and protected processes are refused. With the aggressive start on, this list is closed when gaming mode begins; with it off, you confirm each close yourself. Anti-cheat is never touched."));
        note.getStyleClass().add("metric-note");
        note.setWrapText(true);

        Button refresh = new Button(T.t("Refresh running applications"));
        refresh.getStyleClass().add("ghost-button");
        refresh.setOnAction(e -> refreshApps());

        Label chosenLabel = new Label(T.t("Chosen:"));
        chosenLabel.getStyleClass().add("card-title");

        c.setBody(new VBox(8, note, new HBox(8, refresh), appList, chosenLabel, whitelistBox));
        refreshApps();
        return c;
    }

    private void refreshApps() {
        appList.getChildren().clear();
        List<GamingMode.AppInfo> apps = ctx.gaming.closableProcesses();
        if (apps.isEmpty()) {
            Label l = new Label(T.t("No closable applications found."));
            l.getStyleClass().add("metric-note");
            appList.getChildren().add(l);
            return;
        }
        List<String> whitelist = ctx.gaming.whitelist();
        FlowPane pane = new FlowPane(8, 6);
        int shown = 0;
        for (GamingMode.AppInfo app : apps) {
            if (shown++ > 24) break;
            CheckBox cb = new CheckBox(app.name + " (" + app.pid + ")");
            cb.getStyleClass().add("metric-note");
            cb.setSelected(whitelist.contains(app.name));
            cb.setOnAction(e -> {
                List<String> wl = new ArrayList<>(ctx.gaming.whitelist());
                if (cb.isSelected()) { if (!wl.contains(app.name)) wl.add(app.name); }
                else wl.remove(app.name);
                ctx.gaming.setWhitelist(wl);
                refreshWhitelist();
            });
            pane.getChildren().add(cb);
        }
        appList.getChildren().add(pane);
    }

    private void refreshWhitelist() {
        whitelistBox.getChildren().clear();
        List<String> wl = ctx.gaming.whitelist();
        if (wl.isEmpty()) {
            Label l = new Label(T.t("Nothing chosen yet."));
            l.getStyleClass().add("metric-note");
            whitelistBox.getChildren().add(l);
            return;
        }
        for (String name : wl) {
            // a row that keeps each control at its own size and moves to a second line when the Arabic labels
            // no longer fit, instead of running past the card edge
            javafx.scene.layout.FlowPane row = new javafx.scene.layout.FlowPane(8, 6);
            row.setAlignment(Pos.CENTER_LEFT);
            Label l = new Label(name);
            l.getStyleClass().add("metric-note");
            l.setMinWidth(200);
            Button closeNow = new Button(T.t("Close now (asks first)"));
            closeNow.getStyleClass().add("ghost-button");
            closeNow.setOnAction(e -> {
                Alert a = new Alert(Alert.AlertType.CONFIRMATION,
                        "Close " + name + " gracefully?\n\nAnything unsaved in that application may be lost.",
                        ButtonType.CANCEL, ButtonType.OK);
                a.initOwner(shell.stage());
                a.setHeaderText(com.dsx.i18n.T.fmt("Close {0}", name));
                a.showAndWait().ifPresent(bt -> {
                    if (bt != ButtonType.OK) return;
                    GamingMode.AppInfo target = null;
                    for (GamingMode.AppInfo info : ctx.gaming.closableProcesses()) if (info.name.equals(name)) { target = info; break; }
                    if (target == null) {
                        ctx.notifications.warn("Not running", name + " is no longer running.");
                        return;
                    }
                    StringBuilder report = new StringBuilder();
                    boolean ok = ctx.gaming.closeGracefully(target, report);
                    if (ok) ctx.notifications.success("Closed", report.toString());
                    else ctx.notifications.error("Not closed", report.toString());
                });
            });
            Button remove = new Button(T.t("Remove"));
            remove.getStyleClass().addAll("ghost-button", "danger-button");
            remove.setOnAction(e -> {
                List<String> list = new ArrayList<>(ctx.gaming.whitelist());
                list.remove(name);
                ctx.gaming.setWhitelist(list);
                refreshWhitelist();
            });
            row.getChildren().addAll(l, closeNow, remove);
            whitelistBox.getChildren().add(row);
        }
    }

    private Card limitsCard() {
        Card c = new Card(T.t("WHAT THIS MODE WILL NOT DO")).withAccentBar();
        VBox box = new VBox(6);
        String[] limits = {
                "Never terminates Windows system processes, antivirus, security software, drivers, audio services, input services or accessibility tools.",
                "Never force-kills anything: a graceful close request only, and you confirm each one.",
                "Never interferes with game anti-cheat systems.",
                "Never disables security software or Windows protections.",
                "Does not claim frame-rate improvements: it cannot hook the game, so it reads frame rate only while an external capture is running.",
                "Brings back the applications it closed when the game ends or the machine wakes: the same executable with the same arguments."
        };
        for (String l : limits) {
            Label label = new Label("- " + T.t(l));
            label.getStyleClass().add("metric-note");
            label.setWrapText(true);
            box.getChildren().add(label);
        }
        c.setBody(box);
        return c;
    }

    private void refreshDetection() {
        try {
            GameDetector.Detection d = ctx.gaming.detect();
            detectionLabel.setText(d.fullscreen
                    ? T.fmt("Fullscreen application detected: {0} - {1}", d.process == null || d.process.isBlank() ? T.t("none") : d.process, d.note)
                    : T.fmt("Foreground application: {0} - {1}", d.process == null || d.process.isBlank() ? T.t("none") : d.process, d.note));
            if (ctx.settings.getBool("gaming.autoDetect", false)) {
                if (d.fullscreen && !ctx.gaming.active()) {
                    GameLibrary.Game known = library.forProcess(d.process);
                    if (known != null) applyProfile(known);
                    ctx.gaming.activate(known == null ? "fullscreen game detected" : "fullscreen game detected, profile applied", d.process);
                    refreshMode();
                } else if (!d.fullscreen && ctx.gaming.active()) {
                    ctx.gaming.deactivate("the game is no longer fullscreen");
                    refreshMode();
                }
            }
        } catch (Exception e) {
            Log.warn("detection failed: " + Log.describe(e));
            detectionLabel.setText(T.t("Detection failed: ") + Log.describe(e));
        }
    }

    private void refreshMode() {
        modeLabel.setText(ctx.gaming.active()
                ? T.t("Gaming mode: ON") + (ctx.gaming.activeGame().isBlank() ? "" : " (" + ctx.gaming.activeGame() + ")")
                : T.t("Gaming mode: off"));
    }

    /** Applies a game's saved profile to the live settings the rest of the app reads. */
    private void applyProfile(GameLibrary.Game g) {
        ctx.settings.set("gaming.profile.reduceEffects", g.reduceEffects);
        ctx.settings.set("gaming.profile.hideWidgets", g.hideWidgets);
        ctx.settings.set("gaming.profile.quiet", g.quiet);
        ctx.settings.set("gaming.profile.overlay", g.overlay);
        ctx.gaming.setWhitelist(new ArrayList<>(g.closeOnStart));
        ctx.settings.save();
    }

    private Card libraryCard() {
        Card c = new Card(T.t("GAME LIBRARY")).withAccentBar();
        Label note = new Label(T.t("Games you add yourself, and games this machine already has. A scan offers what the "
                + "launchers recorded, with the file it read, and you confirm each one: nothing is added silently and "
                + "launching runs exactly the file you approved."));
        note.getStyleClass().add("metric-note");
        note.setWrapText(true);

        TextField name = new TextField();
        name.setPromptText(T.t("Game name"));
        TextField exe = new TextField();
        exe.setPromptText(T.t("Path to the game executable"));
        TextField args = new TextField();
        args.setPromptText(T.t("Arguments (optional)"));

        Button browse = new Button(T.t("Browse"));
        browse.getStyleClass().add("ghost-button");
        browse.setOnAction(e -> {
            FileChooser fc = new FileChooser();
            fc.setTitle(T.t("Pick the game executable"));
            File f = fc.showOpenDialog(shell.stage());
            if (f != null) {
                exe.setText(f.getAbsolutePath());
                if (name.getText().isBlank()) name.setText(f.getName());
            }
        });

        Button add = new Button(T.t("Add to library"));
        add.getStyleClass().add("primary-button");
        add.setOnAction(e -> {
            if (exe.getText().isBlank()) {
                ctx.notifications.warn(T.t("No executable"), T.t("Pick the game's executable first."));
                return;
            }
            GameLibrary.Game g = library.add(name.getText(), exe.getText(), args.getText());
            name.clear(); exe.clear(); args.clear();
            refreshLibrary();
            ctx.notifications.success(T.t("Added"), g.name);
        });

        Button scan = new Button(T.t("Look for installed games"));
        scan.getStyleClass().add("ghost-button");
        scan.setOnAction(e -> detectInstalledGames(scan));

        HBox pathRow = new HBox(8, exe, browse);
        HBox.setHgrow(exe, Priority.ALWAYS);
        HBox addRow = new HBox(8, add, scan);
        addRow.setAlignment(Pos.CENTER_LEFT);
        c.setBody(new VBox(10, note, name, pathRow, args, addRow, new Separator(), libraryRows));
        refreshLibrary();
        return c;
    }

    private void refreshLibrary() {
        libraryRows.getChildren().clear();
        List<GameLibrary.Game> games = library.list();
        if (games.isEmpty()) {
            Label l = new Label(T.t("No games added yet. Add one above and it gets its own profile and launch shortcut."));
            l.getStyleClass().add("metric-note");
            l.setWrapText(true);
            libraryRows.getChildren().add(l);
            fillGames();
            return;
        }
        for (GameLibrary.Game g : games) libraryRows.getChildren().add(libraryRow(g));
        fillGames();
    }

    private Node libraryRow(GameLibrary.Game g) {
        VBox box = new VBox(6);
        box.getStyleClass().add("library-row");

        Label title = new Label(g.name);
        title.getStyleClass().add("card-title");
        Label path = new Label(g.exe + (g.args.isBlank() ? "" : "  " + g.args));
        path.getStyleClass().add("metric-note");
        path.setWrapText(true);

        Button launch = new Button(T.t("Launch"));
        launch.getStyleClass().add("primary-button");
        launch.setOnAction(e -> {
            applyProfile(g);
            String report = library.launch(g);
            if (report.startsWith("Launched")) {
                ctx.gaming.activate("launched from the library", g.name);
                refreshMode();
                ctx.notifications.success(T.t("Game launched"), report);
            } else {
                ctx.notifications.error(T.t("Not launched"), report);
            }
        });

        VBox profileBox = new VBox(6);
        profileBox.setVisible(false);
        profileBox.setManaged(false);

        CheckBox effects = new CheckBox(T.t("Reduce visual effects and pause this app's animations"));
        effects.setSelected(g.reduceEffects);
        effects.setOnAction(e -> { g.reduceEffects = effects.isSelected(); library.update(g); });
        CheckBox hideWidgets = new CheckBox(T.t("Hide desktop widgets"));
        hideWidgets.setSelected(g.hideWidgets);
        hideWidgets.setOnAction(e -> { g.hideWidgets = hideWidgets.isSelected(); library.update(g); });
        CheckBox quiet = new CheckBox(T.t("Stay quiet: suppress this app's own notifications"));
        quiet.setSelected(g.quiet);
        quiet.setOnAction(e -> { g.quiet = quiet.isSelected(); library.update(g); });
        CheckBox overlay = new CheckBox(T.t("Show the monitoring strip over the game (only if the desktop can draw over it)"));
        overlay.setSelected(g.overlay);
        overlay.setOnAction(e -> { g.overlay = overlay.isSelected(); library.update(g); });

        TextField closeList = new TextField(String.join(", ", g.closeOnStart));
        closeList.setPromptText(T.t("Process names to close gracefully when this game starts, separated by commas"));
        closeList.textProperty().addListener((obs, old, val) -> {
            g.closeOnStart.clear();
            for (String part : val.split(",")) if (!part.trim().isEmpty()) g.closeOnStart.add(part.trim());
            library.update(g);
        });
        profileBox.getChildren().addAll(effects, hideWidgets, quiet, overlay, closeList);

        Button edit = new Button(T.t("Profile"));
        edit.getStyleClass().add("ghost-button");
        edit.setOnAction(e -> {
            boolean show = !profileBox.isVisible();
            profileBox.setVisible(show);
            profileBox.setManaged(show);
        });

        Button remove = new Button(T.t("Remove"));
        remove.getStyleClass().addAll("ghost-button", "danger-button");
        remove.setOnAction(e -> {
            Alert a = new Alert(Alert.AlertType.CONFIRMATION,
                    T.fmt("Remove {0} from the library? Its profile is deleted with it. The game itself is not touched.", g.name),
                    ButtonType.CANCEL, ButtonType.OK);
            a.initOwner(shell.stage());
            a.setHeaderText(T.t("Remove game"));
            a.showAndWait().ifPresent(bt -> {
                if (bt == ButtonType.OK) { library.remove(g.id); refreshLibrary(); }
            });
        });

        HBox actions = new HBox(8, launch, edit, remove);
        actions.setAlignment(Pos.CENTER_LEFT);
        box.getChildren().addAll(title, path, actions, profileBox);
        return box;
    }

    /** What the strip shows, how big it is and how solid: settings, not constants. */
    private Card overlayCard() {
        Card c = new Card(T.t("ON-SCREEN OVERLAY")).withAccentBar();
        Label note = new Label(T.t("The strip floats over windowed and borderless games. An exclusive-fullscreen game "
                + "owns the display, and no ordinary window can appear over it. Locked means it is click-through: the "
                + "game receives every click and the strip cannot be moved by accident."));
        note.getStyleClass().add("metric-note");
        note.setWrapText(true);
        note.setMaxWidth(700);

        VBox rows = new VBox(6);
        List<String> chosen = new ArrayList<>();
        for (com.dsx.hwmon.OverlayFields.Field r : com.dsx.hwmon.OverlayFields.ALL) {
            CheckBox cb = new CheckBox(T.t(r.label));
            cb.setSelected(ctx.overlay.chosenFields().stream().anyMatch(x -> x.id.equals(r.id)));
            cb.selectedProperty().addListener((o, was, is) -> {
                List<String> ids = new ArrayList<>();
                for (com.dsx.hwmon.OverlayFields.Field x : com.dsx.hwmon.OverlayFields.ALL) {
                    if (x.id.equals(r.id) ? is : ctx.overlay.chosenFields().stream().anyMatch(y -> y.id.equals(x.id))) {
                        ids.add(x.id);
                    }
                }
                if (ids.isEmpty()) {
                    cb.setSelected(true);
                    return;
                }
                ctx.overlay.setRows(ids);
                restartOverlay();
            });
            rows.getChildren().add(cb);
        }

        Label sizeLabel = new Label(T.fmt("Text size: {0}x", String.format(java.util.Locale.ROOT, "%.1f", ctx.overlay.scale())));
        sizeLabel.getStyleClass().add("metric-note");
        Slider size = new Slider(0.7, 2.0, ctx.overlay.scale());
        size.setMajorTickUnit(0.3);
        size.valueProperty().addListener((o, was, is) -> {
            ctx.overlay.setScale(is.doubleValue());
            sizeLabel.setText(T.fmt("Text size: {0}x", String.format(java.util.Locale.ROOT, "%.1f", is.doubleValue())));
            restartOverlay();
        });

        Label opacityLabel = new Label(T.fmt("Transparency: {0}% opaque", Math.round(ctx.overlay.opacity() * 100)));
        opacityLabel.getStyleClass().add("metric-note");
        Slider opacity = new Slider(0.25, 1.0, ctx.overlay.opacity());
        opacity.valueProperty().addListener((o, was, is) -> {
            ctx.overlay.setOpacity(is.doubleValue());
            opacityLabel.setText(T.fmt("Transparency: {0}% opaque", Math.round(is.doubleValue() * 100)));
        });

        CheckBox locked = new CheckBox(T.t("Locked: clicks pass through to the game"));
        locked.setSelected(ctx.overlay.locked());
        locked.selectedProperty().addListener((o, was, is) -> {
            ctx.overlay.setLocked(is);
            if (!is) ctx.notifications.info(T.t("Overlay unlocked"),
                    T.t("Drag it where you want it, then lock it again so clicks reach the game."));
        });

        Button reset = new Button(T.t("Put it back in the corner"));
        reset.getStyleClass().add("ghost-button");
        reset.setOnAction(e -> ctx.overlay.resetPosition());

        c.setBody(new VBox(10, note, rows, sizeLabel, size, opacityLabel, opacity, locked, reset));
        return c;
    }

    /** The strip reads its settings when it opens, so a change redraws it rather than waiting for the next game. */
    private void restartOverlay() {
        if (!ctx.overlay.visible()) return;
        ctx.overlay.hide();
        ctx.overlay.show(shell.stage(), sensors);
    }

    private Card sensorsCard() {
        Card c = new Card(T.t("SENSORS ON THIS MACHINE")).withAccentBar();
        Label note = new Label(T.t("Every number below is read from this machine and says where it came from. Where a "
                + "sensor does not exist, the row says what was looked for instead of showing a figure."));
        note.getStyleClass().add("metric-note");
        note.setWrapText(true);
        Label sourcesTitle = new Label(T.t("Sources"));
        sourcesTitle.getStyleClass().add("metric-note");
        c.setBody(new VBox(10, note, sensorBox, sourcesTitle, sourceBox));
        refreshSensors();
        return c;
    }

    /** Reads the sensor hub off the interface thread, then draws what came back: measured or plainly absent. */
    private void refreshSensors() {
        Thread t = new Thread(() -> {
            List<com.dsx.sensors.Reading> readings;
            List<com.dsx.sensors.SensorHub.ProviderStatus> statuses;
            try {
                readings = sensors.read();
                statuses = sensors.providers();
            } catch (Exception e) {
                com.dsx.core.Log.warn("sensor refresh failed: " + e.getMessage());
                return;
            }
            Platform.runLater(() -> {
                updateMonitor(readings);
                sensorBox.getChildren().clear();
                // One line per reason, not one per reading: a machine with no GPU cannot read eight things for the
                // same reason, and eight identical "not available" rows read as a broken page even though each one is
                // true. The labels stay, folded into the single line, so nothing true is dropped.
                java.util.Map<String, java.util.List<String>> unreadable = new java.util.LinkedHashMap<>();
                for (String id : SENSOR_ROWS) {
                    com.dsx.sensors.Reading r = null;
                    for (com.dsx.sensors.Reading x : readings) if (x.metric.equals(id)) r = x;
                    if (r == null) continue;
                    com.dsx.sensors.Metric m = com.dsx.sensors.Metric.byId(id);
                    // Through the table: a metric's label is English data, and this line puts it in front of a value.
                    String label = m == null ? id : T.t(m.label);
                    if (!r.measured) {
                        // The reason is the tile's note too: one place turns a reading into text, so this line and
                        // the notes below it cannot disagree with the language the page is in.
                        unreadable.computeIfAbsent(ReadingLine.why(r),
                                k -> new java.util.ArrayList<>()).add(label);
                        continue;
                    }
                    Label line = new Label(T.fmt("{0}: {1}", label, r.display()));
                    line.getStyleClass().add("metric-small");
                    line.setWrapText(true);
                    sensorBox.getChildren().add(line);
                    if (!r.source.isEmpty()) {
                        Label src = new Label(T.fmt("read from {0}", r.source));
                        src.getStyleClass().add("metric-note");
                        src.setWrapText(true);
                        sensorBox.getChildren().add(src);
                    }
                }
                for (java.util.Map.Entry<String, java.util.List<String>> group : unreadable.entrySet()) {
                    String labels = String.join(T.listSep(), group.getValue());
                    Label line = new Label(group.getKey().isEmpty()
                            ? T.fmt("Not readable on this machine: {0}.", labels)
                            : T.fmt("Not readable on this machine: {0} - {1}", labels, group.getKey()));
                    line.getStyleClass().add("metric-note");
                    line.setWrapText(true);
                    sensorBox.getChildren().add(line);
                }
                sourceBox.getChildren().clear();
                // Same rule as the readings above: one line per reason. Two providers that are both absent because
                // there is no NVIDIA driver are one fact, not two rows.
                java.util.Map<String, java.util.List<String>> absentProviders = new java.util.LinkedHashMap<>();
                for (com.dsx.sensors.SensorHub.ProviderStatus st : statuses) {
                    if (!st.available) {
                        absentProviders.computeIfAbsent(st.reason == null ? "" : T.t(st.reason),
                                k -> new java.util.ArrayList<>()).add(st.id);
                        continue;
                    }
                    Label line = new Label(T.fmt("{0}: {1}", st.id, st.describe));
                    line.getStyleClass().add("metric-note");
                    line.setWrapText(true);
                    sourceBox.getChildren().add(line);
                }
                for (java.util.Map.Entry<String, java.util.List<String>> group : absentProviders.entrySet()) {
                    String ids = String.join(T.listSep(), group.getValue());
                    Label line = new Label(group.getKey().isEmpty()
                            ? T.fmt("Not available on this machine: {0}.", ids)
                            : T.fmt("Not available on this machine: {0} - {1}", ids, group.getKey()));
                    line.getStyleClass().add("metric-note");
                    line.setWrapText(true);
                    sourceBox.getChildren().add(line);
                }
            });
        }, "ryxo-sensors");
        t.setDaemon(true);
        t.start();
    }

    /** The rows the Gaming Center shows, in order. Every one of them comes from the catalogue, never invented here. */
    private static final String[] SENSOR_ROWS = {
            "cpu.load.total", "cpu.temp", "cpu.clock", "ram.used", "ram.percent",
            "gpu.name", "gpu.load", "gpu.temp", "gpu.mem.used", "gpu.mem.total", "gpu.clock", "gpu.power", "gpu.fan",
            "fps.current", "fps.average", "fps.low1", "frametime.average"};

    /** Offers the games the launchers on this machine recorded, and adds only the ones the user ticks. */
    private void detectInstalledGames(Button trigger) {
        trigger.setDisable(true);
        Thread t = new Thread(() -> {
            com.dsx.gaming.InstalledGames.Report report;
            try {
                report = com.dsx.gaming.InstalledGames.scan();
            } catch (Exception e) {
                com.dsx.core.Log.warn("game scan failed: " + e.getMessage());
                Platform.runLater(() -> {
                    trigger.setDisable(false);
                    ctx.notifications.warn(T.t("Scan failed"), e.getMessage() == null ? "" : e.getMessage());
                });
                return;
            }
            Platform.runLater(() -> {
                trigger.setDisable(false);
                showDetected(report);
            });
        }, "ryxo-game-scan");
        t.setDaemon(true);
        t.start();
    }

    /** The confirmation list, built once here so the same rows can be rendered and inspected outside a dialog. */
    public static VBox detectionBody(com.dsx.gaming.InstalledGames.Report report, List<CheckBox> boxes,
                              List<ComboBox<String>> pickers, List<com.dsx.gaming.InstalledGames.Candidate> cands) {
        VBox body = new VBox(8);
        body.setPadding(new Insets(4, 4, 4, 4));
        for (com.dsx.gaming.InstalledGames.Candidate c : report.candidates) {
            CheckBox cb = new CheckBox(c.describe());
            cb.setWrapText(true);
            ComboBox<String> pick = new ComboBox<>();
            if (c.executable == null || c.executable.isBlank()) {
                if (c.executablesFound.isEmpty()) {
                    cb.setSelected(false);
                    cb.setDisable(true);
                    cb.setText(c.describe() + T.t("  -  add it by hand, this build will not guess a file"));
                } else if (c.executablesFound.size() == 1) {
                    pick.getItems().add(c.executablesFound.get(0));
                    pick.setValue(c.executablesFound.get(0));
                    pick.setVisible(false);
                } else {
                    pick.getItems().addAll(c.executablesFound);
                    pick.setValue(c.executablesFound.get(0));
                }
            }
            if (pick.getItems().isEmpty()) pick.setVisible(false);
            if (pick.getItems().size() <= 1) pick.setManaged(pick.isVisible());
            Label where = new Label(String.join(T.listSep(), c.evidence));
            where.getStyleClass().add("metric-note");
            boxes.add(cb);
            pickers.add(pick);
            cands.add(c);
            body.getChildren().addAll(cb, pick, where);
        }
        if (!report.notRead.isEmpty()) {
            Label not = new Label(T.t("Not read:") + " " + String.join(" ", report.notRead));
            not.getStyleClass().add("metric-note");
            not.setWrapText(true);
            body.getChildren().add(not);
        }
        return body;
    }

    private void showDetected(com.dsx.gaming.InstalledGames.Report report) {
        if (report.candidates.isEmpty()) {
            String why = report.notRead.isEmpty() ? T.t("No launcher library was found on this machine.")
                    : String.join(" ", report.notRead);
            ctx.notifications.info(T.t("No games found"), why);
            return;
        }
        Dialog<ButtonType> d = new Dialog<>();
        d.initOwner(shell.stage());
        d.setTitle(T.t("Games found on this machine"));
        d.setHeaderText(T.t("Tick the games you want in the library. Each line names the launcher and the file it came from."));
        List<CheckBox> boxes = new ArrayList<>();
        List<ComboBox<String>> pickers = new ArrayList<>();
        List<com.dsx.gaming.InstalledGames.Candidate> cands = new ArrayList<>();
        VBox body = detectionBody(report, boxes, pickers, cands);
        ScrollPane sp = new ScrollPane(body);
        sp.setFitToWidth(true);
        sp.setPrefHeight(420);
        d.getDialogPane().setContent(sp);
        d.getDialogPane().getButtonTypes().addAll(new ButtonType(T.t("Add chosen"), ButtonBar.ButtonData.OK_DONE), ButtonType.CANCEL);
        d.showAndWait().ifPresent(bt -> {
            if (bt.getButtonData() != ButtonBar.ButtonData.OK_DONE) return;
            int added = 0;
            for (int i = 0; i < cands.size(); i++) {
                if (!boxes.get(i).isSelected()) continue;
                com.dsx.gaming.InstalledGames.Candidate c = cands.get(i);
                String exeName = c.executable != null && !c.executable.isBlank()
                        ? c.executable : pickers.get(i).getValue();
                if (exeName == null || exeName.isBlank()) continue;
                String path = c.installDir == null ? exeName : c.installDir.resolve(exeName).toString();
                library.add(c.name, path, "");
                added++;
            }
            refreshLibrary();
            ctx.notifications.success(T.t("Games added"), T.fmt("{0} added to the library.", added));
        });
    }

    // ------------------------------------------------------------------ the centre

    /** The five tiles at the top: the same readings the cards below use, so the page cannot disagree with itself. */
    private Node liveTiles() {
        spCpu.setPrefHeight(38);
        spRam.setPrefHeight(38);
        spGpu.setPrefHeight(38);
        spTemp.setPercent(false);
        spTemp.setPrefHeight(38);
        spFps.setPercent(false);
        spFps.setPrefHeight(38);
        HBox row = new HBox(12,
                tile(T.t("CPU"), gcCpu, spCpu, gcCpuNote),
                tile(T.t("MEMORY"), gcRam, spRam, gcRamNote),
                tile(T.t("GRAPHICS"), gcGpu, spGpu, gcGpuNote),
                tile(T.t("TEMPERATURE"), gcTemp, spTemp, gcTempNote),
                tile(T.t("FRAME RATE"), gcFps, spFps, gcFpsNote));
        row.setFillHeight(true);
        return row;
    }

    /** A tile's reading note: broken for a mirrored interface, a plain wrapping label everywhere else. */
    private static void note(Label label, String text) {
        com.dsx.ui.WrappedText.fitInto(label, text, 20, 8);
    }

    private Card tile(String name, Label value, Sparkline spark, Label note) {
        Card c = new Card(name);
        value.getStyleClass().add("metric-value");
        value.setStyle("-fx-font-size: 26px;");
        note.getStyleClass().add("metric-note");
        note.setMinHeight(30);
        // The note is rewritten by the sampler every second, so it stays a label and its text is broken for a
        // mirrored interface instead of being painted at the whole sentence's width over the neighbouring tile.
        com.dsx.ui.WrappedText.fitInto(note, note.getText(), 20, 8);
        c.setBody(new VBox(4, value, spark, note));
        c.setMaxWidth(Double.MAX_VALUE);
        c.setPrefWidth(240);
        HBox.setHgrow(c, Priority.ALWAYS);
        return c;
    }

    private Card gamesCard() {
        Card c = new Card(T.t("YOUR GAMES")).withAccentBar();
        Label note = new Label(T.t("Every game here launches the file you picked, with the profile you saved for it. A launch says whether it started."));
        note.getStyleClass().add("metric-note");
        note.setWrapText(true);
        c.setBody(new VBox(10, note, gcGames));
        return c;
    }

    private void fillGames() {
        gcGames.getChildren().clear();
        List<GameLibrary.Game> games = library.list();
        if (games.isEmpty()) {
            Label empty = new Label(T.t("No games yet. Add one below, or scan for the games this machine already has."));
            empty.getStyleClass().add("metric-note");
            empty.setWrapText(true);
            gcGames.getChildren().add(empty);
            return;
        }
        for (GameLibrary.Game g : games) gcGames.getChildren().add(gameTile(g));
    }

    private Node gameTile(GameLibrary.Game g) {
        Label mono = new Label(g.name.isBlank() ? "?" : g.name.substring(0, 1).toUpperCase(java.util.Locale.ROOT));
        mono.getStyleClass().add("metric-value");
        mono.setStyle("-fx-font-size: 22px;");
        mono.setMinWidth(36);
        mono.setAlignment(Pos.CENTER);
        Label name = new Label(g.name);
        name.getStyleClass().add("card-title");
        Label path = new Label(g.exe);
        path.getStyleClass().add("metric-note");
        path.setWrapText(true);
        VBox mid = new VBox(2, name, path);
        HBox.setHgrow(mid, Priority.ALWAYS);
        Button launch = new Button(T.t("Launch"));
        launch.getStyleClass().add("primary-button");
        launch.setOnAction(e -> {
            applyProfile(g);
            String report = library.launch(g);
            if (report.startsWith("Launched")) {
                ctx.gaming.activate("launched from the centre", g.name);
                refreshMode();
                ctx.notifications.success(T.t("Game launched"), report);
            } else {
                ctx.notifications.error(T.t("Not launched"), report);
            }
        });
        HBox row = new HBox(12, mono, mid, launch);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("library-row");
        row.setPadding(new Insets(8, 10, 8, 10));
        return row;
    }

    private static String pct(double v) {
        return T.fmt("{0} %", String.format(java.util.Locale.ROOT, "%.0f", v));
    }

    /** Fills the tiles from the same readings the cards below are filled from. */
    private void updateCentre(java.util.Map<String, com.dsx.sensors.Reading> by) {
        com.dsx.sensors.Reading load = by.get("cpu.load.total");
        if (load != null && load.measured) {
            gcCpu.setText(pct(load.value));
            note(gcCpuNote, T.fmt("read from {0}", load.source));
            spCpu.push(load.value);
        } else {
            gcCpu.setText(T.t("not measured"));
            note(gcCpuNote, ReadingLine.note(load, T.t("no source on this machine")));
        }

        com.dsx.sensors.Reading used = by.get("ram.used");
        com.dsx.sensors.Reading total = by.get("ram.total");
        if (used != null && used.measured && total != null && total.measured && total.value > 0) {
            double share = used.value / total.value * 100.0;
            gcRam.setText(pct(share));
            note(gcRamNote, T.fmt("{0} of {1}", used.display(), total.display()));
            spRam.push(share);
        } else {
            gcRam.setText(T.t("not measured"));
            note(gcRamNote, ReadingLine.note(used, T.t("no source on this machine")));
        }

        com.dsx.sensors.Reading gpu = by.get("gpu.load");
        if (gpu != null && gpu.measured) {
            gcGpu.setText(pct(gpu.value));
            note(gcGpuNote, T.fmt("read from {0}", gpu.source));
            spGpu.push(gpu.value);
        } else {
            gcGpu.setText(T.t("not measured"));
            note(gcGpuNote, ReadingLine.note(gpu, T.t("no source on this machine")));
        }

        com.dsx.sensors.Reading temp = by.get("cpu.temp");
        if (temp != null && temp.measured) {
            gcTemp.setText(T.fmt("{0} C", String.format(java.util.Locale.ROOT, "%.0f", temp.value)));
            note(gcTempNote, T.fmt("read from {0}", temp.source));
            spTemp.push(temp.value);
        } else {
            gcTemp.setText(T.t("not measured"));
            note(gcTempNote, ReadingLine.note(temp, T.t("no source on this machine")));
        }

        com.dsx.sensors.Reading fps = by.get("fps.current");
        if (fps != null && fps.measured) {
            gcFps.setText(T.fmt("{0} fps", String.format(java.util.Locale.ROOT, "%.0f", fps.value)));
            note(gcFpsNote, T.fmt("read from {0}", fps.source));
            spFps.push(fps.value);
        } else {
            gcFps.setText(T.t("not measured"));
            note(gcFpsNote, ReadingLine.note(fps, T.t("no frame counter on this machine")));
        }
    }

    private Card monitorCard() {
        Card c = new Card(T.t("LIVE MONITORING WHILE YOU PLAY")).withAccentBar();
        Label note = new Label(T.t("Read from this machine's own counters every few seconds while this page is open. A value the platform does not expose is marked unmeasured rather than estimated."));
        note.getStyleClass().add("metric-note");
        note.setWrapText(true);
        for (Label l : new Label[]{monCpu, monRam, monNet, monTemp, monGpu, monFps, monGame}) {
            l.getStyleClass().add("metric-note");
            l.setWrapText(true);
        }
        monCpu.getStyleClass().add("metric-value");
        ToggleButton overlay = new ToggleButton(T.t("On-screen overlay"));
        overlay.getStyleClass().add("ghost-button");
        overlay.setSelected(ctx.overlay.visible());
        overlay.setOnAction(e -> {
            if (overlay.isSelected()) {
                ctx.overlay.show(shell.stage(), sensors);
                ctx.notifications.info(T.t("Overlay on"),
                        T.t("The strip floats over windowed and borderless games. An exclusive-fullscreen game owns the whole display, and no ordinary window can appear over it."));
            } else {
                ctx.overlay.hide();
            }
        });
        c.headerRight(overlay);
        // These labels are fields and outlive a rebuild, so the box still holds them from the first build: adding a
        // node that already has a parent throws, and the throw left the whole page empty after a language switch -
        // measured on 122, Gaming showed 0 of its 5 inputs in Arabic and 5 in English.
        monitorBox.getChildren().clear();
        monitorBox.getChildren().addAll(monCpu, monRam, monNet, monTemp, monGame, monGpu, monFps);
        c.setBody(new VBox(8, note, monitorBox));
        return c;
    }

    /** The live card and the sensors card read the same numbers from the same place, so they cannot disagree. */
    private void updateMonitor(List<com.dsx.sensors.Reading> readings) {
        java.util.Map<String, com.dsx.sensors.Reading> by = new java.util.HashMap<>();
        for (com.dsx.sensors.Reading r : readings) by.put(r.metric, r);
        java.util.function.Function<String, com.dsx.sensors.Reading> at = id -> by.get(id);
        updateCentre(by);

        com.dsx.sensors.Reading load = at.apply("cpu.load.total");
        com.dsx.sensors.Reading cores = at.apply("cpu.cores");
        if (load != null && load.measured) {
            monCpu.setText(cores != null && cores.measured
                    ? T.fmt("CPU: {0} of {1} logical processors", load.display(), cores.display())
                    : T.fmt("CPU: {0}", load.display()));
        } else if (load != null) {
            monCpu.setText(T.fmt("CPU: not available - {0}", ReadingLine.why(load)));
        }

        com.dsx.sensors.Reading used = at.apply("ram.used");
        com.dsx.sensors.Reading total = at.apply("ram.total");
        if (used != null && total != null && used.measured && total.measured) {
            monRam.setText(T.fmt("Memory: {0} in use of {1}", used.display(), total.display()));
        } else if (used != null) {
            monRam.setText(T.fmt("Memory: not available - {0}", ReadingLine.why(used)));
        }

        com.dsx.sensors.Reading rx = at.apply("net.rx");
        com.dsx.sensors.Reading tx = at.apply("net.tx");
        if (rx != null && tx != null && rx.measured && tx.measured) {
            monNet.setText(T.fmt("Network: {0} down, {1} up", rx.display(), tx.display()));
        } else if (rx != null) {
            monNet.setText(T.fmt("Network: not available - {0}", ReadingLine.why(rx)));
        }

        monTemp.setText(line(T.t("CPU temperature"), at.apply("cpu.temp")));
        com.dsx.sensors.Reading gpu = at.apply("gpu.load");
        if (gpu != null && gpu.measured) {
            monGpu.setText(T.fmt("Graphics usage: {0}", gpu.display()));
        } else {
            com.dsx.sensors.Reading name = at.apply("gpu.name");
            monGpu.setText(name != null && name.measured
                    ? T.fmt("Graphics usage: not available - {0}", ReadingLine.why(gpu))
                    : line(T.t("Graphics card"), name));
        }
        monFps.setText(line(T.t("Frame rate"), at.apply("fps.current")));

        Snapshot s = ctx.metrics.latest();
        if (s == null) return;
        String game = ctx.gaming.activeGame();
        if (game == null || game.isBlank()) {
            monGame.setText(T.t("Game process: none active"));
            return;
        }
        String want = game.toLowerCase(java.util.Locale.ROOT);
        int dot = want.lastIndexOf('.');
        if (dot > 0) want = want.substring(0, dot);
        Snapshot.Proc hit = null;
        for (Snapshot.Proc p : s.topProcesses) {
            if (p.name == null) continue;
            String n = p.name.toLowerCase(java.util.Locale.ROOT);
            int d2 = n.lastIndexOf('.');
            if (d2 > 0) n = n.substring(0, d2);
            if (n.equals(want) || n.contains(want)) { hit = p; break; }
        }
        monGame.setText(hit == null
                ? T.fmt("Game process: {0} - not among the busiest processes right now, so its own CPU and memory are not shown", game)
                : T.fmt("Game process: {0} - {1}% CPU, {2} MB resident", hit.name, String.format("%.0f", hit.cpu), String.format("%.0f", hit.memBytes / 1048576.0)));
    }

    /** One line for one metric: the measured value, or the reason there is none. */
    private String line(String label, com.dsx.sensors.Reading r) {
        return ReadingLine.format(label, r);
    }

    private final VBox restoreRows = new VBox(6);

    private Card aggressiveCard() {
        Card c = new Card(T.t("WHAT GAMING MODE ACTUALLY DOES WHEN IT STARTS")).withAccentBar();
        Label note = new Label(T.t("Switching this on does real work, not a change of colours: the applications on your close list are closed gracefully, the game's process priority is raised, and this app releases what it can. Everything it changes is put back when the game ends."));
        note.getStyleClass().add("metric-note");
        note.setWrapText(true);

        CheckBox aggressive = new CheckBox(T.t("Run the aggressive start when gaming mode turns on"));
        aggressive.setSelected(ctx.settings.getBool("gaming.aggressive", true));
        aggressive.setOnAction(e -> { ctx.settings.set("gaming.aggressive", aggressive.isSelected()); ctx.settings.save(); });

        CheckBox priority = new CheckBox(T.t("Raise the game's process priority (high; above normal at the very least)"));
        priority.setSelected(ctx.settings.getBool("gaming.raisePriority", true));
        priority.setOnAction(e -> { ctx.settings.set("gaming.raisePriority", priority.isSelected()); ctx.settings.save(); });

        CheckBox memory = new CheckBox(T.t("Release memory this app can release"));
        memory.setSelected(ctx.settings.getBool("gaming.freeMemory", true));
        memory.setOnAction(e -> { ctx.settings.set("gaming.freeMemory", memory.isSelected()); ctx.settings.save(); });

        CheckBox restore = new CheckBox(T.t("Bring back everything it closed when the game ends or the machine wakes"));
        restore.setSelected(ctx.settings.getBool("gaming.restoreClosed", true));
        restore.setOnAction(e -> { ctx.settings.set("gaming.restoreClosed", restore.isSelected()); ctx.settings.save(); });

        Label priv = new Label(PlatformInfo.WINDOWS
                ? T.t("Privileges: raising a process's priority on Windows is done through the Windows API and works for your own programs. Closing an application needs no elevation; it is a normal close request, and protected processes are refused.")
                : T.t("Privileges: lowering a process's nice value needs root or the CAP_SYS_NICE capability. Without it the app says so and leaves the priority alone; granting the capability, or running elevated, makes it apply. Closing applications needs no elevation. Dropping the operating system's page cache needs root and is never attempted."));
        priv.getStyleClass().add("metric-note");
        priv.setWrapText(true);

        java.util.List<String> ran = ctx.gaming.lastAggressiveReport();
        Label last = new Label(ran.isEmpty()
                ? T.t("Last run: nothing has run yet in this session, so there is nothing to show about what the mode changed.")
                : T.t("Last run:") + " " + String.join(" | ", ran));
        last.getStyleClass().add("metric-note");
        last.setWrapText(true);

        c.setBody(new VBox(8, note, aggressive, priority, memory, restore, priv, last));
        return c;
    }

    private Card restoreCard() {
        Card c = new Card(T.t("CLOSED AND WAITING TO COME BACK")).withAccentBar();
        Button now = new Button(T.t("Bring them back now"));
        now.getStyleClass().add("primary-button");
        now.setOnAction(e -> {
            List<String> lines = ctx.gaming.restoreClosed();
            ctx.notifications.info(T.t("Restore"), String.join(" ", lines));
            refreshRestore();
        });
        c.headerRight(now);
        Label note = new Label(T.t("Each entry is started again as the same executable with the same arguments. Window position and anything open inside it are not restored: no API this app can use puts another program's windows back where they were, and it does not pretend otherwise."));
        note.getStyleClass().add("metric-note");
        note.setWrapText(true);
        Label restart = new Label(ctx.restartSelf.report);
        restart.getStyleClass().add("metric-note");
        restart.setWrapText(true);
        Label limits = new Label(com.dsx.gaming.RestartSupport.otherAppsLimits());
        limits.getStyleClass().add("metric-note");
        limits.setWrapText(true);
        c.setBody(new VBox(8, note, restart, limits, restoreRows));
        refreshRestore();
        return c;
    }

    private void refreshRestore() {
        restoreRows.getChildren().clear();
        List<com.dsx.gaming.GamingMode.ClosedApp> pending = ctx.gaming.pendingRestore();
        if (pending.isEmpty()) {
            Label l = new Label(T.t("Nothing closed by this app right now."));
            l.getStyleClass().add("metric-note");
            restoreRows.getChildren().add(l);
            return;
        }
        for (com.dsx.gaming.GamingMode.ClosedApp a : pending) {
            Label l = new Label(a.name + "  -  " + (a.commandLine.isBlank() ? a.command : a.commandLine));
            l.getStyleClass().add("metric-note");
            l.setWrapText(true);
            restoreRows.getChildren().add(l);
        }
    }

    private final VBox windowRows = new VBox(4);

    private Card windowsCard() {
        Card c = new Card(T.t("WINDOWS AND PROCESSES")).withAccentBar();
        Button refresh = new Button(T.t("Refresh window list"));
        refresh.getStyleClass().add("ghost-button");
        refresh.setOnAction(e -> refreshWindows());
        c.headerRight(refresh);
        String why = com.dsx.desktop.WindowManager.unavailableReason();
        Label note = new Label(why.isEmpty()
                ? T.t("Every visible window, with the three things you can ask of it: bring it to the front, minimise it, or ask it to close. A close is a normal request to the application, never a kill.")
                : why);
        note.getStyleClass().add("metric-note");
        note.setWrapText(true);
        c.setBody(new VBox(8, note, windowRows));
        refreshWindows();
        return c;
    }

    private void refreshWindows() {
        windowRows.getChildren().clear();
        if (!com.dsx.desktop.WindowManager.available()) return;
        List<com.dsx.desktop.WindowManager.Win> wins = com.dsx.desktop.WindowManager.list();
        if (wins.isEmpty()) {
            Label l = new Label(T.t("The window tool answered but listed no windows."));
            l.getStyleClass().add("metric-note");
            windowRows.getChildren().add(l);
            return;
        }
        int shown = 0;
        for (com.dsx.desktop.WindowManager.Win w : wins) {
            if (shown++ >= 20) break;
            javafx.scene.layout.FlowPane row = new javafx.scene.layout.FlowPane(8, 6);
            row.setAlignment(Pos.CENTER_LEFT);
            Label l = new Label(w.line());
            l.getStyleClass().add("metric-note");
            l.setWrapText(true);
            l.setMinWidth(320);
            Button front = new Button(T.t("Front"));
            front.getStyleClass().add("ghost-button");
            front.setOnAction(e -> ctx.notifications.info(T.t("Window"), com.dsx.desktop.WindowManager.focus(w)));
            Button min = new Button(T.t("Minimise"));
            min.getStyleClass().add("ghost-button");
            min.setOnAction(e -> { ctx.notifications.info(T.t("Window"), com.dsx.desktop.WindowManager.minimize(w)); refreshWindows(); });
            Button close = new Button(T.t("Close"));
            close.getStyleClass().addAll("ghost-button", "danger-button");
            close.setOnAction(e -> {
                Alert a = new Alert(Alert.AlertType.CONFIRMATION,
                        T.fmt("Ask {0} to close? Unsaved work in it may be lost.", w.title),
                        ButtonType.CANCEL, ButtonType.OK);
                a.initOwner(shell.stage());
                a.setHeaderText(T.t("Close window"));
                a.showAndWait().ifPresent(bt -> {
                    if (bt == ButtonType.OK) { ctx.notifications.info(T.t("Window"), com.dsx.desktop.WindowManager.close(w)); refreshWindows(); }
                });
            });
            row.getChildren().addAll(l, front, min, close);
            windowRows.getChildren().add(row);
        }
    }
}

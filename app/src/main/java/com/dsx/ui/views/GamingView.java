package com.dsx.ui.views;

import com.dsx.i18n.T;

import com.dsx.core.Log;
import com.dsx.core.PlatformInfo;
import com.dsx.gaming.GameDetector;
import com.dsx.gaming.GamingMode;
import com.dsx.ui.AppContext;
import com.dsx.ui.Shell;
import com.dsx.ui.View;
import com.dsx.ui.components.Card;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.util.Duration;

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

    public GamingView(AppContext ctx, Shell shell) {
        this.ctx = ctx;
        this.shell = shell;
        root.setFitToWidth(true);
        content.setPadding(new Insets(18, 20, 26, 20));
        root.setContent(content);
    }

    @Override public String id() { return "gaming"; }
    @Override public String title() { return "Gaming Mode"; }
    @Override public Node node() { return root; }

    @Override
    public void onShow() {
        if (!built) build();
        poll = new Timeline(new KeyFrame(Duration.seconds(4), e -> refreshDetection()));
        poll.setCycleCount(Timeline.INDEFINITE);
        poll.play();
        refreshDetection();
        refreshWhitelist();
        refreshMode();
    }

    @Override
    public void onHide() {
        if (poll != null) { poll.stop(); poll = null; }
    }

    private void build() {
        built = true;
        VBox titles = new VBox(2);
        Label t = new Label(T.t("Gaming mode"));
        t.getStyleClass().add("section-title");
        Label sub = new Label(T.t("Detects a fullscreen game where the operating system allows it, applies your profile, and restores everything when it ends."));
        sub.getStyleClass().add("section-sub");
        sub.setWrapText(true);
        titles.getChildren().addAll(t, sub);
        content.getChildren().addAll(titles, statusCard(), profileCard(), appsCard(), limitsCard());
    }

    private Card statusCard() {
        Card c = new Card(T.t("STATUS AND DETECTION")).withAccentBar();
        modeLabel.getStyleClass().add("metric-value");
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

        CheckBox auto = new CheckBox(T.t("Detect automatically (checks every 4 seconds while this page is open)"));
        auto.setSelected(ctx.settings.getBool("gaming.autoDetect", false));
        auto.setOnAction(e -> {
            ctx.settings.set("gaming.autoDetect", auto.isSelected());
            ctx.settings.save();
            ctx.notifications.info("Automatic detection " + (auto.isSelected() ? "on" : "off"),
                    auto.isSelected() ? "A fullscreen game starts gaming mode." : "Gaming mode is manual only.");
        });

        Label cap = new Label(T.fmt("Detection support: {0} - {1}",
                T.t(PlatformInfo.label(PlatformInfo.capability("fullscreen.detect"))),
                T.t(PlatformInfo.note("fullscreen.detect"))));
        cap.getStyleClass().add("metric-note");
        cap.setWrapText(true);

        Button refresh = new Button(T.t("Check now"));
        refresh.getStyleClass().add("ghost-button");
        refresh.setOnAction(e -> refreshDetection());

        VBox box = new VBox(8, modeLabel, detectionLabel, cap, new HBox(8, manual, refresh), auto);
        c.setBody(box);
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

        Label note = new Label(T.t("No frame-rate promises. This build measures CPU and memory before and after the mode changes, not frames per second, because it cannot hook a game's renderer."));
        note.getStyleClass().add("metric-note");
        note.setWrapText(true);

        c.setBody(new VBox(8, effects, hideWidgets, notify, note));
        return c;
    }

    private Card appsCard() {
        Card c = new Card(T.t("APPLICATIONS TO CLOSE WHEN A GAME STARTS")).withAccentBar();
        Label note = new Label(T.t("Pick from running applications. Closing is graceful and always asks first. System, security, driver, audio, input and accessibility processes are refused, and anti-cheat is never touched."));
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
            HBox row = new HBox(8);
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
                a.setHeaderText("Close " + name);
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
                "Does not claim frame-rate improvements: it cannot measure FPS without hooking the game.",
                "Reopens previously closed applications only if you ask it to; anything it cannot restore is reported."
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
                    ctx.gaming.activate("fullscreen game detected", d.process);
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
}

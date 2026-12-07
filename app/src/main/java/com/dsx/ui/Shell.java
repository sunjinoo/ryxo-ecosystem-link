package com.dsx.ui;

import com.dsx.core.Log;
import com.dsx.core.PlatformInfo;
import com.dsx.theme.Theme;
import com.dsx.ui.views.*;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Stage;

import java.util.LinkedHashMap;
import java.util.Map;

/** The window: navigation rail, top bar, content area. */
public final class Shell extends BorderPane {
    private final AppContext ctx;
    private final Stage stage;
    private final Map<String, View> views = new LinkedHashMap<>();
    private final StackPane content = new StackPane();
    private final VBox rail = new VBox(2);
    private final ToggleGroup group = new ToggleGroup();
    private final Label themeChip = new Label();
    private final Label osChip = new Label();
    private final Label effectsChip = new Label();

    private String startOverride;

    public void setStartOverride(String v) { this.startOverride = v; }

    public Shell(AppContext ctx, Stage stage) {
        this.ctx = ctx;
        this.stage = stage;

        register(new DashboardView(ctx, this));
        register(new ThemesView(ctx, this));
        register(new StudioView(ctx, this));
        register(new DesktopView(ctx, this));
        register(new GamingView(ctx, this));
        register(new AutomationView(ctx, this));
        register(new PluginsView(ctx, this));
        register(new AssistantView(ctx, this));
        register(new SystemView(ctx));
        register(new SettingsView(ctx, this));
        register(new AboutView(ctx));

        setLeft(buildRail());
        setTop(buildTopBar());
        setCenter(content);
        content.setPadding(new Insets(0));

        String start = startOverride != null ? startOverride : ctx.settings.getString("ui.startView", "dashboard");
        show(views.containsKey(start) ? start : "dashboard");
    }

    private void register(View v) { views.put(v.id(), v); }

    public AppContext context() { return ctx; }

    public Stage stage() { return stage; }

    private VBox buildRail() {
        rail.getStyleClass().add("nav-rail");
        rail.setPrefWidth(214);
        rail.setMinWidth(214);

        VBox brand = new VBox(1);
        Label name = new Label("DESKTOP STUDIO X");
        name.getStyleClass().add("brand-title");
        Label sub = new Label("INFINITY EDITION");
        sub.getStyleClass().add("brand-sub");
        brand.getChildren().addAll(name, sub);
        brand.setPadding(new Insets(2, 8, 16, 8));

        rail.getChildren().add(brand);
        section("MAIN");
        navItem("dashboard", "\u25C8", "Dashboard");
        navItem("themes", "\u25D1", "Theme Engine");
        navItem("studio", "\u25A6", "Visual Studio");
        navItem("desktop", "\u25A4", "Desktop");
        section("SYSTEM");
        navItem("gaming", "\u25B6", "Gaming Mode");
        navItem("automation", "\u21BB", "Automation");
        navItem("plugins", "\u2B22", "Plugins");
        navItem("assistant", "\u2726", "AI Assistant");
        section("INFO");
        navItem("system", "\u25A3", "System Info");
        navItem("settings", "\u2699", "Settings");
        navItem("about", "\u24D8", "About");

        Region spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);
        Label build = new Label("v" + DsxApp.version() + "  " + DsxApp.build());
        build.getStyleClass().add("metric-note");
        build.setPadding(new Insets(8, 8, 2, 8));
        rail.getChildren().addAll(spacer, build);
        return rail;
    }

    private void section(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("nav-section");
        rail.getChildren().add(l);
    }

    private void navItem(String id, String glyph, String text) {
        ToggleButton b = new ToggleButton(text);
        b.setToggleGroup(group);
        b.getStyleClass().add("nav-btn");
        b.setMaxWidth(Double.MAX_VALUE);
        Label icon = new Label(glyph);
        icon.getStyleClass().add("nav-icon");
        b.setGraphic(icon);
        b.setUserData(id);
        b.setOnAction(e -> { b.setSelected(true); show(id); });
        rail.getChildren().add(b);
    }

    private HBox buildTopBar() {
        HBox bar = new HBox(10);
        bar.getStyleClass().add("topbar");
        bar.setAlignment(Pos.CENTER_LEFT);

        Label title = new Label();
        title.getStyleClass().add("brand-title");
        title.setId("topTitle");
        title.setText("Dashboard");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        osChip.getStyleClass().add("chip");
        osChip.setText(PlatformInfo.OS_NAME + " / Java " + PlatformInfo.JAVA_VERSION);
        themeChip.getStyleClass().add("chip");
        effectsChip.getStyleClass().add("chip");

        Button palette = new Button("Change theme");
        palette.getStyleClass().add("ghost-button");
        palette.setOnAction(e -> show("themes"));

        bar.getChildren().addAll(title, spacer, osChip, themeChip, effectsChip, palette);
        this.titleLabel = title;
        return bar;
    }

    private Label titleLabel;

    public void show(String id) {
        View v = views.get(id);
        if (v == null) return;
        View current = (View) content.getProperties().get("current");
        if (current != null) current.onHide();
        content.getProperties().put("current", v);
        Node node = v.node();
        content.getChildren().setAll(node);
        if (!ctx.themeEngine.reduceEffects()) {
            node.setOpacity(0);
            javafx.animation.FadeTransition fade = new javafx.animation.FadeTransition(javafx.util.Duration.millis(180), node);
            fade.setFromValue(0);
            fade.setToValue(1);
            fade.play();
        }
        if (titleLabel != null) titleLabel.setText(v.title());
        v.onShow();
        ctx.settings.set("ui.startView", id);
        for (Node n : rail.getChildren()) {
            if (n instanceof ToggleButton && id.equals(n.getUserData())) ((ToggleButton) n).setSelected(true);
        }
        Log.debug("view shown: " + id);
    }

    public void refreshThemeChips(Theme t) {
        themeChip.setText(t.name);
        effectsChip.setText(ctx.themeEngine.reduceEffects() ? "Effects reduced" : "Effects on");
    }

    public void toggleEffects() {
        boolean v = !ctx.themeEngine.reduceEffects();
        ctx.themeEngine.setReduceEffects(v);
        ctx.settings.set("ui.reduceEffects", v);
        ctx.settings.save();
        refreshThemeChips(ctx.themeEngine.current());
    }
}

package com.dsx.ui;

import com.dsx.i18n.I18n;
import com.dsx.i18n.T;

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
    /**
     * The rail scrolls. It is a fixed-width column of buttons about 844 px tall, so on any window shorter than that the
     * tail - Settings and About among it - used to sit below the bottom edge with no way to reach it, and the wheel did
     * nothing because there was nothing to scroll. Nothing is clipped or dropped: the same buttons are all there, and a
     * window with room still shows the whole column without a scrollbar.
     */
    private final ScrollPane railScroll = new ScrollPane();
    /** The same navigation, laid out along an edge when a skin asks for a bar there. */
    /** Wraps to a second row when a narrow window cannot hold every label; a bar that cuts its own labels is worse than a tall one. */
    private final javafx.scene.layout.FlowPane navBar = new javafx.scene.layout.FlowPane(6, 6);
    /** The top bar, plus the navigation bar under it when a skin asks for the navigation along the top edge. */
    private final javafx.scene.layout.VBox topSlot = new javafx.scene.layout.VBox();
    private final java.util.Map<ToggleButton, Integer> railPositions = new java.util.LinkedHashMap<>();
    /** Where the navigation sits: 0 the side rail, 1 a bar along the top edge, 2 a bar along the bottom edge. */
    private int navPosition;
    private final ToggleGroup group = new ToggleGroup();
    private final Label themeChip = new Label();
    private final Label osChip = new Label();
    private final Label effectsChip = new Label();
    private final java.util.List<ToggleButton> navButtons = new java.util.ArrayList<>();
    private final java.util.List<Label> sectionLabels = new java.util.ArrayList<>();
    private String currentViewId = "dashboard";
    private boolean navCollapsed;
    /** The grid the current section's items go into, created by section() and replaced by the next one. */
    private javafx.scene.layout.TilePane navSection;
    private Label brandName, brandSub;

    private String startOverride;
    private VBox centerBox;

    /** The arrangement the window is wearing. Arrangement only: colours stay with the skin. */
    private Layout layout = Layout.standard();
    /** The second page pane, the four grid cells and the inspector column. Built by applyLayout, filled by refreshPanes. */
    private final StackPane secondPane = new StackPane();
    private final java.util.List<StackPane> gridCells = new java.util.ArrayList<>();
    private VBox inspector;
    /** Pages that have already been told they are on screen in a pane, so a pane does not re-run a page's refresh. */
    private final java.util.Set<String> paneShown = new java.util.HashSet<>();
    private MenuButton layoutMenu;
    private Button navToggle;

    public void setStartOverride(String v) { this.startOverride = v; }

    public Shell(AppContext ctx, Stage stage) {
        this.ctx = ctx;
        this.stage = stage;
        // a skin change repaints the open view, so its accent text follows the new identity immediately
        ctx.appSkins.addListener(sk -> javafx.application.Platform.runLater(() -> {
            for (javafx.scene.Node n : content.getChildren()) {
                SkinText.paint(n, ctx.appSkins.current(), ctx.appSkins.darkMode());
            }
        }));

        register(new DashboardView(ctx, this));
        register(new ThemesView(ctx, this));
        // The Theme Studio is the advanced surface and ships in Infinity only; the editor card on the Themes page
        // stays in every edition.
        registerOptional("com.dsx.ui.views.ThemeStudioView");
        register(new SkinLibraryView(ctx, this));
        register(new com.dsx.ui.views.ChromeView(ctx, this));
        register(new FilesView(ctx, this));
        registerOptional("com.dsx.ui.views.StudioView");
        registerOptional("com.dsx.ui.views.IconStudioView");
        registerOptional("com.dsx.ui.views.DesktopView");
        registerOptional("com.dsx.ui.views.WidgetStudioView");
        registerOptional("com.dsx.ui.views.IntegrationView");
        // The assistant is a page in every edition now, linked or not: its built-in engines need no link and no network.
        // The link itself is asked through LinkStatus, which answers "not linked" in the editions cut without it, so
        // nothing here touches the linking class while starting up. The answer is a startup line in the log, and the
        // page asks again for itself whenever it is drawn.
        com.dsx.core.Log.info("assistant: RYXO AI "
                + (com.dsx.integration.LinkStatus.linked("desktop", com.dsx.components.Editions.activeId(),
                        com.dsx.ui.DsxApp.version()) ? "linked" : "not linked")
                + " at startup; the built-in engines answer either way");
        String codeProblem = com.dsx.integration.LinkStatus.codeProblem();
        if (!codeProblem.isBlank()) com.dsx.core.Log.warn("ecosystem link: " + codeProblem);
        registerOptional("com.dsx.ui.views.AssistantView");
        registerOptional("com.dsx.ui.views.MonitorsView");
        // Hardware monitoring is in every edition: Lite, Max and Infinity all carry it, so it is registered rather
        // than looked up, and no edition can cut it out of the package without failing this line at build time.
        register(new com.dsx.ui.views.HardwareView(ctx, this));
        registerOptional("com.dsx.ui.views.GamingView");
        registerOptional("com.dsx.ui.views.AutomationView");
        registerOptional("com.dsx.ui.views.ClipboardView");
        registerOptional("com.dsx.ui.views.StartXView");
        registerOptional("com.dsx.ui.views.LauncherView");
        registerOptional("com.dsx.ui.views.ProfilesView");
        registerOptional("com.dsx.ui.views.RecoveryView");
        registerOptional("com.dsx.ui.views.ModForgeView");
        register(new SystemView(ctx));
        register(new SettingsView(ctx, this));
        register(new AboutView(ctx));

        setLeft(wrapRail(buildRail()));
        topSlot.getChildren().add(buildTopBar());
        setTop(topSlot);
        centerBox = new VBox();
        // The page, with the search results as a panel over it. An overlay inside the page rather than a popup window:
        // a popup is its own window with no stylesheet of ours, which left the results as unstyled text floating over
        // the page, and on a session without a window manager it could be drawn behind the window it belonged to.
        searchPanel.setVisible(false);
        searchPanel.setManaged(false);
        searchPanel.setMaxWidth(430);
        searchPanel.setMaxHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
        pageStack.getChildren().addAll(content, searchPanel);
        javafx.scene.layout.StackPane.setAlignment(searchPanel, Pos.TOP_LEFT);
        javafx.scene.layout.StackPane.setMargin(searchPanel, new Insets(6, 0, 0, 180));
        VBox.setVgrow(pageStack, Priority.ALWAYS);
        centerBox.getChildren().add(pageStack);
        setCenter(centerBox);
        content.setPadding(new Insets(0));
        // the page surface: the area the panels sit on, which the desktop-area part restyles
        content.getStyleClass().add("page-surface");

        I18n.onChange(l -> { relabel(); refreshThemeChips(ctx.themeEngine.current()); applyLanguageDirection(); });

        // the navigation can sit in the side rail, along the top edge or along the bottom edge; a skin's own form
        // decides that, and a theme's taskbar part decides it for the skins that do not ask for a bar themselves
        ctx.themeEngine.addListener(t -> javafx.application.Platform.runLater(this::applyNavPositionForCurrent));
        ctx.appSkins.addListener(sk -> javafx.application.Platform.runLater(this::applyNavPositionForCurrent));
        applyNavPositionForCurrent();

        String saved = ctx.settings.getString("ui.startView", "dashboard");
        String start = startOverride != null ? startOverride : saved;
        if (!views.containsKey(start)) {
            if (startOverride == null) {
                // silent on purpose: a page an edition does not carry is not a fault the person has to dismiss
                com.dsx.core.Log.info("the saved page " + start + " is not in this build, opening the dashboard");
            }
            start = "dashboard";
        }
        show(start);
        refreshNotices();
        setLayout(Layout.byId(com.dsx.core.BuildFlags.ownProperty("dsx.layout",
                ctx.settings.getString("ui.layout", Layout.standard().id()))));
        javafx.application.Platform.runLater(this::applyLanguageDirection);
    }

    /** Which capability a page needs. A page whose capability the build does not carry is never registered. */
    private static final java.util.Map<String, String> PAGE_CAPABILITY = java.util.Map.of(
            "gaming", "gaming",
            "iconstudio", "icon-studio",
            "modforge", "mod-forge",
            "integration", "desktop-bridge",
            "widgetstudio", "widget-studio",
            "studio", "widget-studio");

    /** Registers a page this build may not carry; a missing class is not an error, it is the edition. */
    private void registerOptional(String className) {
        View v = com.dsx.ui.views.OptionalViews.create(className, ctx, this);
        if (v != null) register(v);
    }

    /** Every page this shell holds, so a check can walk the real pages instead of a list of names kept elsewhere. */
    public java.util.Collection<View> pages() { return views.values(); }

    private void register(View v) {
        String cap = PAGE_CAPABILITY.get(v.id());
        if (cap != null && !com.dsx.components.Editions.has(cap)) return;
        views.put(v.id(), v);
        // Every page rebuilds its own labels when the language changes; the rail is not the only text on screen.
        com.dsx.i18n.I18n.onChange(lang -> {
            try { v.onLanguage(); } catch (Throwable t) { com.dsx.core.Log.error("a page could not rebuild its labels", t); }
            // the page has just rebuilt itself in the new language, so its inputs are new nodes with no names
            try { AccessibleNames.name(v.node()); } catch (Throwable t) { com.dsx.core.Log.error("a page could not be re-named", t); }
        });
    }

    private void refreshNotices() {
        centerBox.getChildren().removeIf(n -> n.getStyleClass().contains("notice-bar"));
        if (inspector != null) inspector.getChildren().removeIf(n -> n.getStyleClass().contains("notice-bar"));
        if (ctx.notices.isEmpty()) return;
        if (inspector != null) inspector.getChildren().add(2, buildNoticeBar());
        else centerBox.getChildren().add(0, buildNoticeBar());
    }

    /** One line per thing the app had to change on the way in, dismissible. */
    private Node buildNoticeBar() {
        VBox box = new VBox(4);
        box.getStyleClass().add("notice-bar");
        box.setPadding(new Insets(8, 14, 8, 14));
        for (String text : ctx.notices) {
            HBox row = new HBox(10);
            row.setAlignment(Pos.CENTER_LEFT);
            Label l = new Label(text);
            l.setWrapText(true);
            l.getStyleClass().add("notice-text");
            HBox.setHgrow(l, Priority.ALWAYS);
            Button x = new Button(T.t("Dismiss"));
            x.getStyleClass().add("notice-dismiss");
            x.setOnAction(e -> box.getChildren().remove(row));
            row.getChildren().addAll(l, x);
            box.getChildren().add(row);
        }
        return box;
    }

    /**
     * Kept for the theme's own taskbar part, and no longer moves anything: the navigation does not go to the bottom
     * edge, so a theme asking for a bottom taskbar gets the side rail like every other theme.
     */
    public void applyTaskbarPosition(boolean bottom) {
        applyNavPosition(0);
    }

    /**
     * Where the current skin and theme want the navigation. A skin that names the top rail gets it; every other skin,
     * including the ones that ask for a bar along the bottom, keeps the side rail.
     *
     * <p>The bottom bar is gone on purpose. It was a permanent strip across the foot of the window carrying five or six
     * buttons that opened pages, it sat under every page whether or not the page wanted it, and the person asked for it
     * to go: on a desktop the foot of the window belongs to the surface, not to a menu. A skin that declared
     * BAR_BOTTOM still declares it - the skins are data and are left as they are - but the navigation no longer obeys
     * that part of the declaration, so no skin can bring the bar back.
     */
    private void applyNavPositionForCurrent() {
        com.dsx.appskin.AppSkin sk = ctx.appSkins.current();
        com.dsx.appskin.AppSkin.LayoutForm form = sk == null ? null : sk.layoutForm;
        if (form == com.dsx.appskin.AppSkin.LayoutForm.RAIL_TOP) {
            applyNavPosition(1);
        } else {
            applyNavPosition(0);
        }
    }

    /**
     * Moves the navigation between the side rail and a bar along the top or the bottom edge. The same buttons, the same
     * selection; only where they sit changes. The brand and the section headings stay with the rail, so nothing is
     * invented to fill a bar.
     */
    public void applyNavPosition(int where) {
        // 2 is the bottom bar, which no longer exists: a caller that still asks for it gets the side rail
        if (where == 2) where = 0;
        if (where == navPosition) return;
        navPosition = where;
        // take every button out of wherever it sits now, remembering its place in the rail
        railPositions.clear();
        for (ToggleButton b : navButtons) {
            int idx = rail.getChildren().indexOf(b);
            if (idx >= 0) {
                railPositions.put(b, idx);
                rail.getChildren().remove(idx);
            }
        }
        navBar.getChildren().clear();
        if (where == 0 || where == 3) {
            topSlot.getChildren().remove(navBar);
            setBottom(null);
            setLeft(null);
            setRight(null);
            for (ToggleButton b : navButtons) {
                b.getStyleClass().remove("nav-btn-bottom");
                b.setMaxWidth(Double.MAX_VALUE);
                Integer idx = railPositions.get(b);
                if (idx == null || idx > rail.getChildren().size()) rail.getChildren().add(b);
                else rail.getChildren().add(idx, b);
            }
            railPositions.clear();
            if (where == 3) setRight(railScroll); else setLeft(railScroll);
            return;
        }
        if (where == 4) {
            // the navigation is not on screen; its buttons stay in the rail, which is simply not attached, so every
            // other arrangement can take them back without rebuilding one
            topSlot.getChildren().remove(navBar);
            setBottom(null);
            setLeft(null);
            setRight(null);
            for (ToggleButton b : navButtons) if (!rail.getChildren().contains(b)) rail.getChildren().add(b);
            railPositions.clear();
            return;
        }
        navBar.getStyleClass().removeAll("taskbar-top", "taskbar-bottom");
        navBar.getStyleClass().add(where == 1 ? "taskbar-top" : "taskbar-bottom");
        navBar.setPadding(new Insets(6, 10, 6, 10));
        navBar.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        navBar.setPrefWrapLength(600);
        for (ToggleButton b : navButtons) {
            if (!b.getStyleClass().contains("nav-btn-bottom")) b.getStyleClass().add("nav-btn-bottom");
            // in the rail each button stretches to the rail's width; in a bar that would squeeze every label down to
            // an ellipsis, so the bar gives each button exactly the width its text needs
            b.setMinWidth(Region.USE_PREF_SIZE);
            b.setMaxWidth(Region.USE_PREF_SIZE);
            navBar.getChildren().add(b);
        }
        setLeft(null);
        if (where == 1) {
            setBottom(null);
            if (!topSlot.getChildren().contains(navBar)) topSlot.getChildren().add(navBar);
        } else {
            topSlot.getChildren().remove(navBar);
            setBottom(navBar);
        }
    }

    /**
     * Puts the rail in a scroll pane that looks like no scroll pane: no frame, no background of its own, no horizontal
     * bar, and the rail's gradient still reaching the bottom edge. The content is held at least as tall as the viewport
     * so a tall window still has the build line at the foot of the rail rather than floating under About.
     */
    private ScrollPane wrapRail(VBox rail) {
        railScroll.setContent(rail);
        railScroll.setFitToWidth(true);
        railScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        railScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        railScroll.setPannable(true);
        railScroll.getStyleClass().add("nav-scroll");
        // The rail takes focus itself, so a wheel or a key press reaches it even when nothing inside it holds focus.
        // Windows never scrolled the rail: the only movement there would have come from the focus system bringing a
        // selected button into view, and with no focus owner inside the pane that never happened.
        railScroll.setFocusTraversable(true);
        railScroll.addEventFilter(javafx.scene.input.MouseEvent.MOUSE_PRESSED, e -> {
            javafx.scene.Scene sc = railScroll.getScene();
            javafx.scene.Node owner = sc == null ? null : sc.getFocusOwner();
            if (owner == null || !isInside(railScroll, owner)) railScroll.requestFocus();
        });
        railScroll.setPrefWidth(228);
        railScroll.setMinWidth(228);
        railScroll.setMaxWidth(228);
        rail.minHeightProperty().bind(javafx.beans.binding.Bindings.createDoubleBinding(
                () -> Math.max(0, railScroll.getViewportBounds().getHeight()), railScroll.viewportBoundsProperty()));
        // The wheel is handled here, on the pane, as a filter over its own children. The runner measured the pane
        // reporting itself vertically scrollable at 0 percent while three wheel notches over the rail moved nothing, so
        // the rail does not rely on the default wheel path: a notch moves a third of a viewport, and the event is
        // consumed so nothing behind the rail sees it too.
        // The keyboard scrolls the rail as well. The wheel never reached this pane on Windows, so a user whose selected
        // item is below the fold could not reach Settings at all; a rail that answers the keyboard cannot strand anyone,
        // and reaching the page by keyboard is part of the requirement rather than a way around the wheel.
        railScroll.addEventFilter(javafx.scene.input.KeyEvent.KEY_PRESSED, e -> {
            double view = railScroll.getViewportBounds().getHeight();
            double range = rail.getLayoutBounds().getHeight() - view;
            if (range <= 0) return;
            double step = Math.max(40, view * 0.33);
            Double move = switch (e.getCode()) {
                case UP -> -step;
                case DOWN -> step;
                case PAGE_UP -> -view * 0.9;
                case PAGE_DOWN -> view * 0.9;
                case HOME -> -range;
                case END -> range;
                default -> null;
            };
            if (move == null) return;
            double before = railScroll.getVvalue();
            double v = before + move / range;
            railScroll.setVvalue(Math.max(0, Math.min(1, v)));
            Log.info("RAILKEY " + e.getCode() + " range=" + Math.round(range) + " vvalue " + fmt(before)
                    + " -> " + fmt(railScroll.getVvalue()));
            e.consume();
        });
        // Tab reaches the rail: the pane is in the traversal order and takes focus, and the arrival is logged so a run
        // can show it rather than assume it. Tab itself is not consumed, so the rest of the window keeps its order.
        // Whether the rail holds the keyboard is asked of the focus owner and whether it sits inside the pane, not of
        // the pane's own focused flag: the pane held the keyboard only at startup, and every real stop inside the rail is
        // one of its buttons, so the old line said "lost" as soon as a button took focus and "gained" never. DsxApp
        // watches the scene's focus owner and calls railFocusChanged; this class owns the geometry, so it answers.
        railScroll.setFocusTraversable(true);
        // A resize changes what is visible; the selected item stays visible after it, not only when it is chosen.
        // The geometry line follows the viewport; the reveal does not. A wheel step changes the viewport bounds, and the
        // reveal then scrolled the rail back to the selected item after every notch: Max at 1366x768 read 0.403 to 0.627
        // three times in a row while the user was trying to reach Settings. The reveal answers a selection change, the
        // rail gaining focus and startup, and nothing else.
        railScroll.viewportBoundsProperty().addListener((o, was, now) ->
                dumpRail("viewport " + Math.round(now.getWidth()) + "x" + Math.round(now.getHeight())));
        railScroll.addEventFilter(javafx.scene.input.ScrollEvent.SCROLL, e -> {
            double dy = e.getDeltaY();
            // TEMPORARY DIAGNOSTIC (rev 26): every wheel event that reaches this pane, and what the pane did with it.
            double before = railScroll.getVvalue();
            double content = rail.getLayoutBounds().getHeight();
            double view = railScroll.getViewportBounds().getHeight();
            double range = content - view;
            Log.info("RAILWHEEL filter ran: deltaY=" + dy + " target="
                    + (e.getTarget() == null ? "null" : e.getTarget().getClass().getSimpleName())
                    + " content=" + Math.round(content) + " viewport=" + Math.round(view)
                    + " range=" + Math.round(range) + " vvalue " + fmt(before) + " vmax=" + fmt(railScroll.getVmax()));
            if (dy != 0 && range > 0) {
                double v = before + (dy < 0 ? 1 : -1) * wheelStep(dy, view, range) / range;
                railScroll.setVvalue(Math.max(0, Math.min(1, v)));
            }
            Log.info("RAILWHEEL after: vvalue " + fmt(before) + " -> " + fmt(railScroll.getVvalue()));
            e.consume();
        });
        return railScroll;
    }

    /** Never true: the navigation has no bottom bar any more. Kept because callers ask. */
    public boolean taskbarAtBottom() { return false; }

    public AppContext context() { return ctx; }

    public Stage stage() { return stage; }

    /**
     * Brings the app window back into use: restored if it is minimised, shown if it was closed to the tray, then in
     * front and focused. A click on a dock item on the desktop layer is a person opening the app, not only switching
     * which page is current.
     */
    public void bringForward() { com.dsx.ui.DsxApp.bringForward(stage); }

    private VBox buildRail() {
        rail.getStyleClass().add("nav-rail");
        // the scroll pane owns the width now; the rail fills it, and gives up width to the scrollbar when one appears
        rail.setPrefWidth(228);
        rail.setMinWidth(0);

        VBox brand = new VBox(1);
        Label name = new Label("Ryxo");
        name.getStyleClass().add("brand-title");
        brandName = name;
        Label sub = new Label(T.t(com.dsx.components.Editions.activeName().toUpperCase(java.util.Locale.ROOT) + " EDITION"));
        brandSub = sub;
        sub.getStyleClass().add("brand-sub");
        // the same record the installer and the page read, in the short form that fits a 200px rail
        Label rights = new Label(com.dsx.core.Credits.shortLine());
        rights.getStyleClass().add("metric-note");
        rights.setPadding(new Insets(3, 0, 0, 0));
        brand.getChildren().addAll(name, rights);
        // A capture run must not put an edition name into a picture that a build of another edition will show on
        // screen. With dsx.captureNoEdition set, the rail draws the product and the copyright line only, in the same
        // places; every other run adds the edition line exactly as before.
        if (!Boolean.getBoolean("dsx.captureNoEdition")) brand.getChildren().add(1, sub);
        brand.setPadding(new Insets(2, 8, 16, 8));

        rail.getChildren().add(brand);
        section("nav.main");
        navItem("dashboard", "\u25C8", "nav.dashboard");
        // Skins are a place a person goes to, not a switch buried in Settings: the gallery is one press from the
        // rail. navItem already refuses an entry whose page this edition was cut without, so a build that carries
        // no skin library shows nothing here rather than a button that does nothing.
        navItem("skins", "\u25D0", "nav.skins");
        // The Theme Studio is an Infinity-only page: the rail carries it only where the class was packaged.
        boolean hasThemeStudio;
        try {
            Class.forName("com.dsx.ui.views.ThemeStudioView");
            hasThemeStudio = true;
        } catch (Throwable t) {
            hasThemeStudio = false;
        }
        navItem("studio", "\u25A6", "nav.studio");
        navItem("iconstudio", "\u25A3", "nav.iconstudio");
        navItem("desktop", "\u25A4", "nav.desktop");
        navItem("chrome", "\u25A2", "nav.chrome");
        navItem("files", "\u25A4", "nav.files");
        navItem("widgetstudio", "\u25C6", "nav.widgetstudio");
        navItem("monitors", "\u25A5", "nav.monitors");
        section("nav.system");
        navItem("gaming", "\u25B6", "nav.gaming");
        navItem("automation", "\u21BB", "nav.automation");
        navItem("clipboard", "\u29C9", "nav.clipboard");
        navItem("startx", "\u2630", "nav.startx");
        navItem("launcher", "\u2318", "nav.launcher");
        navItem("profiles", "\u25C9", "nav.profiles");
        navItem("recovery", "\u21BA", "nav.recovery");
        navItem("assistant", "\u2726", "nav.assistant");
        section("nav.info");
        navItem("system", "\u25A3", "nav.systeminfo");
        navItem("settings", "\u2699", "nav.settings");
        navItem("about", "\u24D8", "nav.about");

        Region spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);
        Label build = new Label("v" + DsxApp.version() + "  " + com.dsx.components.Editions.activeName());
        build.getStyleClass().add("metric-note");
        build.setPadding(new Insets(8, 8, 2, 8));
        rail.getChildren().addAll(spacer, build);
        return rail;
    }

    /**
     * A section heading, and the two-column grid its items go into.
     *
     * <p>One full-height column of rows does not fit a 1080p screen at the default window size: on the real window the
     * last six items sat below the bottom edge, Settings and About among them, so a person could not open them at all.
     * Two columns of tighter rows fit. The height is not forced with prefHeight on the buttons - the theme's padding is
     * taller than any height small enough to help, and a prefHeight small enough to matter makes every label vanish -
     * so the padding is what changes, in the stylesheet, and the grid is what holds the rows.
     */
    private void section(String key) {
        Label l = new Label(I18n.tr(key));
        l.setUserData(key);
        sectionLabels.add(l);
        l.getStyleClass().add("nav-section");
        rail.getChildren().add(l);
        javafx.scene.layout.TilePane grid = new javafx.scene.layout.TilePane();
        grid.setPrefColumns(2);
        grid.setHgap(6);
        grid.setVgap(4);
        grid.setMaxWidth(Double.MAX_VALUE);
        grid.getStyleClass().add("nav-grid");
        navSection = grid;
        rail.getChildren().add(grid);
    }

    /** Whether the node holding the keyboard sits inside the rail. */
    public boolean railHoldsFocus(javafx.scene.Node focusOwner) {
        return focusOwner != null && isInside(railScroll, focusOwner);
    }

    /** Called when the rail gains the keyboard: the selected item is brought into view, and the arrival is a log line. */
    public void railFocusGained() {
        Log.info("RAILFOCUS gained: the rail has the keyboard; Page Up, Page Down, Home and End move it");
        revealActive();
    }

    /**
     * Explicit traversal between the rail and the page beside it. Tab was pressed nine times on Windows across three
     * editions and four sizes and never once brought the keyboard back to the rail: the pane held it at startup, lost it
     * to the page, and the default traversal never returned. So the ring is stated rather than left to the default:
     * Tab inside the rail moves to the first stop on the page, Shift+Tab on the page's first stop comes back to the
     * selected rail item, and everything else keeps the order JavaFX gives it. Called from the scene filter in DsxApp.
     */
    public boolean railTab(boolean shift, javafx.scene.Node focusOwner) {
        if (navPosition != 0) return false;
        boolean inRail = focusOwner != null && isInside(railScroll, focusOwner);
        if (!shift) {
            if (!inRail) return false;
            ToggleButton target = null;
            for (ToggleButton b : navButtons) if (Boolean.TRUE.equals(b.isSelected())) target = b;
            if (target == null && !navButtons.isEmpty()) target = navButtons.get(0);
            javafx.scene.Node first = firstStop(content);
            if (first == null) return false;
            first.requestFocus();
            Log.info("RAILTAB Tab: left the rail for " + first.getClass().getSimpleName()
                    + (target == null ? "" : " from " + target.getId()));
            return true;
        }
        if (inRail || focusOwner == null) return false;
        javafx.scene.Node first = firstStop(content);
        if (first != null && first != focusOwner) return false;
        ToggleButton target = null;
        for (ToggleButton b : navButtons) if (Boolean.TRUE.equals(b.isSelected())) target = b;
        if (target == null && !navButtons.isEmpty()) target = navButtons.get(0);
        if (target == null) return false;
        target.requestFocus();
        Log.info("RAILTAB Shift+Tab: entered the rail at " + target.getId());
        return true;
    }

    /** The first focusable, visible stop inside a subtree, in scene-graph order. */
    private static javafx.scene.Node firstStop(javafx.scene.Node root) {
        if (root == null) return null;
        if (root.isFocusTraversable() && root.isVisible() && !root.isDisabled() && root.getScene() != null) return root;
        if (root instanceof javafx.scene.Parent p) {
            for (javafx.scene.Node c : p.getChildrenUnmodifiable()) {
                javafx.scene.Node found = firstStop(c);
                if (found != null) return found;
            }
        }
        return null;
    }

    /**
     * Brings the selected item into view through the pane's own scroll position, every time the page changes and once
     * the pane has a height. It does not rely on the focus system or on the default scroll-into-view path: on Windows
     * the rail never moved and Settings sat below the bottom edge at every size the runner tried, while on Linux the
     * only movement came from JavaFX scrolling a focused button into view.
     */
    public void revealActive() {
        if (navPosition != 0) return;
        ToggleButton target = null;
        for (ToggleButton b : navButtons) {
            if (currentViewId != null && currentViewId.equals(b.getUserData())) { target = b; break; }
        }
        if (target == null) return;
        final ToggleButton b = target;
        javafx.application.Platform.runLater(() -> {
            try {
                double view = railScroll.getViewportBounds().getHeight();
                double content = rail.getLayoutBounds().getHeight();
                double range = content - view;
                if (range <= 1 || view <= 0) {
                    Log.info("RAILREVEAL " + currentViewId + " nothing to scroll: viewport=" + Math.round(view)
                            + " content=" + Math.round(content) + " range=" + Math.round(range));
                    return;
                }
                double top = b.getBoundsInParent().getMinY();
                double bottom = b.getBoundsInParent().getMaxY();
                double margin = 12;
                double offset = railScroll.getVvalue() * range;
                double next = offset;
                if (top - margin < offset) next = Math.max(0, top - margin);
                else if (bottom + margin > offset + view) next = Math.min(range, bottom + margin - view);
                if (Math.abs(next - offset) > 0.5) railScroll.setVvalue(next / range);
                Log.info("RAILREVEAL " + currentViewId + " itemY=" + Math.round(top) + ".." + Math.round(bottom)
                        + " offset " + Math.round(offset) + " -> " + Math.round(next)
                        + " of " + Math.round(range) + " vvalue=" + fmt(railScroll.getVvalue()));
            } catch (Throwable t) {
                Log.warn("RAILREVEAL " + currentViewId + " failed: " + t);
            }
        });
    }

    /**
     * How far one wheel notch moves the rail, in pixels. Proportional to the notch, so a gentle turn moves a little and a
     * hard one moves more, and bounded by the viewport so one notch can never be a whole page. It is deliberately not
     * clamped to the scroll range: when the range is smaller than a page, clamping made a single notch take the rail
     * from the top to the bottom, which is what the runner measured at 1280x800 (vvalue 0.000 to 1.000 in one click).
     */
    private static double wheelStep(double deltaY, double view, double range) {
        double notches = Math.abs(deltaY) / 40.0;
        double step = notches * Math.max(40, Math.min(90, view * 0.10));
        return Math.max(8, Math.min(step, range));
    }

    /**
     * The second way into the rail: a wheel event that reached this window while the pointer sat over the rail but was
     * aimed at something else. The pane's own filter only sees events targeted inside it, and a window layer over the
     * rail would take them instead. Same step as the filter, so the two paths cannot disagree.
     */
    public boolean railWheelFallback(double deltaY, double sceneX, double sceneY) {
        return railWheelFallback(deltaY, sceneX, sceneY, null);
    }

    /**
     * The same, told what received the event. When the target is inside the pane, the pane's own filter owns the event
     * and this returns false: on Windows the scene filter runs before the pane's, so the old version moved the pane by a
     * whole range first and the pane's filter then had nothing left to do, which read in the log as the fallback being
     * the only path that worked.
     */
    public boolean railWheelFallback(double deltaY, double sceneX, double sceneY, javafx.event.EventTarget target) {
        if (navPosition != 0 || deltaY == 0) return false;
        if (target instanceof javafx.scene.Node n && isInside(railScroll, n)) return false;
        javafx.geometry.Bounds b = railScroll.localToScene(railScroll.getBoundsInLocal());
        if (!b.contains(sceneX, sceneY)) return false;
        double view = railScroll.getViewportBounds().getHeight();
        double range = rail.getLayoutBounds().getHeight() - view;
        if (range <= 0) return false;
        double before = railScroll.getVvalue();
        double v = before + (deltaY < 0 ? 1 : -1) * wheelStep(deltaY, view, range) / range;
        railScroll.setVvalue(Math.max(0, Math.min(1, v)));
        Log.info("RAILWHEEL fallback: deltaY=" + deltaY + " at x=" + Math.round(sceneX) + " y=" + Math.round(sceneY)
                + " range=" + Math.round(range) + " vvalue " + fmt(before) + " -> " + fmt(railScroll.getVvalue()));
        return true;
    }

    private static boolean isInside(javafx.scene.Node ancestor, javafx.scene.Node n) {
        for (javafx.scene.Node p = n; p != null; p = p.getParent()) if (p == ancestor) return true;
        return false;
    }

    /**
     * TEMPORARY DIAGNOSTIC (rev 26). One line per fact the next Windows run needs: whether the items really are the
     * scroll pane's content, how tall that content is against the viewport, what the pane's scroll range is, and where
     * the last navigation button sits in the window. Called at startup, again after two seconds, and after each wheel.
     */
    public void dumpRail(String when) {
        try {
            javafx.scene.Node content = railScroll.getContent();
            javafx.geometry.Bounds view = railScroll.getViewportBounds();
            javafx.geometry.Bounds last = null;
            if (!navButtons.isEmpty()) {
                javafx.scene.control.ToggleButton b = navButtons.get(navButtons.size() - 1);
                last = b.localToScene(b.getLayoutBounds());
            }
            // Where the navigation actually is, and whether it has been laid out at all. The widths above are the rail's
            // own and say nothing about the slot: a line reading "paneWidth=228 leftOfShellIsPane=true" was true while
            // the navigation was drawn along the bottom edge, which is how an evidence run recorded the wrong picture.
            javafx.scene.Node holder = navButtons.isEmpty() ? null : navButtons.get(0).getParent();
            String slot = holder == navBar ? (navPosition == 1 ? "top" : "bottom")
                    : holder == rail ? (getLeft() == railScroll ? "left" : "detached-from-left")
                    : holder == null ? "no-navigation" : "elsewhere:" + holder.getClass().getSimpleName();
            javafx.geometry.Bounds paneScene = railScroll.localToScene(railScroll.getBoundsInLocal());
            boolean laidOut = railScroll.getScene() != null && railScroll.getWidth() > 0;
            Log.info("RAILGEOM " + when
                    + " contentClass=" + (content == null ? "null" : content.getClass().getSimpleName())
                    + " contentChildren=" + (content instanceof javafx.scene.Parent p ? p.getChildrenUnmodifiable().size() : -1)
                    + " railChildren=" + rail.getChildren().size()
                    + " navButtons=" + navButtons.size()
                    + " contentHeight=" + (content == null ? -1 : Math.round(content.getLayoutBounds().getHeight()))
                    + " viewportHeight=" + Math.round(view.getHeight())
                    + " vvalue=" + fmt(railScroll.getVvalue()) + " vmax=" + fmt(railScroll.getVmax())
                    + " fitToWidth=" + railScroll.isFitToWidth() + " fitToHeight=" + railScroll.isFitToHeight()
                    + " leftOfShellIsPane=" + (getLeft() == railScroll)
                    + " lastNavItemY=" + (last == null ? -1 : Math.round(last.getMinY()) + ".." + Math.round(last.getMaxY()))
                    + " sceneHeight=" + Math.round(getScene() == null ? -1 : getScene().getHeight())
                    + " sceneWidth=" + Math.round(getScene() == null ? -1 : getScene().getWidth())
                    + " railInScene=" + (rail.getScene() != null)
                    + " railWidth=" + Math.round(rail.getWidth())
                    + " paneWidth=" + Math.round(railScroll.getWidth())
                    + " railVisible=" + rail.isVisible()
                    + " paneScrollY=" + Math.round(railScroll.getViewportBounds().getMinY())
                    + " navInViewport=" + navInViewport()
                    + " slot=" + slot
                    + " paneSceneX=" + Math.round(paneScene.getMinX()) + ".." + Math.round(paneScene.getMaxX())
                    + " paneSceneY=" + Math.round(paneScene.getMinY()) + ".." + Math.round(paneScene.getMaxY())
                    + " shellWidth=" + Math.round(getWidth()) + " shellHeight=" + Math.round(getHeight())
                    + (laidOut ? "" : " NOT-LAID-OUT-YET: this line was taken before the shell was laid out, so the"
                            + " widths and bounds above are not what is drawn"));
        } catch (Throwable t) {
            Log.warn("RAILGEOM " + when + " failed: " + t);
        }
    }

    /**
     * How many navigation buttons are inside the pane's visible rectangle. An accessibility tree that reports no
     * sidebar buttons at all is a different defect from a rail whose buttons are all scrolled out of sight, and this
     * number tells the two apart.
     */
    private int navInViewport() {
        javafx.geometry.Bounds view = railScroll.localToScene(railScroll.getBoundsInLocal());
        int n = 0;
        for (ToggleButton b : navButtons) {
            javafx.geometry.Bounds bb = b.localToScene(b.getLayoutBounds());
            if (bb.getMaxY() > view.getMinY() && bb.getMinY() < view.getMaxY()) n++;
        }
        return n;
    }

    private static String fmt(double d) {
        return String.format(java.util.Locale.ROOT, "%.3f", d);
    }

    private void navItem(String id, String glyph, String key) {
        String cap = PAGE_CAPABILITY.get(id);
        if (cap != null && !com.dsx.components.Editions.has(cap)) return;
        // The other half of the same rule: an edition can be cut without a page even when its capability is in the
        // build. Offering that page would be a button that does nothing when it is pressed.
        if (!views.containsKey(id)) return;
        ToggleButton b = new ToggleButton(I18n.tr(key));
        b.setUserData(key);
        b.setToggleGroup(group);
        b.getStyleClass().add("nav-btn");
        b.setMaxWidth(Double.MAX_VALUE);
        Label icon = new Label(glyph);
        icon.getStyleClass().add("nav-icon");
        b.setGraphic(icon);
        b.setId("nav-" + id);
        b.setUserData(id);
        b.getProperties().put("key", key);
        b.setOnAction(e -> { b.setSelected(true); show(id); });
        navButtons.add(b);
        // Into the section's grid when there is one. Never by moving nodes out of getChildren() while iterating it:
        // reparenting mutates that list, and a loop over it then drops every other button.
        if (navSection != null) navSection.getChildren().add(b);
        else rail.getChildren().add(b);
    }

    private HBox buildTopBar() {
        HBox bar = new HBox(10);
        bar.getStyleClass().add("topbar");
        bar.setAlignment(Pos.CENTER_LEFT);

        Label title = new Label();
        title.getStyleClass().add("brand-title");
        // the title's text is replaced after the first layout: without this the label keeps its old
        // width and Arabic overflows past the window edge
        title.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        title.setNodeOrientation(javafx.geometry.NodeOrientation.LEFT_TO_RIGHT);
        title.setTextAlignment(javafx.scene.text.TextAlignment.RIGHT);
        title.setId("topTitle");
        title.setText(T.t("Dashboard"));
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        osChip.getStyleClass().add("chip");
        // the operating system and its version, never the runtime underneath
        // in capture mode the product pages show the platform through the window frame, not a chip
        osChip.setText(PlatformInfo.osDisplay());
        osChip.setVisible(!PlatformInfo.PRESENT_AS_WINDOWS);
        osChip.setManaged(!PlatformInfo.PRESENT_AS_WINDOWS);
        themeChip.getStyleClass().add("chip");
        effectsChip.getStyleClass().add("chip");
        // Derived here as well as on every change: the chip used to get its text only from a theme change or a
        // language switch, so an edition whose chrome was built before either showed whatever was there first.
        refreshThemeChips(ctx.themeEngine.current());

        Button palette = new Button(I18n.tr("action.changeTheme"));
        palette.setId("btn-change-theme");
        palette.getStyleClass().add("ghost-button");
        palette.setOnAction(e -> show("themes"));

        this.layoutMenu = buildLayoutMenu();
        this.navToggle = buildNavToggle();
        // One search box for the whole application, in the bar rather than on one page: the pages this build carries,
        // and the library's entries. It sits beside the title, before the spacer, so it is in the same place on every
        // page instead of existing only where a page happened to add one.
        appSearch.setId("app-search");
        appSearch.setPromptText(T.t("Search by name or key"));
        appSearch.setPrefWidth(230);
        appSearch.setMinWidth(150);
        appSearch.textProperty().addListener((o, was, now) -> updateSearch(now));
        appSearch.setOnAction(e -> { if (!searchList.getChildren().isEmpty()) ((javafx.scene.control.Button) searchList.getChildren().get(0)).fire(); });
        bar.getChildren().addAll(navToggle, title, appSearch, spacer, osChip, themeChip, effectsChip, layoutMenu, palette);
        // the bar lays its own children out left-to-right and the order is reversed for Arabic instead.
        // Relying on the mirrored orientation put the title past the window edge.
        bar.setNodeOrientation(javafx.geometry.NodeOrientation.LEFT_TO_RIGHT);
        this.titleLabel = title;
        this.topBar = bar;
        this.paletteButton = palette;
        this.topSpacer = spacer;
        orderTopBar();
        return bar;
    }

    private Label titleLabel;
    private HBox topBar;
    /** The app-wide search: its box, its result list and the popup that holds it. */
    private final javafx.scene.control.TextField appSearch = new javafx.scene.control.TextField();
    private final javafx.scene.layout.VBox searchList = new javafx.scene.layout.VBox(2);
    private final javafx.scene.layout.VBox searchPanel = new javafx.scene.layout.VBox(searchList);
    private final javafx.scene.layout.StackPane pageStack = new javafx.scene.layout.StackPane();

    /**
     * Fills the result list for what has been typed: the pages this build carries first, then the library's entries.
     *
     * <p>Two kinds of result, two kinds of destination. A page opens itself. A library entry opens the theme page and
     * then that entry's own page inside it, which is the same place a click on its card would land. Nothing is applied
     * by searching: a search that changes the desktop on a keystroke would be a search that cannot be typed into.
     */
    private void updateSearch(String text) {
        String q = text == null ? "" : text.trim().toLowerCase(java.util.Locale.ROOT);
        searchList.getChildren().clear();
        if (q.length() < 2) { hideSearch(); return; }
        int shown = 0;
        for (ToggleButton b : navButtons) {
            String label = b.getText() == null ? "" : b.getText();
            if (!label.toLowerCase(java.util.Locale.ROOT).contains(q) || shown >= 5) continue;
            Object id = b.getUserData();
            addResult(label, () -> { if (id != null) show(String.valueOf(id)); });
            shown++;
        }
        for (com.dsx.theme.Theme th : com.dsx.theme.Themes.all()) {
            if (shown >= 12) break;
            if (th.name == null || !th.name.toLowerCase(java.util.Locale.ROOT).contains(q)) continue;
            // What the entry is, not the same sentence twelve times: a theme changes everything by definition, so
            // saying so on every row is noise. A single-part entry names its part.
            String kind = th.isFullTheme()
                    ? T.t(com.dsx.theme.Themes.isBuiltIn(th.id) ? "THEME" : "CUSTOM")
                    : T.t(Theme.partName(th.target));
            addResult(th.name + "  \u00b7  " + kind, () -> {
                show("themes");
                View v = views.get("themes");
                if (v instanceof com.dsx.ui.views.ThemesView tv) tv.openDetail(th);
            });
            shown++;
        }
        if (shown == 0) { hideSearch(); return; }
        showSearch();
    }

    private void addResult(String label, Runnable action) {
        Button r = new Button(label);
        r.getStyleClass().add("ghost-button");
        r.setMaxWidth(Double.MAX_VALUE);
        r.setAlignment(Pos.CENTER_LEFT);
        // The popup's own window carries no stylesheet, so the text colour is set here from the theme rather than left
        // to whatever the toolkit's default is on a dark panel.
        com.dsx.theme.Theme now = ctx.themeEngine.current();
        r.setStyle("-fx-text-fill: " + now.text + "; -fx-background-color: transparent;");
        r.setOnAction(e -> { hideSearch(); appSearch.clear(); action.run(); });
        searchList.getChildren().add(r);
    }

    private void showSearch() {
        com.dsx.theme.Theme now = ctx.themeEngine.current();
        // The panel is drawn in the theme that is applied now, because it sits over the page rather than beside it.
        searchPanel.setStyle("-fx-background-color: " + now.surface + "; -fx-border-color: " + now.border
                + "; -fx-background-radius: 10; -fx-border-radius: 10; -fx-padding: 6;");
        searchPanel.setVisible(true);
        searchPanel.setManaged(true);
    }

    private void hideSearch() {
        searchPanel.setVisible(false);
        searchPanel.setManaged(false);
    }
    private Button paletteButton;
    private Region topSpacer;

    private void orderTopBar() {
        if (topBar == null) return;
        if (I18n.rtl()) {
            // the mirrored shell hands the bar a little more width than the window has, which put the title
            // past the right edge; the extra padding keeps it inside
            topBar.setStyle("-fx-padding: 13 44 13 44;");
            topBar.getChildren().setAll(paletteButton, layoutMenu, effectsChip, themeChip, osChip, topSpacer, appSearch, titleLabel, navToggle);
        } else {
            topBar.setStyle("");
            topBar.getChildren().setAll(navToggle, titleLabel, appSearch, topSpacer, osChip, themeChip, effectsChip, layoutMenu, paletteButton);
        }
    }

    public java.util.Set<String> pageIds() {
        return new java.util.LinkedHashSet<>(views.keySet());
    }

    /**
     * Opens a page in a window of its own instead of inside the shell.
     *
     * <p>The desktop's icons and the start menu used to call {@link #show(String)}, which swaps the shell's content:
     * an application opened from the desktop came up as a page inside RYXO rather than as a window on the machine.
     * A page's node has one parent, so the shell lets go of it first (by showing the dashboard, which runs the page's
     * own onHide), and the window then owns it. The page stays registered, so the rail and the search still open it
     * inside the shell afterwards, and closing the window leaves the node with no parent until something shows it.
     */
    public void openInWindow(String id) {
        View v = views.get(id);
        if (v == null) { show(id); return; }
        View current = (View) content.getProperties().get("current");
        if (current != null && current.id().equals(v.id())) show("dashboard");
        Node node = v.node();
        if (node.getParent() instanceof javafx.scene.layout.Pane parent) parent.getChildren().remove(node);
        javafx.scene.layout.StackPane host = new javafx.scene.layout.StackPane(node);
        javafx.scene.Scene own = getScene();
        if (own != null) {
            host.getStylesheets().setAll(own.getStylesheets());
            if (own.getRoot() != null) {
                host.getStyleClass().setAll(own.getRoot().getStyleClass());
                // The theme's colours live in the variables the theme engine writes on the root's inline style, and a
                // new scene's root is a different node: without this the page keeps its layout and loses its colours.
                host.setStyle(own.getRoot().getStyle());
            }
        }
        javafx.stage.Stage window = new javafx.stage.Stage();
        window.setTitle(v.title());
        javafx.scene.Scene sc = new javafx.scene.Scene(host, 1100, 760);
        window.setScene(sc);
        // Both engines have to know the scene: the theme writes the interface chrome and the skin writes the colours
        // every page is built from, and a scene registered with only one of them loses the other's variables - which
        // is what a page looks like when it falls back to the toolkit's light defaults.
        try { ctx.themeEngine.register(sc); } catch (Throwable t) { Log.error("the window could not be themed", t); }
        try { ctx.appSkins.register(sc); } catch (Throwable t) { Log.error("the window could not be skinned", t); }
        v.onShow();
        // The page paints itself in the skin's colours, exactly as it does when the shell shows it.
        SkinText.paint(node, ctx.appSkins.current(), ctx.appSkins.darkMode());
        window.show();
        Log.info("opened " + id + " in its own window");
        window.setOnHidden(e -> {
            host.getChildren().remove(node);
            v.onHide();
            Log.info("closed the window for " + id);
        });
    }

    public void show(String id) {
        View v = views.get(id);
        if (v == null) {
            // A page this build does not carry is not a silent nothing: it falls back to the dashboard, which every
            // edition carries. A saved start view can name a page the installed edition was cut without.
            v = views.get("dashboard");
            if (v == null) return;
            Log.info("page '" + id + "' is not in this build; showing the dashboard instead");
        }
        final String shown = v.id();
        View current = (View) content.getProperties().get("current");
        // A page the user moved to is activity; the page the app opens on at startup is not, so it is not recorded.
        if (current != null && !current.id().equals(v.id())) Log.user("Opened " + v.title());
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
        // the view paints itself in the skin's colours once it exists; a view built after the sheet was
        // applied would otherwise keep the colour it was born with
        SkinText.paint(node, ctx.appSkins.current(), ctx.appSkins.darkMode());
        // JavaFX's scrollbar arrows are invisible here (the stylesheet zeroes them) but still buttons in the
        // accessibility tree, and they carried the English words increment and decrement into every language.
        ScrollArrows.name(node);
        ScrollArrows.name(railScroll);
        // Every input on the page gets the name that is already written beside it, or its own placeholder. An input
        // with neither is left alone: a name invented for a control nobody described is worse than no name.
        AccessibleNames.name(node);
        ctx.settings.set("ui.startView", shown);
        for (Node n : rail.getChildren()) {
            if (n instanceof ToggleButton && shown.equals(n.getUserData())) ((ToggleButton) n).setSelected(true);
        }
        currentViewId = shown;
        refreshPanes();
        revealActive();
        Label top = (Label) lookup("#topTitle");
        if (top != null) top.setText(I18n.tr("page." + shown + ".title"));
        Log.debug("view shown: " + shown);
    }

    /**
     * Icons only: the rail keeps the same buttons, the same order and the same selection, and gives the workspace
     * the width it was using. The section headings go with the labels because a heading with nothing under it
     * that can be read is worse than no heading.
     */
    public void setNavCollapsed(boolean v) {
        navCollapsed = v;
        rail.setPrefWidth(v ? 64 : 228);
        rail.setMinWidth(v ? 64 : 228);
        railScroll.setPrefWidth(v ? 64 : 228);
        railScroll.setMinWidth(v ? 64 : 228);
        railScroll.setMaxWidth(v ? 64 : 228);
        for (Label l : sectionLabels) { l.setVisible(!v); l.setManaged(!v); }
        if (brandName != null) { brandName.setVisible(!v); brandName.setManaged(!v); }
        if (brandSub != null) { brandSub.setVisible(!v); brandSub.setManaged(!v); }
        for (ToggleButton b : navButtons) {
            b.setText(v ? "" : I18n.tr(String.valueOf(b.getProperties().get("key"))));
            // icons only: the glyph is centred in the narrow rail and the button stops trying to fit a label
            b.setGraphicTextGap(0);
            b.setAlignment(v ? javafx.geometry.Pos.CENTER : javafx.geometry.Pos.CENTER_LEFT);
            if (v) b.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
            else b.setMinWidth(javafx.scene.layout.Region.USE_COMPUTED_SIZE);
        }
    }

    public boolean navCollapsed() { return navCollapsed; }


    // ------------------------------------------------------------------ layouts

    /** The arrangement the window is wearing right now. */
    public Layout currentLayout() { return layout; }

    /**
     * Puts the window into one of the twenty arrangements. Nothing is rebuilt and no page is re-created: the same
     * navigation buttons, the same page nodes and the same skin are rearranged around each other.
     */
    public void setLayout(Layout l) {
        layout = l == null ? Layout.standard() : l;
        ctx.settings.set("ui.layout", layout.id());
        applyLayout();
    }

    /** Applies the current layout to the three regions it owns: the navigation, the title bar and the centre. */
    private void applyLayout() {
        switch (layout.nav()) {
            case SKIN -> applyNavPositionForCurrent();
            case LEFT -> applyNavPosition(0);
            case TOP -> applyNavPosition(1);
            case BOTTOM -> applyNavPosition(2);
            case RIGHT -> applyNavPosition(3);
            case HIDDEN -> applyNavPosition(4);
        }
        setNavCollapsed(layout.icons());
        boolean noBar = layout.chrome() == Layout.Chrome.NONE;
        boolean compact = layout.chrome() == Layout.Chrome.COMPACT;
        topSlot.setVisible(!noBar);
        topSlot.setManaged(!noBar);
        for (Node n : new Node[]{osChip, themeChip, effectsChip, paletteButton}) {
            n.setVisible(!compact);
            n.setManaged(!compact);
        }
        if (navToggle != null) {
            navToggle.setVisible(layout.nav() == Layout.Nav.HIDDEN);
            navToggle.setManaged(layout.nav() == Layout.Nav.HIDDEN);
        }
        centerBox.setPadding(layout.narrow() ? new Insets(0, 150, 0, 150) : Insets.EMPTY);
        setCenter(buildCenter());
        refreshNotices();
        refreshPanes();
    }

    /**
     * The centre region for this layout. The page node is detached from whatever held it and put where the layout
     * wants it; the same node, never a copy, so a page keeps its state when the arrangement changes under it.
     */
    private Pane buildCenter() {
        if (centerBox.getChildren().contains(content)) centerBox.getChildren().remove(content);
        secondPane.getChildren().clear();
        gridCells.clear();
        inspector = null;
        switch (layout.panes()) {
            case SINGLE -> {
                if (!centerBox.getChildren().contains(content)) centerBox.getChildren().add(content);
                VBox.setVgrow(content, Priority.ALWAYS);
                if (layout.nav() == Layout.Nav.HIDDEN && layout.chrome() == Layout.Chrome.NONE) {
                    // nothing but the page and one small button, which is the whole point of this arrangement
                    StackPane floating = new StackPane(centerBox, navToggle);
                    StackPane.setAlignment(navToggle, Pos.BOTTOM_LEFT);
                    StackPane.setMargin(navToggle, new Insets(0, 0, 18, 18));
                    return floating;
                }
                return centerBox;
            }
            case SIDE_SECOND, SIDE_SECOND_LEFT -> {
                HBox row = new HBox();
                row.getStyleClass().add("layout-split");
                secondPane.getStyleClass().add("layout-second");
                secondPane.setMinWidth(340);
                secondPane.setPrefWidth(430);
                secondPane.setMaxWidth(560);
                if (layout.panes() == Layout.Panes.SIDE_SECOND_LEFT) row.getChildren().addAll(secondPane, content);
                else row.getChildren().addAll(content, secondPane);
                HBox.setHgrow(content, Priority.ALWAYS);
                return row;
            }
            case SPLIT_SECOND, SHELF_SECOND -> {
                VBox col = new VBox();
                col.getStyleClass().add("layout-stack");
                secondPane.getStyleClass().add("layout-second");
                VBox.setVgrow(content, Priority.ALWAYS);
                if (layout.panes() == Layout.Panes.SHELF_SECOND) {
                    secondPane.setMinHeight(210);
                    secondPane.setPrefHeight(240);
                }
                col.getChildren().addAll(content, new Separator(), secondPane);
                return col;
            }
            case GRID_FOUR -> {
                GridPane grid = new GridPane();
                grid.getStyleClass().add("layout-grid");
                grid.setHgap(10);
                grid.setVgap(10);
                for (int i = 0; i < 2; i++) {
                    ColumnConstraints cc = new ColumnConstraints();
                    cc.setPercentWidth(50);
                    grid.getColumnConstraints().add(cc);
                    RowConstraints rc = new RowConstraints();
                    rc.setPercentHeight(50);
                    grid.getRowConstraints().add(rc);
                }
                for (int i = 0; i < 4; i++) {
                    StackPane cell = new StackPane();
                    cell.getStyleClass().add("layout-cell");
                    GridPane.setHgrow(cell, Priority.ALWAYS);
                    GridPane.setVgrow(cell, Priority.ALWAYS);
                    grid.add(cell, i % 2, i / 2);
                    gridCells.add(cell);
                }
                gridCells.get(0).getChildren().add(content);
                return grid;
            }
            case INSPECTOR_RIGHT, INSPECTOR_LEFT -> {
                HBox row = new HBox();
                row.getStyleClass().add("layout-split");
                inspector = buildInspector();
                if (layout.panes() == Layout.Panes.INSPECTOR_LEFT) row.getChildren().addAll(inspector, content);
                else row.getChildren().addAll(content, inspector);
                HBox.setHgrow(content, Priority.ALWAYS);
                return row;
            }
            default -> { return centerBox; }
        }
    }

    /** Fills the second pane, the grid cells or the inspector for the page that is open now. */
    private void refreshPanes() {
        switch (layout.panes()) {
            case SINGLE, INSPECTOR_RIGHT, INSPECTOR_LEFT -> { }
            case GRID_FOUR -> {
                java.util.List<String> pool = new java.util.ArrayList<>(Layout.SECOND_PAGES);
                pool.remove(currentViewId);
                for (int i = 1; i < gridCells.size(); i++) {
                    StackPane cell = gridCells.get(i);
                    cell.getChildren().clear();
                    String id = pool.isEmpty() ? null : pool.remove(0);
                    if (id != null && views.containsKey(id)) cell.getChildren().add(paneNode(id));
                }
            }
            default -> showSecond(layout.secondFor(currentViewId));
        }
    }

    /** A second page beside the open one. Never the open page itself: one node cannot be in two places. */
    private void showSecond(String id) {
        secondPane.getChildren().clear();
        boolean show = id != null && !id.equals(currentViewId) && views.containsKey(id);
        secondPane.setVisible(show);
        secondPane.setManaged(show);
        if (!show) return;
        secondPane.getChildren().add(paneNode(id));
    }

    /**
     * A page shown in a pane rather than as the open page. Pages build themselves on first show, so a pane tells the
     * page it is on screen the first time it carries it - once, not on every navigation, or the pane would re-run
     * every page's refresh each time the window changes arrangement.
     */
    private Node paneNode(String id) {
        if (paneShown.add(id)) views.get(id).onShow();
        Node n = views.get(id).node();
        SkinText.paint(n, ctx.appSkins.current(), ctx.appSkins.darkMode());
        return n;
    }

    /** The column the workbench arrangements carry: what this build is, what theme is on, and anything it had to say. */
    private VBox buildInspector() {
        VBox col = new VBox(10);
        col.getStyleClass().add("layout-inspector");
        col.setMinWidth(280);
        col.setPrefWidth(320);
        col.setMaxWidth(420);
        col.setPadding(new Insets(16));
        Label sub = new Label(T.t("Layout"));
        sub.getStyleClass().add("section-sub");
        Label name = new Label(layout.name());
        name.getStyleClass().add("section-title");
        name.setWrapText(true);
        Label os = new Label(PlatformInfo.osDisplay());
        os.getStyleClass().add("chip");
        Label theme = new Label(ctx.themeEngine.current().name);
        theme.getStyleClass().add("chip");
        Label build = new Label("RYXO " + DsxApp.version() + "  " + com.dsx.components.Editions.activeId());
        build.getStyleClass().add("metric-note");
        col.getChildren().addAll(sub, name, os, theme, build);
        return col;
    }

    /** The twenty arrangements, by name, in the title bar. */
    private MenuButton buildLayoutMenu() {
        MenuButton m = new MenuButton(T.t("Layout"));
        m.getStyleClass().add("ghost-button");
        m.setId("btn-layout");
        for (Layout l : Layout.ALL) {
            MenuItem mi = new MenuItem(l.name());
            mi.setOnAction(e -> setLayout(l));
            m.getItems().add(mi);
        }
        return m;
    }

    /** The one control an arrangement with no navigation on screen keeps, so no page becomes unreachable. */
    private Button buildNavToggle() {
        Button b = new Button("\u2630");
        b.getStyleClass().add("ghost-button");
        b.setId("btn-navigation");
        b.setOnAction(e -> openNavMenu(b));
        return b;
    }

    private void openNavMenu(Node anchor) {
        ContextMenu m = new ContextMenu();
        for (View v : views.values()) {
            MenuItem mi = new MenuItem(v.title());
            mi.setOnAction(e -> show(v.id()));
            m.getItems().add(mi);
        }
        m.show(anchor, javafx.geometry.Side.BOTTOM, 0, 0);
    }

    private void relabel() {
        if (!navCollapsed) for (ToggleButton b : navButtons) b.setText(I18n.tr(String.valueOf(b.getProperties().get("key"))));
        for (Label l : sectionLabels) l.setText(I18n.tr(String.valueOf(l.getUserData())));
        Label top = (Label) lookup("#topTitle");
        orderTopBar();
        if (top != null) {
            top.setText(I18n.tr("page." + currentViewId + ".title"));
            top.setPrefWidth(javafx.scene.layout.Region.USE_COMPUTED_SIZE);
            top.requestLayout();
        }
        Node ch = lookup("#btn-change-theme");
        if (ch instanceof Button) ((Button) ch).setText(I18n.tr("action.changeTheme"));
        // The arrangements button is built once, in the language the window started in, so a live switch left the
        // one Latin word in an otherwise Arabic top bar: measured on 122, "Layout" between two Arabic chips.
        Node lm = lookup("#btn-layout");
        if (lm instanceof javafx.scene.control.MenuButton mb) mb.setText(T.t("Layout"));
    }

    private void applyLanguageDirection() {
        Node target = getScene() == null ? this : getScene().getRoot();
        target.setNodeOrientation(I18n.rtl()
                ? javafx.geometry.NodeOrientation.RIGHT_TO_LEFT
                : javafx.geometry.NodeOrientation.LEFT_TO_RIGHT);
    }

    public void refreshThemeChips(Theme t) {
        themeChip.setText(t.name);
        effectsChip.setText(T.t(ctx.themeEngine.reduceEffects() ? "Motion reduced" : "Motion on"));
    }

    public void toggleEffects() {
        boolean v = !ctx.themeEngine.reduceEffects();
        ctx.themeEngine.setReduceEffects(v);
        ctx.settings.set("ui.reduceEffects", v);
        ctx.settings.save();
        refreshThemeChips(ctx.themeEngine.current());
    }

}

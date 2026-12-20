package com.dsx.ui.views;

import com.dsx.i18n.T;

import com.dsx.core.AppPaths;
import com.dsx.core.Json;
import com.dsx.core.Log;
import com.dsx.ui.AppContext;
import com.dsx.ui.Shell;
import com.dsx.ui.View;
import com.dsx.ui.components.Card;
import com.dsx.widgets.Widget;
import com.dsx.widgets.WidgetHost;
import com.dsx.widgets.WidgetKind;
import javafx.geometry.Insets;
import javafx.geometry.Rectangle2D;
import javafx.geometry.VPos;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.stage.FileChooser;
import javafx.stage.Screen;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * Layout studio for the widgets that sit on the desktop: place, move, snap, reorder, undo, redo and export a layout.
 *
 * <p>The canvas is the desktop drawn to scale, and every panel on it is a real widget record: moving one here moves
 * the widget that is on screen, and the position survives a restart because it is saved where the desktop reads it.
 * It does not rearrange the application's own pages - that is stated on the page rather than implied.
 */
public final class StudioView implements View {

    private static final int GRID = 8;
    private static final double CANVAS_W = 600;
    private static final double CANVAS_H = 392;

    /** One placed panel. */
    private static final class El {
        String id = "el-" + System.nanoTime();
        String kind = "panel";
        String label = "Panel";
        double x = 40, y = 40, w = 200, h = 120;
    }

    private final AppContext ctx;
    private final Shell shell;
    private final ScrollPane root = new ScrollPane();
    private final VBox content = new VBox(14);

    private final Pane canvas = new Pane();
    private final Canvas grid = new Canvas(CANVAS_W, CANVAS_H);
    private final VBox layers = new VBox(4);
    private final Label status = new Label();
    private final VBox savedRows = new VBox(6);
    private final VBox historyRows = new VBox(4);
    private final ToggleButton snap = new ToggleButton(T.t("Snap to 8 px grid"));

    private final List<El> elements = new ArrayList<>();
    private final com.dsx.widgets.LayoutHistory history = new com.dsx.widgets.LayoutHistory();
    private String selectedId;
    private boolean built;
    private boolean loading;
    private int spawn;
    private double screenW = 1280, screenH = 800, scale = 0.469;

    public StudioView(AppContext ctx, Shell shell) {
        this.ctx = ctx;
        this.shell = shell;
        root.setFitToWidth(true);
        content.setPadding(new Insets(18, 20, 26, 20));
        // The column fills the viewport (fitToWidth), so its own minimum only needs to be its padding: left at its
        // computed minimum it is wider than the viewport whenever the window is narrow, and a ScrollPane places its
        // content against the viewport's leading edge - off the right in English where the clip hides it, off the LEFT
        // in Arabic where the column is the leftmost thing in the window.
        content.setMinWidth(0);
        root.setContent(content);
        // a widget added, removed or moved anywhere in the app re-reads the canvas, so it cannot show a stale desktop
        ctx.widgets.addListener(() -> javafx.application.Platform.runLater(() -> {
            if (built) {
                syncFromWidgets();
                render();
            }
        }));
    }

    @Override public String id() { return "studio"; }
    @Override public String title() { return "Visual Studio"; }
    @Override public Node node() { return root; }

    @Override
    public void onShow() {
        if (!built) build();
        measure();
        load();
        render();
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

        VBox titles = new VBox(2);
        Label t = new Label(T.t("Visual studio"));
        t.getStyleClass().add("section-title");
        String subText = T.t("Arrange the widgets that sit on the desktop, snap them to a grid, reorder layers, undo, and save the layout as JSON. "
                + "Every panel on this canvas is a widget that is really on the desktop: moving it here moves it there, and it stays there after a restart. "
                + "This does not rearrange the application's own pages.");
        Label sub = new Label();
        sub.getStyleClass().add("section-sub");
        if (com.dsx.i18n.I18n.rtl()) {
            com.dsx.ui.WrappedText.fitInto(sub, subText, 150, 3);
            sub.setLineSpacing(4);
        } else {
            sub.setText(subText);
            sub.setWrapText(true);
        }
        titles.getChildren().addAll(t, sub);

        // ---- palette
        Card palette = new Card(T.t("ADD PANEL")).withAccentBar();
        VBox adders = new VBox(6);
        for (WidgetKind k : WidgetKind.values()) {
            if (!k.functional) continue;
            Button b = new Button("+ " + T.t(k.label));
            b.getStyleClass().add("ghost-button");
            b.setMaxWidth(Double.MAX_VALUE);
            b.setOnAction(e -> addWidget(k));
            adders.getChildren().add(b);
        }
        Label note = new Label(T.t("Adding a panel puts that widget on the desktop, not on a drawing of one."));
        note.getStyleClass().add("metric-note");
        note.setWrapText(true);
        adders.getChildren().add(note);
        palette.setBody(adders);
        palette.setPrefWidth(196);
        palette.setMinWidth(180);

        // ---- canvas
        Card canvasCard = new Card(T.t("CANVAS")).withAccentBar();
        snap.setSelected(true);
        snap.getStyleClass().add("ghost-button");
        Button undoBtn = new Button(T.t("Undo"));
        undoBtn.getStyleClass().add("ghost-button");
        undoBtn.setOnAction(e -> doUndo());
        Button redoBtn = new Button(T.t("Redo"));
        redoBtn.getStyleClass().add("ghost-button");
        redoBtn.setOnAction(e -> doRedo());
        Button clear = new Button(T.t("Clear"));
        clear.getStyleClass().add("danger-button");
        clear.setOnAction(e -> clearWidgets());
        Button apply = new Button(T.t("Apply to the desktop"));
        apply.getStyleClass().add("primary-button");
        apply.setOnAction(e -> { say(applyAll()); render(); });
        Button export = new Button(T.t("Export JSON"));
        export.getStyleClass().add("ghost-button");
        export.setOnAction(e -> exportLayout());
        javafx.scene.layout.FlowPane tools = new javafx.scene.layout.FlowPane(8, 8, snap, undoBtn, redoBtn, clear, apply, export);
        for (javafx.scene.Node n : tools.getChildren()) {
            if (n instanceof javafx.scene.control.ButtonBase bb) bb.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        }
        tools.setAlignment(Pos.CENTER_LEFT);
        canvasCard.headerRight(tools);

        canvas.setPrefSize(CANVAS_W, CANVAS_H);
        canvas.setMinSize(CANVAS_W, CANVAS_H);
        canvas.setStyle("-fx-background-color: rgba(0,0,0,0.22);");
        drawGrid();
        StackPane holder = new StackPane(grid, canvas);
        holder.setAlignment(Pos.TOP_LEFT);
        holder.setPadding(new Insets(2));
        holder.getStyleClass().add("panel-inset");
        holder.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        status.getStyleClass().add("metric-note");
        VBox canvasBody = new VBox(10, holder, status);
        canvasCard.setBody(canvasBody);

        // ---- layers
        Card layerCard = new Card(T.t("LAYERS")).withAccentBar();
        // compact arrow buttons: two worded buttons in a narrow card forced the title to wrap
        Button forward = new Button(T.t("\u2191"));
        forward.getStyleClass().add("ghost-button");
        forward.setTooltip(new javafx.scene.control.Tooltip(com.dsx.i18n.T.t("Move layer forward")));
        forward.setOnAction(e -> reorder(1));
        Button back = new Button(T.t("\u2193"));
        back.getStyleClass().add("ghost-button");
        back.setTooltip(new javafx.scene.control.Tooltip(com.dsx.i18n.T.t("Move layer back")));
        back.setOnAction(e -> reorder(-1));
        HBox layerTools = new HBox(6, forward, back);
        layerCard.headerRight(layerTools);
        layerCard.setBody(layers);
        layerCard.setPrefWidth(244);
        layerCard.setMinWidth(224);

        // three cards side by side on a wide window, and wrapped rather than clipped on a narrow one
        FlowPane columns = new FlowPane(14, 14, palette, canvasCard, layerCard);
        columns.setAlignment(Pos.TOP_LEFT);
        columns.setRowValignment(VPos.TOP);
        canvasCard.setMaxWidth(CANVAS_W + 56);

        content.getChildren().addAll(titles, columns, filesCard(), savedCard(), historyCard());

        root.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.DELETE || e.getCode() == KeyCode.BACK_SPACE) removeSelected();
        });
        root.setFocusTraversable(true);
    }

    private void drawGrid() {
        GraphicsContext g = grid.getGraphicsContext2D();
        g.clearRect(0, 0, CANVAS_W, CANVAS_H);
        g.setStroke(Color.web("#ffffff", 0.055));
        g.setLineWidth(1);
        for (double x = 0; x <= CANVAS_W; x += GRID * 4) g.strokeLine(x + 0.5, 0, x + 0.5, CANVAS_H);
        for (double y = 0; y <= CANVAS_H; y += GRID * 4) g.strokeLine(0, y + 0.5, CANVAS_W, y + 0.5);
    }

    private double snapValue(double v) {
        if (!snap.isSelected()) return Math.max(0, Math.round(v));
        return Math.max(0, Math.round(v / GRID) * GRID);
    }

    /** How big a screen pixel is on the canvas, so the canvas can show the whole desktop. */
    private void measure() {
        try {
            Screen s = Screen.getPrimary();
            if (s != null) {
                Rectangle2D b = s.getVisualBounds();
                if (b.getWidth() > 0 && b.getHeight() > 0) {
                    screenW = b.getWidth();
                    screenH = b.getHeight();
                }
            }
        } catch (Exception ignored) {
            // a headless run has no screens: the fallback keeps the canvas mapping honest rather than inventing one
        }
        double fit = Math.min(CANVAS_W / screenW, CANVAS_H / screenH);
        scale = fit > 0 ? Math.min(1.0, fit) : 1.0;
    }

    /** The canvas is a picture of the widget records, rebuilt from them, so it can never drift from the desktop. */
    private void syncFromWidgets() {
        elements.clear();
        for (Widget w : ctx.widgets.widgets()) {
            El el = new El();
            el.id = w.id;
            el.kind = w.kind.name();
            el.label = T.t(w.kind.label);
            el.x = w.x;
            el.y = w.y;
            el.w = w.w;
            el.h = w.h;
            elements.add(el);
        }
        if (selectedId != null && indexOf(selectedId) < 0) selectedId = null;
    }

    /** Writes the canvas back to the widget records the desktop draws, then re-seats the windows that are open. */
    private String applyAll() {
        Map<String, double[]> rects = new LinkedHashMap<>();
        for (El el : elements) rects.put(el.id, new double[]{el.x, el.y, el.w, el.h});
        int moved = WidgetHost.applyRects(ctx.widgets.widgets(), rects, WidgetHost.screenBounds());
        ctx.widgets.reseat();
        return moved == 0
                ? T.t("The desktop already matches this layout.")
                : T.fmt("Moved {0} widget(s) on the desktop.", String.valueOf(moved));
    }

    private void addWidget(WidgetKind kind) {
        pushUndo();
        Widget w = ctx.widgets.add(kind);
        syncFromWidgets();
        selectedId = w.id;
        render();
        say(T.fmt("Added {0} to the desktop.", T.t(kind.label)));
    }

    private void say(String message) {
        status.setText(message);
        ctx.notifications.success(T.t("Desktop updated"), message);
    }

    private void removeSelected() {
        if (selectedId == null) return;
        removeWidget(selectedId);
    }

    /**
     * Removes one panel for real: the record goes through WidgetHost, which closes its window and saves, and the canvas
     * is rebuilt from what is left.
     *
     * <p>Dropping the entry from the canvas alone is what made a removed panel come back: the canvas is a picture of
     * the widget records, so the next rebuild from them put it straight back.
     */
    public void removeWidget(String id) {
        if (id == null) return;
        Widget gone = null;
        for (Widget w : ctx.widgets.widgets()) if (w.id.equals(id)) { gone = w; break; }
        if (gone == null) {
            // an entry the records do not have: drop it from the picture and rebuild, rather than show a panel that is
            // not on the desktop
            selectedId = null;
            syncFromWidgets();
            render();
            return;
        }
        pushUndo();
        String label = T.t(gone.kind.label);
        // remove() closes the window, drops the record and saves; its change notice rebuilds this canvas.
        ctx.widgets.remove(gone);
        selectedId = null;
        say(T.fmt("Removed {0} from the desktop.", label));
    }

    /** Removes every panel, through the same path one panel goes through. */
    public void clearWidgets() {
        List<Widget> all = new ArrayList<>(ctx.widgets.widgets());
        if (all.isEmpty()) return;
        pushUndo();
        for (Widget w : all) ctx.widgets.remove(w);
        selectedId = null;
        syncFromWidgets();
        render();
        say(T.fmt("Cleared {0} panel(s) from the desktop.", String.valueOf(all.size())));
    }

    private void reorder(int dir) {
        int i = indexOf(selectedId);
        if (i < 0) return;
        int j = i + dir;
        if (j < 0 || j >= elements.size()) return;
        pushUndo();
        Collections.swap(elements, i, j);
        render();
    }

    private int indexOf(String id) {
        for (int i = 0; i < elements.size(); i++) if (elements.get(i).id.equals(id)) return i;
        return -1;
    }

    private void render() {
        canvas.getChildren().clear();
        for (El el : elements) {
            Region box = new Region();
            box.setPrefSize(el.w * scale, el.h * scale);
            box.setMinSize(Math.max(24, 40 * scale), Math.max(14, 24 * scale));
            box.setLayoutX(el.x * scale);
            box.setLayoutY(el.y * scale);
            boolean sel = el.id.equals(selectedId);
            box.setStyle("-fx-background-color: " + (sel ? "rgba(47,129,247,0.22)" : "rgba(255,255,255,0.05)") + ";"
                    + "-fx-background-radius: 10;"
                    + "-fx-border-color: " + (sel ? "-dsx-accent" : "rgba(255,255,255,0.18)") + ";"
                    + "-fx-border-width: 1;"
                    + "-fx-border-radius: 10;");

            // the label is sized to the tile it sits in: a scaled-down tile gets a smaller font, not an ellipsis
            double fontScale = Math.max(0.62, Math.min(1.0, scale / 0.47));
            Label name = new Label(el.label);
            name.getStyleClass().add("metric-small");
            name.setStyle("-fx-font-size: " + (11.0 * fontScale) + "px;");
            name.setTextOverrun(javafx.scene.control.OverrunStyle.CLIP);
            name.setMaxWidth(Math.max(20, el.w * scale - 12));
            Label pos = new Label((int) el.x + ", " + (int) el.y);
            pos.getStyleClass().add("metric-note");
            pos.setStyle("-fx-font-size: " + (10.0 * fontScale) + "px;");
            VBox inner = new VBox(1, name, pos);
            inner.setPadding(new Insets(4, 6, 4, 6));
            inner.setMouseTransparent(true);

            StackPane pane = new StackPane(box, inner);
            StackPane.setAlignment(inner, Pos.TOP_LEFT);
            pane.setLayoutX(el.x * scale);
            pane.setLayoutY(el.y * scale);
            pane.setPrefSize(el.w * scale, el.h * scale);
            pane.setPickOnBounds(true);

            final double[] drag = new double[2];
            final double[] origin = new double[2];
            pane.setOnMousePressed(ev -> {
                selectedId = el.id;
                origin[0] = el.x;
                origin[1] = el.y;
                drag[0] = ev.getSceneX();
                drag[1] = ev.getSceneY();
                pushUndo();
                render();
            });
            pane.setOnMouseDragged(ev -> {
                el.x = snapValue(origin[0] + (ev.getSceneX() - drag[0]) / scale);
                el.y = snapValue(origin[1] + (ev.getSceneY() - drag[1]) / scale);
                el.x = Math.max(0, Math.min(el.x, screenW - el.w));
                el.y = Math.max(0, Math.min(el.y, screenH - el.h));
                pane.setLayoutX(el.x * scale);
                pane.setLayoutY(el.y * scale);
                pos.setText((int) el.x + ", " + (int) el.y);
                updateStatus();
            });
            pane.setOnMouseReleased(ev -> { render(); persist(); say(applyAll()); });
            canvas.getChildren().add(pane);
        }
        canvas.setOnMousePressed(ev -> {
            if (ev.getTarget() == canvas) { selectedId = null; render(); }
        });

        // layer list, top-most first
        layers.getChildren().clear();
        if (elements.isEmpty()) {
            Label l = new Label(T.t("No widgets yet. Add one from the left."));
            l.getStyleClass().add("metric-note");
            l.setWrapText(true);
            layers.getChildren().add(l);
        }
        for (int i = elements.size() - 1; i >= 0; i--) {
            El el = elements.get(i);
            Button row = new Button((i + 1) + ".  " + el.label + "   " + (int) el.x + "," + (int) el.y);
            row.getStyleClass().add("ghost-button");
            row.setMaxWidth(Double.MAX_VALUE);
            row.setAlignment(Pos.CENTER_LEFT);
            if (el.id.equals(selectedId)) row.getStyleClass().add("primary-button");
            row.setOnAction(e -> { selectedId = el.id; render(); });
            layers.getChildren().add(row);
        }
        updateStatus();
        refreshHistory();
    }

    private void updateStatus() {
        status.setText(T.fmt(elements.size() == 1 ? "{0} widget on the desktop" : "{0} widgets on the desktop", elements.size())
                + (snap.isSelected() ? T.fmt(" - grid {0} px", GRID) : T.t(" - free placement"))
                + (selectedId == null ? T.t(" - nothing selected") : T.fmt(" - selected: {0}", labelOf(selectedId))));
    }

    private String labelOf(String id) {
        for (El e : elements) if (e.id.equals(id)) return e.label;
        return "-";
    }

    // ---- undo / redo, snapshots as JSON
    private String snapshot() {
        List<Object> list = new ArrayList<>();
        for (El e : elements) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", e.id); m.put("kind", e.kind); m.put("label", e.label);
            m.put("x", e.x); m.put("y", e.y); m.put("w", e.w); m.put("h", e.h);
            list.add(m);
        }
        return Json.write(list);
    }

    /**
     * Puts a layout on the canvas. One reader for both directions: an imported file and this page's own snapshot go
     * through {@link com.dsx.widgets.LayoutImport}, so a file that cannot be used is refused with its reason instead
     * of being half-read, and no size from a file reaches a window unchecked.
     */
    private void restore(String json) {
        restore(com.dsx.widgets.LayoutImport.read(json));
    }

    /** The same, from a reading the caller already has: one parse decides for the canvas and for the message. */
    private void restore(com.dsx.widgets.LayoutImport.Result read) {
        if (read.refused()) {
            Log.warn("a layout was not used: " + read.refusal);
            return;
        }
        loading = true;
        try {
            elements.clear();
            for (com.dsx.widgets.LayoutImport.Entry from : read.entries) {
                El e = new El();
                e.id = from.id;
                e.kind = from.kind;
                e.label = from.label;
                e.x = from.x;
                e.y = from.y;
                e.w = from.w;
                e.h = from.h;
                elements.add(e);
            }
        } finally {
            loading = false;
        }
        render();
    }

    private void pushUndo() {
        if (loading) return;
        history.push(snapshot());
    }

    /**
     * Undo and redo read the snapshot before they consume it. Popping first threw a snapshot away that restore() then
     * refused, so the history shifted by one and the screen did not change: an undo that did nothing, reported as done.
     */
    /**
     * Steps back one layout. A layout is the whole set of panels, so a removal is undone here by putting the panel's
     * record and its window back, through the same paths the desktop itself uses - nothing is restored by a second
     * mechanism that could drift from them.
     */
    public void doUndo() {
        String next = history.undo(snapshot());
        if (next == null) {
            if (history.canUndo()) reportRefusedStep(next);
            return;
        }
        stepTo(next);
    }

    /** Steps forward one layout, so a removal is redone as a removal: window and record together. */
    public void doRedo() {
        String next = history.redo(snapshot());
        if (next == null) {
            if (history.canRedo()) reportRefusedStep(next);
            return;
        }
        stepTo(next);
    }

    private void stepTo(String layout) {
        restore(layout);
        persist();
        // A layout that came back may name a panel whose record was removed, or have lost one whose record is still
        // there. Both go through the desktop's own add and remove paths, so the records, the windows and the canvas
        // agree after every step.
        ctx.widgets.restoreRecords(widgetsFromElements());
        applyAll();
        syncFromWidgets();
        render();
    }

    /** The widget records this canvas describes, for a layout that came back. */
    private List<Widget> widgetsFromElements() {
        List<Widget> out = new ArrayList<>();
        for (El e : elements) {
            WidgetKind kind;
            try {
                kind = WidgetKind.valueOf(e.kind);
            } catch (Exception unknown) {
                Log.warn("a layout names a panel this build does not have: " + e.kind);
                continue;
            }
            Widget w = new Widget();
            w.id = e.id;
            w.kind = kind;
            w.x = e.x; w.y = e.y; w.w = e.w; w.h = e.h;
            out.add(w);
        }
        return out;
    }

    /**
     * A step the history declined: the snapshot could not be used, so nothing was consumed and the screen is as it was.
     * Saying so is the whole point - the old path popped first and the person saw nothing change and no reason.
     */
    private void reportRefusedStep(String unused) {
        String top = history.topProblem();
        ctx.notifications.error(T.t("Could not load"),
                T.fmt("The layout was left as it was: {0}.", top));
    }

    // ---- persistence
    private void persist() {
        if (loading) return;
        try {
            ctx.settings.set("studio.layout", snapshot());
            ctx.settings.save();
        } catch (Exception e) {
            Log.error("could not save the layout", e);
        }
    }

    private void load() {
        Object v = ctx.settings.get("studio.layout", "");
        String json = v == null ? "" : String.valueOf(v);
        syncFromWidgets();
        if (elements.isEmpty() && !json.isBlank()) restore(json);
    }

    private void exportLayout() {
        try {
            Path dir = AppPaths.root().resolve("layouts");
            Files.createDirectories(dir);
            Path f = dir.resolve("layout.json");
            Files.write(f, snapshot().getBytes(StandardCharsets.UTF_8));
            ctx.notifications.success("Layout exported", f.toString() + " (" + elements.size() + " panels)");
            Log.info("layout exported to " + f);
        } catch (Exception e) {
            ctx.notifications.error("Export failed", com.dsx.core.Log.describe(e));
        }
    }

    // ---- save, import, duplicate and history (spec section 9)
    private Path layoutsDir() throws Exception {
        Path dir = AppPaths.root().resolve("layouts");
        Files.createDirectories(dir);
        return dir;
    }

    private Card filesCard() {
        Card c = new Card(T.t("SAVE, IMPORT AND DUPLICATE")).withAccentBar();
        Label note = new Label(T.t("Saved layouts are ordinary JSON files in the layouts folder. An import is checked before it replaces the canvas, and a file that holds no layout entries is refused with the reason."));
        note.getStyleClass().add("metric-note");
        note.setWrapText(true);

        Button saveAs = new Button(T.t("Save layout as..."));
        saveAs.getStyleClass().add("primary-button");
        saveAs.setOnAction(e -> saveAs());

        Button importJson = new Button(T.t("Import JSON"));
        importJson.getStyleClass().add("ghost-button");
        importJson.setOnAction(e -> importLayout());

        Button duplicate = new Button(T.t("Duplicate selected panel"));
        duplicate.getStyleClass().add("ghost-button");
        duplicate.setOnAction(e -> duplicateSelected());

        Button export = new Button(T.t("Export JSON"));
        export.getStyleClass().add("ghost-button");
        export.setOnAction(e -> exportLayout());

        HBox row = new HBox(8, saveAs, importJson, duplicate, export);
        row.setAlignment(Pos.CENTER_LEFT);
        c.setBody(new VBox(10, note, row));
        return c;
    }

    private Card savedCard() {
        Card c = new Card(T.t("SAVED LAYOUTS")).withAccentBar();
        Button refresh = new Button(T.t("Refresh"));
        refresh.getStyleClass().add("ghost-button");
        refresh.setOnAction(e -> refreshSaved());
        c.headerRight(refresh);
        c.setBody(savedRows);
        refreshSaved();
        return c;
    }

    private void refreshSaved() {
        savedRows.getChildren().clear();
        List<Path> files = new ArrayList<>();
        try {
            Path dir = layoutsDir();
            try (var stream = Files.list(dir)) {
                stream.filter(f -> f.getFileName().toString().endsWith(".json")).sorted().forEach(files::add);
            }
        } catch (Exception e) {
            Log.warn("could not list saved layouts: " + Log.describe(e));
        }
        if (files.isEmpty()) {
            Label l = new Label(T.t("Nothing saved yet. Save the canvas under a name and it appears here."));
            l.getStyleClass().add("metric-note");
            l.setWrapText(true);
            savedRows.getChildren().add(l);
            return;
        }
        for (Path f : files) {
            HBox row = new HBox(8);
            row.setAlignment(Pos.CENTER_LEFT);
            String name = f.getFileName().toString();
            String size;
            try { size = Files.size(f) + " bytes"; } catch (Exception e) { size = T.t("size not readable"); }
            Label l = new Label(name + "  -  " + size);
            l.getStyleClass().add("metric-note");
            l.setMinWidth(260);
            Button load = new Button(T.t("Load"));
            load.getStyleClass().add("ghost-button");
            load.setOnAction(e -> loadSaved(f));
            Button dup = new Button(T.t("Duplicate"));
            dup.getStyleClass().add("ghost-button");
            dup.setOnAction(e -> duplicateSaved(f));
            Button del = new Button(T.t("Delete"));
            del.getStyleClass().addAll("ghost-button", "danger-button");
            del.setOnAction(e -> deleteSaved(f));
            row.getChildren().addAll(l, load, dup, del);
            savedRows.getChildren().add(row);
        }
    }

    private void saveAs() {
        TextInputDialog dlg = new TextInputDialog("layout-" + (elements.size()) + "-panels");
        dlg.setTitle(T.t("Save layout"));
        dlg.setHeaderText(T.t("Save this canvas under a name"));
        dlg.setContentText(T.t("Name"));
        dlg.initOwner(shell.stage());
        dlg.showAndWait().ifPresent(name -> {
            String clean = name.trim().replaceAll("[^\\p{L}\\p{N}._-]+", "-");
            if (clean.isEmpty()) { ctx.notifications.warn(T.t("No name"), T.t("A saved layout needs a name.")); return; }
            try {
                Path f = layoutsDir().resolve(clean + ".json");
                Files.writeString(f, snapshot(), StandardCharsets.UTF_8);
                refreshSaved();
                ctx.notifications.success(T.t("Layout saved"), f.getFileName() + " - " + elements.size() + " " + T.t("panels"));
            } catch (Exception e) {
                ctx.notifications.error(T.t("Could not save"), Log.describe(e));
            }
        });
    }

    private void loadSaved(Path f) {
        try {
            String json = Files.readString(f, StandardCharsets.UTF_8);
            // One reader for the check and for the canvas. It used to count entries with the strict parser and then
            // restore through the lenient one, so a saved layout that restore refuses still reported "Layout loaded"
            // while the canvas was unchanged.
            com.dsx.widgets.LayoutImport.Result read = com.dsx.widgets.LayoutImport.read(json);
            if (read.refused()) {
                ctx.notifications.error(T.t("Not loaded"),
                        T.fmt("The layout was left as it was: {0}.", read.refusal));
                return;
            }
            pushUndo();
            restore(read);
            persist();
            applyAll();
            ctx.notifications.success(T.t("Layout loaded"), f.getFileName().toString());
        } catch (Exception e) {
            ctx.notifications.error(T.t("Could not load"), Log.describe(e));
        }
    }

    private void duplicateSaved(Path f) {
        try {
            String base = f.getFileName().toString().replaceAll("\\.json$", "");
            Path copy = layoutsDir().resolve(base + "-copy.json");
            int n = 2;
            while (Files.exists(copy)) copy = layoutsDir().resolve(base + "-copy-" + (n++) + ".json");
            Files.copy(f, copy);
            refreshSaved();
            ctx.notifications.success(T.t("Duplicated"), copy.getFileName().toString());
        } catch (Exception e) {
            ctx.notifications.error(T.t("Could not duplicate"), Log.describe(e));
        }
    }

    private void deleteSaved(Path f) {
        Alert a = new Alert(Alert.AlertType.CONFIRMATION,
                T.fmt("Delete {0}? The file is removed from the layouts folder.", f.getFileName().toString()),
                ButtonType.CANCEL, ButtonType.OK);
        a.initOwner(shell.stage());
        a.setHeaderText(T.t("Delete saved layout"));
        a.showAndWait().ifPresent(bt -> {
            if (bt != ButtonType.OK) return;
            try { Files.deleteIfExists(f); refreshSaved(); ctx.notifications.info(T.t("Deleted"), f.getFileName().toString()); }
            catch (Exception e) { ctx.notifications.error(T.t("Could not delete"), Log.describe(e)); }
        });
    }

    private void importLayout() {
        FileChooser fc = new FileChooser();
        fc.setTitle(T.t("Import a layout"));
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("Layout JSON", "*.json"));
        File f = fc.showOpenDialog(shell.stage());
        if (f == null) return;
        try {
            String json = Files.readString(f.toPath(), StandardCharsets.UTF_8);
            // The file is read once, by the reader that will be used, so the count that lets it through and the
            // entries that are put on the canvas can never disagree about the same text.
            com.dsx.widgets.LayoutImport.Result read = com.dsx.widgets.LayoutImport.read(json);
            if (read.refused()) {
                ctx.notifications.error(T.t("Import refused"),
                        T.fmt("The layout was left as it was: {0}.", read.refusal));
                return;
            }
            int n = read.entries.size();
            pushUndo();
            restore(json);
            persist();
            applyAll();
            ctx.notifications.success(T.t("Layout imported"), n + " " + T.t("panels from") + " " + f.getName());
        } catch (Exception e) {
            ctx.notifications.error(T.t("Import refused"), Log.describe(e));
        }
    }

    private int countEntries(String json) {
        try {
            int n = 0;
            for (Object o : Json.parseArrayStrict(json)) if (o instanceof Map) n++;
            return n;
        } catch (Exception e) {
            return 0;
        }
    }

    private void duplicateSelected() {
        Widget src = null;
        for (Widget w : ctx.widgets.widgets()) if (w.id.equals(selectedId)) src = w;
        if (src == null) {
            ctx.notifications.warn(T.t("Nothing selected"), T.t("Pick a widget on the canvas or in the layer list first."));
            return;
        }
        pushUndo();
        Widget copy = ctx.widgets.add(src.kind);
        copy.x = snapValue(src.x + 16);
        copy.y = snapValue(src.y + 16);
        copy.w = src.w;
        copy.h = src.h;
        syncFromWidgets();
        selectedId = copy.id;
        render();
        say(T.fmt("Duplicated {0} on the desktop.", T.t(src.kind.label)));
    }

    private Card historyCard() {
        Card c = new Card(T.t("HISTORY")).withAccentBar();
        Label note = new Label(T.t("Each step is the canvas as it was before a change. Restoring an older step keeps the newer ones in the redo stack, so nothing is lost by looking back."));
        note.getStyleClass().add("metric-note");
        note.setWrapText(true);
        c.setBody(new VBox(8, note, historyRows));
        refreshHistory();
        return c;
    }

    private void refreshHistory() {
        if (historyRows == null) return;
        historyRows.getChildren().clear();
        if (!history.canUndo()) {
            Label l = new Label(T.t("No changes yet in this session."));
            l.getStyleClass().add("metric-note");
            historyRows.getChildren().add(l);
            return;
        }
        int step = 1;
        for (String snap : history.undoSnapshots()) {
            int panels = countEntries(snap);
            HBox row = new HBox(8);
            row.setAlignment(Pos.CENTER_LEFT);
            Label l = new Label(T.fmt("Step {0} back: {1} panels", String.valueOf(step), String.valueOf(panels)));
            l.getStyleClass().add("metric-note");
            l.setMinWidth(200);
            final int steps = step;
            Button back = new Button(T.t("Restore"));
            back.getStyleClass().add("ghost-button");
            back.setOnAction(e -> restoreHistory(steps));
            row.getChildren().addAll(l, back);
            historyRows.getChildren().add(row);
            if (step++ >= 12) break;
        }
    }

    private void restoreHistory(int stepsBack) {
        for (int i = 0; i < stepsBack && history.canUndo(); i++) doUndo();
        refreshHistory();
    }
}

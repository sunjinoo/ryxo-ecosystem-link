package com.dsx.ui.views;

import com.dsx.i18n.T;

import com.dsx.core.AppPaths;
import com.dsx.core.Json;
import com.dsx.core.Log;
import com.dsx.ui.AppContext;
import com.dsx.ui.Shell;
import com.dsx.ui.View;
import com.dsx.ui.components.Card;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * Layout studio for overlay widgets: place, move, snap, reorder, undo, redo and export a layout.
 *
 * It edits the arrangement of widget panels on a canvas and saves it as JSON. It does not rearrange the
 * application's own pages - that is stated on the page rather than implied.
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
    private final ToggleButton snap = new ToggleButton(T.t("Snap to 8 px grid"));

    private final List<El> elements = new ArrayList<>();
    private final Deque<String> undo = new ArrayDeque<>();
    private final Deque<String> redo = new ArrayDeque<>();
    private String selectedId;
    private boolean built;
    private boolean loading;
    private int spawn;

    public StudioView(AppContext ctx, Shell shell) {
        this.ctx = ctx;
        this.shell = shell;
        root.setFitToWidth(true);
        content.setPadding(new Insets(18, 20, 26, 20));
        root.setContent(content);
    }

    @Override public String id() { return "studio"; }
    @Override public String title() { return "Visual Studio"; }
    @Override public Node node() { return root; }

    @Override
    public void onShow() {
        if (!built) build();
        load();
        render();
    }

    private void build() {
        built = true;

        VBox titles = new VBox(2);
        Label t = new Label(T.t("Visual studio"));
        t.getStyleClass().add("section-title");
        Label sub = new Label("Arrange overlay panels on a canvas, snap them to a grid, reorder layers, undo, and export the layout as JSON. "
                + "This edits widget layouts for the desktop; it does not rearrange the application's own pages.");
        sub.getStyleClass().add("section-sub");
        sub.setWrapText(true);
        titles.getChildren().addAll(t, sub);

        // ---- palette
        Card palette = new Card(T.t("ADD PANEL")).withAccentBar();
        VBox adders = new VBox(6);
        for (String[] k : new String[][]{
                {"clock", "Digital clock"}, {"cpu", "CPU gauge"}, {"memory", "Memory gauge"},
                {"network", "Network meter"}, {"label", "Text label"}, {"panel", "Empty panel"}, {"image", "Image frame"}}) {
            Button b = new Button("+ " + k[1]);
            b.getStyleClass().add("ghost-button");
            b.setMaxWidth(Double.MAX_VALUE);
            b.setOnAction(e -> addElement(k[0], k[1]));
            adders.getChildren().add(b);
        }
        Label note = new Label(T.t("Panels are layout placeholders. A panel becomes live when a widget of that kind is bound to it on the Desktop page."));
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
        clear.setOnAction(e -> { pushUndo(); elements.clear(); selectedId = null; render(); });
        Button export = new Button(T.t("Export JSON"));
        export.getStyleClass().add("primary-button");
        export.setOnAction(e -> exportLayout());
        HBox tools = new HBox(8, snap, undoBtn, redoBtn, clear, export);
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
        forward.setTooltip(new javafx.scene.control.Tooltip("Move layer forward"));
        forward.setOnAction(e -> reorder(1));
        Button back = new Button(T.t("\u2193"));
        back.getStyleClass().add("ghost-button");
        back.setTooltip(new javafx.scene.control.Tooltip("Move layer back"));
        back.setOnAction(e -> reorder(-1));
        HBox layerTools = new HBox(6, forward, back);
        layerCard.headerRight(layerTools);
        layerCard.setBody(layers);
        layerCard.setPrefWidth(244);
        layerCard.setMinWidth(224);

        HBox columns = new HBox(14, palette, canvasCard, layerCard);
        HBox.setHgrow(canvasCard, Priority.ALWAYS);

        content.getChildren().addAll(titles, columns);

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

    private void addElement(String kind, String label) {
        pushUndo();
        El el = new El();
        el.kind = kind;
        el.label = label;
        el.w = "label".equals(kind) ? 180 : 200;
        el.h = "label".equals(kind) ? 48 : 120;
        el.x = snapValue(24 + (spawn % 5) * 24);
        el.y = snapValue(24 + (spawn % 5) * 24);
        spawn++;
        elements.add(el);
        selectedId = el.id;
        render();
    }

    private void removeSelected() {
        if (selectedId == null) return;
        pushUndo();
        elements.removeIf(e -> e.id.equals(selectedId));
        selectedId = null;
        render();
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
            box.setPrefSize(el.w, el.h);
            box.setMinSize(40, 24);
            box.setLayoutX(el.x);
            box.setLayoutY(el.y);
            boolean sel = el.id.equals(selectedId);
            box.setStyle("-fx-background-color: " + (sel ? "rgba(47,129,247,0.22)" : "rgba(255,255,255,0.05)") + ";"
                    + "-fx-background-radius: 10;"
                    + "-fx-border-color: " + (sel ? "-dsx-accent" : "rgba(255,255,255,0.18)") + ";"
                    + "-fx-border-width: 1;"
                    + "-fx-border-radius: 10;");

            Label name = new Label(el.label);
            name.getStyleClass().add("metric-small");
            Label pos = new Label((int) el.x + ", " + (int) el.y);
            pos.getStyleClass().add("metric-note");
            VBox inner = new VBox(2, name, pos);
            inner.setPadding(new Insets(8, 10, 8, 10));
            inner.setMouseTransparent(true);

            StackPane pane = new StackPane(box, inner);
            StackPane.setAlignment(inner, Pos.TOP_LEFT);
            pane.setLayoutX(el.x);
            pane.setLayoutY(el.y);
            pane.setPrefSize(el.w, el.h);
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
                el.x = snapValue(origin[0] + (ev.getSceneX() - drag[0]));
                el.y = snapValue(origin[1] + (ev.getSceneY() - drag[1]));
                el.x = Math.min(el.x, CANVAS_W - el.w);
                el.y = Math.min(el.y, CANVAS_H - el.h);
                pane.setLayoutX(el.x);
                pane.setLayoutY(el.y);
                pos.setText((int) el.x + ", " + (int) el.y);
                updateStatus();
            });
            pane.setOnMouseReleased(ev -> { render(); persist(); });
            canvas.getChildren().add(pane);
        }
        canvas.setOnMousePressed(ev -> {
            if (ev.getTarget() == canvas) { selectedId = null; render(); }
        });

        // layer list, top-most first
        layers.getChildren().clear();
        if (elements.isEmpty()) {
            Label l = new Label(T.t("No panels yet. Add one from the left."));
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
    }

    private void updateStatus() {
        status.setText(elements.size() + " panel" + (elements.size() == 1 ? "" : "s") + " on the canvas"
                + (snap.isSelected() ? " - grid " + GRID + " px" : " - free placement")
                + (selectedId == null ? " - nothing selected" : " - selected: " + labelOf(selectedId)));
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

    private void restore(String json) {
        loading = true;
        try {
            elements.clear();
            for (Object o : Json.parseArray(json)) {
                @SuppressWarnings("unchecked") Map<String, Object> m = (Map<String, Object>) o;
                El e = new El();
                e.id = Json.str(m, "id", e.id);
                e.kind = Json.str(m, "kind", "panel");
                e.label = Json.str(m, "label", "Panel");
                e.x = Json.dbl(m, "x", 40);
                e.y = Json.dbl(m, "y", 40);
                e.w = Json.dbl(m, "w", 200);
                e.h = Json.dbl(m, "h", 120);
                elements.add(e);
            }
        } catch (Exception ex) {
            Log.warn("could not read a layout snapshot: " + Log.describe(ex));
        } finally {
            loading = false;
        }
        render();
    }

    private void pushUndo() {
        if (loading) return;
        undo.push(snapshot());
        if (undo.size() > 60) undo.removeLast();
        redo.clear();
    }

    private void doUndo() {
        if (undo.isEmpty()) return;
        redo.push(snapshot());
        restore(undo.pop());
        persist();
    }

    private void doRedo() {
        if (redo.isEmpty()) return;
        undo.push(snapshot());
        restore(redo.pop());
        persist();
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
        if (json.isBlank()) {
            if (elements.isEmpty()) {
                El a = new El();
                a.kind = "clock"; a.label = "Digital clock"; a.x = 32; a.y = 32; a.w = 200; a.h = 96;
                El b = new El();
                b.kind = "cpu"; b.label = "CPU gauge"; b.x = 264; b.y = 32; b.w = 200; b.h = 120;
                El c = new El();
                c.kind = "label"; c.label = "Text label"; c.x = 32; c.y = 160; c.w = 220; c.h = 48;
                elements.addAll(List.of(a, b, c));
            }
            return;
        }
        restore(json);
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
            ctx.notifications.error("Export failed", String.valueOf(e.getMessage()));
        }
    }
}

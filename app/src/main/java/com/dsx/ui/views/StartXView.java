package com.dsx.ui.views;

import com.dsx.i18n.T;
import com.dsx.launcher.AppEntry;
import com.dsx.launcher.LauncherIndex;
import com.dsx.startx.StartX;
import com.dsx.ui.AppContext;
import com.dsx.ui.Shell;
import com.dsx.ui.View;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.*;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Start X: the machine's own applications with search, pins, groups, recents and a keyboard path through them.
 *
 * <p>It reads the same shortcut directories the launcher reads, so nothing here is a separate catalogue that could
 * disagree with the rest of the system. Starting an entry runs the same command the launcher would run.
 */
public final class StartXView implements View {
    private final AppContext ctx;
    private final Shell shell;
    private final StartX model;
    private final ScrollPane root = new ScrollPane();
    private final VBox content = new VBox(14);
    private final TextField search = new TextField();
    private final VBox results = new VBox(4);
    private final VBox pinsBox = new VBox(6);
    private final VBox groupsBox = new VBox(6);
    private final VBox recentsBox = new VBox(4);
    private final Label status = new Label();
    private final List<AppEntry> all = new ArrayList<>();
    private final List<AppEntry> shown = new ArrayList<>();
    private int cursor = -1;
    private boolean built;

    public StartXView(AppContext ctx, Shell shell) {
        this.ctx = ctx;
        this.shell = shell;
        this.model = new StartX(ctx.settings);
        root.setFitToWidth(true);
        content.setPadding(new Insets(18, 20, 26, 20));
        root.setContent(content);
    }

    @Override public String id() { return "startx"; }
    @Override public String title() { return "Start X"; }
    @Override public Node node() { return root; }

    @Override
    public void onShow() {
        if (!built) build();
        scan();
        refresh();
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
        Label t = new Label(T.t("Start X"));
        t.getStyleClass().add("section-title");
        Label sub = new Label(T.t("Everything installed on this machine, with the ones you keep close held in place."));
        // Said on the page itself, because "Start X" reads like a Start menu replacement and it is not one.
        Label notShell = new Label(T.t("Start X is a dashboard page inside Ryxo. It is not a replacement for the Windows "
                + "Start menu, and it does not change the Windows shell."));
        notShell.getStyleClass().add("metric-note");
        notShell.setWrapText(true);
        sub.getStyleClass().add("section-sub");
        sub.setWrapText(true);

        search.setPromptText(T.t("Type to search applications"));
        search.getStyleClass().add("startx-search");
        search.textProperty().addListener((o, a, b) -> { cursor = -1; refreshResults(); });
        search.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.DOWN) { moveCursor(1); e.consume(); }
            else if (e.getCode() == KeyCode.UP) { moveCursor(-1); e.consume(); }
            else if (e.getCode() == KeyCode.ENTER) { launchCursor(); e.consume(); }
            else if (e.getCode() == KeyCode.ESCAPE) { search.clear(); e.consume(); }
        });

        HBox tools = new HBox(8);
        tools.setAlignment(Pos.CENTER_LEFT);
        Button layout = new Button();
        layout.setOnAction(e -> { model.setGridLayout(!model.gridLayout()); refresh(); });
        layout.textProperty().bind(javafx.beans.binding.Bindings.createStringBinding(
                () -> model.gridLayout() ? T.t("Switch to list") : T.t("Switch to grid")));
        Button refresh = new Button(T.t("Rescan"));
        refresh.setOnAction(e -> { scan(); refresh(); });
        tools.getChildren().addAll(layout, refresh);

        VBox head = new VBox(4, t, sub);
        content.getChildren().addAll(head, notShell, search, tools, section(T.t("Results"), results),
                section(T.t("Pinned"), pinsBox), section(T.t("Groups"), groupsBox),
                section(T.t("Recently started"), recentsBox), status);
    }

    private VBox section(String title, VBox body) {
        Label h = new Label(title);
        h.getStyleClass().add("card-title");
        VBox box = new VBox(6, h, body);
        box.getStyleClass().add("card");
        box.setPadding(new Insets(12));
        return box;
    }

    private void scan() {
        all.clear();
        List<Path> dirs = LauncherIndex.defaultDirs();
        all.addAll(LauncherIndex.scan(dirs));
    }

    private void refresh() {
        refreshResults();
        refreshPins();
        refreshGroups();
        refreshRecents();
        int n = all.size();
        status.setText(n == 0
                ? T.t("No application shortcuts were found on this machine.")
                : T.fmt("{0} applications found.", String.valueOf(n)));
        status.getStyleClass().setAll("section-sub");
    }

    private void refreshResults() {
        results.getChildren().clear();
        String q = search.getText() == null ? "" : search.getText().trim();
        shown.clear();
        shown.addAll(q.isEmpty() ? all.subList(0, Math.min(all.size(), 12)) : LauncherIndex.search(all, q));
        if (shown.isEmpty()) {
            results.getChildren().add(hint(q.isEmpty()
                    ? T.t("Nothing installed to show yet.")
                    : T.t("No application matches that search.")));
            return;
        }
        int limit = Math.min(shown.size(), 12);
        for (int i = 0; i < limit; i++) {
            AppEntry e = shown.get(i);
            results.getChildren().add(row(e, i == cursor));
        }
        if (shown.size() > limit) results.getChildren().add(hint("+" + (shown.size() - limit)));
    }

    private Node row(AppEntry e, boolean selected) {
        HBox row = new HBox(10);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setPadding(new Insets(6, 8, 6, 8));
        row.getStyleClass().add(selected ? "startx-row-selected" : "startx-row");
        Label name = new Label(e.name);
        name.getStyleClass().add("row-title");
        Label where = new Label(e.exec.isEmpty() ? e.path : e.exec);
        where.getStyleClass().add("row-sub");
        where.setMaxWidth(520);
        HBox text = new HBox(10, name, where);
        text.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(text, Priority.ALWAYS);

        Button open = new Button(T.t("Open"));
        open.setOnAction(ev -> start(e));
        Button pin = new Button(model.isPinned(e.key()) ? T.t("Unpin") : T.t("Pin"));
        pin.setOnAction(ev -> { if (model.isPinned(e.key())) model.unpin(e.key()); else model.pin(e); refresh(); });
        row.getChildren().addAll(text, open, pin);
        row.setOnMouseClicked(ev -> { cursor = shown.indexOf(e); refreshResults(); });
        return row;
    }

    private void moveCursor(int delta) {
        cursor = StartX.move(cursor, delta, Math.min(shown.size(), 12));
        refreshResults();
    }

    private void launchCursor() {
        if (cursor >= 0 && cursor < shown.size()) start(shown.get(cursor));
    }

    private void start(AppEntry e) {
        String err = LauncherIndex.launch(e);
        model.recordLaunch(e.key());
        if (err != null && !err.isEmpty()) {
            Alert a = new Alert(Alert.AlertType.WARNING, err, ButtonType.OK);
            a.setHeaderText(T.t("That application did not start"));
            a.showAndWait();
        }
        refreshRecents();
    }

    private void refreshPins() {
        pinsBox.getChildren().clear();
        List<String[]> pins = model.pins();
        if (pins.isEmpty()) {
            pinsBox.getChildren().add(hint(T.t("Nothing is pinned yet. Pin an application from the results above.")));
            return;
        }
        Map<String, List<String>> groups = model.groups();
        for (String[] p : pins) {
            HBox row = new HBox(8);
            row.setAlignment(Pos.CENTER_LEFT);
            Label name = new Label(p[1]);
            name.getStyleClass().add("row-title");
            HBox.setHgrow(name, Priority.ALWAYS);
            Button unpin = new Button(T.t("Unpin"));
            unpin.setOnAction(e -> { model.unpin(p[0]); refresh(); });
            row.getChildren().addAll(name);
            if (!groups.isEmpty()) {
                ComboBox<String> into = new ComboBox<>();
                into.getItems().add(T.t("Move to group"));
                into.getItems().addAll(groups.keySet());
                into.getSelectionModel().selectFirst();
                into.setOnAction(e -> {
                    String g = into.getValue();
                    if (g != null && groups.containsKey(g)) { model.addToGroup(g, p[0]); refresh(); }
                });
                row.getChildren().add(into);
            }
            row.getChildren().add(unpin);
            pinsBox.getChildren().add(row);
        }
    }

    private void refreshGroups() {
        groupsBox.getChildren().clear();
        Map<String, List<String>> groups = model.groups();
        HBox maker = new HBox(8);
        maker.setAlignment(Pos.CENTER_LEFT);
        TextField name = new TextField();
        name.setPromptText(T.t("New group name"));
        Button add = new Button(T.t("Create group"));
        add.setOnAction(e -> { model.createGroup(name.getText()); name.clear(); refresh(); });
        maker.getChildren().addAll(name, add);
        groupsBox.getChildren().add(maker);
        if (groups.isEmpty()) {
            groupsBox.getChildren().add(hint(T.t("No groups yet. A group holds pinned applications together.")));
            return;
        }
        Map<String, String> names = new java.util.HashMap<>();
        for (String[] p : model.pins()) names.put(p[0], p[1]);
        for (Map.Entry<String, List<String>> g : groups.entrySet()) {
            VBox block = new VBox(4);
            HBox head = new HBox(8);
            head.setAlignment(Pos.CENTER_LEFT);
            Label title = new Label(g.getKey());
            title.getStyleClass().add("row-title");
            HBox.setHgrow(title, Priority.ALWAYS);
            Button drop = new Button(T.t("Remove group"));
            drop.setOnAction(e -> { model.removeGroup(g.getKey()); refresh(); });
            head.getChildren().addAll(title, drop);
            block.getChildren().add(head);
            if (g.getValue().isEmpty()) block.getChildren().add(hint(T.t("Empty")));
            for (String key : g.getValue()) {
                HBox item = new HBox(8);
                item.setAlignment(Pos.CENTER_LEFT);
                Label n = new Label(names.getOrDefault(key, key));
                HBox.setHgrow(n, Priority.ALWAYS);
                Button out = new Button(T.t("Take out"));
                out.setOnAction(e -> { model.removeFromGroup(g.getKey(), key); refresh(); });
                item.getChildren().addAll(n, out);
                block.getChildren().add(item);
            }
            groupsBox.getChildren().add(block);
        }
    }

    private void refreshRecents() {
        recentsBox.getChildren().clear();
        List<String> recents = model.recents();
        if (recents.isEmpty()) {
            recentsBox.getChildren().add(hint(T.t("Nothing started from Start X yet.")));
            return;
        }
        Map<String, AppEntry> byKey = new java.util.HashMap<>();
        for (AppEntry e : all) byKey.put(e.key(), e);
        for (String key : recents) {
            AppEntry e = byKey.get(key);
            Label l = new Label(e != null ? e.name : key);
            l.getStyleClass().add("row-sub");
            recentsBox.getChildren().add(l);
        }
    }

    private Label hint(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("section-sub");
        l.setWrapText(true);
        return l;
    }
}

package com.dsx.ui.views;

import com.dsx.i18n.T;
import com.dsx.explorer.Explorer;
import com.dsx.ui.AppContext;
import com.dsx.ui.Shell;
import com.dsx.ui.View;
import com.dsx.ui.components.Card;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputDialog;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

/**
 * Files: the folders and files on this machine, listed in the running theme's own list.
 *
 * <p>The rows carry their own style classes, so the theme's "file lists" part has a real surface instead of a promise.
 * Everything here comes from the disk: a folder that cannot be read says why, an empty folder says it is empty, and
 * nothing is listed that is not there.
 */
public final class FilesView implements View {

    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("d MMM yyyy HH:mm");

    private final AppContext ctx;
    private final Shell shell;
    private final Explorer explorer = new Explorer();
    private final ScrollPane root = new ScrollPane();
    private final VBox content = new VBox(14);
    private final VBox rows = new VBox(2);
    private final TextField filter = new TextField();
    private final Label pathLabel = new Label();
    private final Label status = new Label();
    private final ComboBox<String> sortBox = new ComboBox<>();
    private Path current;
    private boolean built;

    public FilesView(AppContext ctx, Shell shell) {
        this.ctx = ctx;
        this.shell = shell;
        root.setFitToWidth(true);
        content.setPadding(new Insets(18, 20, 26, 20));
        root.setContent(content);
    }

    @Override public String id() { return "files"; }
    @Override public String title() { return "Files"; }
    @Override public Node node() { return root; }

    @Override
    public void onShow() {
        if (!built) build();
        if (current == null) {
            String start = com.dsx.core.BuildFlags.testProperty("dsx.filesStart", "");
            go(start.isBlank() ? Path.of(System.getProperty("user.home", ".")) : Path.of(start));
        }
        else refresh();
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
        Label t = new Label(T.t("Files"));
        t.getStyleClass().add("section-title");
        Label sub = new Label(T.t("The folders and files on this machine, in the running theme's own list. Nothing is shown that is not on disk."));
        sub.getStyleClass().add("section-sub");
        sub.setWrapText(true);
        titles.getChildren().addAll(t, sub);

        Button back = new Button("\u2039");
        back.getStyleClass().add("ghost-button");
        back.setOnAction(e -> { Path p = explorer.back(); if (p != null) { current = p; refresh(); } });
        Button forward = new Button("\u203A");
        forward.getStyleClass().add("ghost-button");
        forward.setOnAction(e -> { Path p = explorer.forward(); if (p != null) { current = p; refresh(); } });
        Button up = new Button(T.t("Up"));
        up.getStyleClass().add("ghost-button");
        up.setOnAction(e -> {
            Path parent = current == null ? null : current.getParent();
            if (parent != null) go(parent);
        });
        Button refresh = new Button(T.t("Refresh"));
        refresh.getStyleClass().add("ghost-button");
        refresh.setOnAction(e -> refresh());
        Button newFolder = new Button(T.t("New folder"));
        newFolder.getStyleClass().add("ghost-button");
        newFolder.setOnAction(e -> createFolder());

        pathLabel.getStyleClass().add("metric-small");
        pathLabel.setWrapText(true);
        HBox.setHgrow(pathLabel, Priority.ALWAYS);

        filter.setPromptText(T.t("Search"));
        filter.getStyleClass().add("search-field");
        filter.textProperty().addListener((o, a, b) -> refresh());

        sortBox.getItems().setAll(T.t("Name"), T.t("Size"), T.t("Modified"), T.t("Kind"));
        sortBox.setValue(T.t("Name"));
        sortBox.valueProperty().addListener((o, a, b) -> {
            explorer.sortBy(sortFor(b));
            refresh();
        });
        Button direction = new Button(T.t(explorer.ascending() ? "A\u2192Z" : "Z\u2192A"));
        direction.getStyleClass().add("ghost-button");
        direction.setOnAction(e -> {
            explorer.sortBy(explorer.sort());
            direction.setText(T.t(explorer.ascending() ? "A\u2192Z" : "Z\u2192A"));
            refresh();
        });

        HBox tools = new HBox(8, back, forward, up, refresh, newFolder, sortBox, direction);
        tools.setAlignment(Pos.CENTER_LEFT);
        HBox searchRow = new HBox(8, pathLabel, filter);
        searchRow.setAlignment(Pos.CENTER_LEFT);

        status.getStyleClass().add("metric-note");
        status.setWrapText(true);

        rows.getStyleClass().add("file-list");
        Card card = new Card(T.t("Files")).withAccentBar();
        card.setBody(rows);

        content.getChildren().addAll(titles, tools, searchRow, status, card);
    }

    private static Explorer.Sort sortFor(String label) {
        if (label == null) return Explorer.Sort.NAME;
        if (label.equals(T.t("Size"))) return Explorer.Sort.SIZE;
        if (label.equals(T.t("Modified"))) return Explorer.Sort.MODIFIED;
        if (label.equals(T.t("Kind"))) return Explorer.Sort.KIND;
        return Explorer.Sort.NAME;
    }

    private void go(Path dir) {
        explorer.visit(dir);
        current = dir;
        refresh();
    }

    private void refresh() {
        if (!built || current == null) return;
        pathLabel.setText(Explorer.breadcrumb(current));
        rows.getChildren().clear();
        Explorer.Listing listing = explorer.list(current, filter.getText());
        if (listing.error != null && !listing.error.isBlank()) {
            status.setText(listing.error);
        } else {
            status.setText(T.fmt("{0} items", String.valueOf(listing.entries.size())));
        }
        if (listing.entries.isEmpty() && (listing.error == null || listing.error.isBlank())) {
            Label empty = new Label(T.t("This folder is empty."));
            empty.getStyleClass().add("metric-note");
            rows.getChildren().add(empty);
            return;
        }
        for (Explorer.Entry e : listing.entries) rows.getChildren().add(row(e));
    }

    private Node row(Explorer.Entry e) {
        HBox box = new HBox(10);
        box.setAlignment(Pos.CENTER_LEFT);
        box.setPadding(new Insets(6, 8, 6, 8));
        box.getStyleClass().add("file-row");
        if (e.directory) box.getStyleClass().add("file-row-folder");

        Label glyph = new Label(e.directory ? "\u25B8" : "\u25AB");
        glyph.getStyleClass().add("file-glyph");

        VBox text = new VBox(1);
        Label name = new Label(e.name);
        name.getStyleClass().add("file-name");
        Label kind = new Label(e.directory ? T.t("Folder") : e.kind().toUpperCase(java.util.Locale.ROOT));
        kind.getStyleClass().add("file-kind");
        text.getChildren().addAll(name, kind);
        HBox.setHgrow(text, Priority.ALWAYS);

        Label size = new Label(e.humanSize());
        size.getStyleClass().add("file-size");
        Label when = new Label(WHEN.format(Instant.ofEpochMilli(e.modified).atZone(ZoneId.systemDefault())));
        when.getStyleClass().add("file-modified");

        Button renameButton = new Button(T.t("Rename"));
        renameButton.getStyleClass().add("file-action");
        renameButton.setOnAction(ev -> askRename(e));
        Button deleteButton = new Button(T.t("Delete"));
        deleteButton.getStyleClass().add("file-action");
        deleteButton.setOnAction(ev -> askDelete(e));
        // The row opens on a double click, so a click that lands on one of these must not also count as one.
        for (Button b : new Button[] {renameButton, deleteButton}) {
            b.addEventFilter(javafx.scene.input.MouseEvent.MOUSE_CLICKED, javafx.event.Event::consume);
        }
        // The row is already full of a name, a size and a date, so a narrow window squeezes these two below the width
        // their words need and the label is clipped. They keep their own width and the name column gives way.
        renameButton.setMinWidth(Region.USE_PREF_SIZE);
        deleteButton.setMinWidth(Region.USE_PREF_SIZE);
        HBox actions = new HBox(6, renameButton, deleteButton);
        actions.setAlignment(Pos.CENTER_RIGHT);

        box.getChildren().addAll(glyph, text, size, when, actions);
        box.setOnMouseClicked(ev -> {
            if (ev.getClickCount() >= 2) {
                if (e.directory) go(e.path);
                else open(e.path);
            }
        });
        return box;
    }

    private void open(Path file) {
        try {
            if (java.awt.Desktop.isDesktopSupported()
                    && java.awt.Desktop.getDesktop().isSupported(java.awt.Desktop.Action.OPEN)) {
                java.awt.Desktop.getDesktop().open(file.toFile());
                return;
            }
            ctx.notifications.warn(T.t("Files"), T.t("This desktop does not offer a way to open a file from here."));
        } catch (Exception ex) {
            ctx.notifications.warn(T.t("Files"), com.dsx.core.Log.describe(ex));
        }
    }

    /** Asks for a new name and renames the entry on disk. A cancelled dialog changes nothing. */
    private void askRename(Explorer.Entry e) {
        TextInputDialog dialog = new TextInputDialog(e.name);
        dialog.setTitle(T.t("Rename"));
        dialog.setHeaderText(T.t("Rename"));
        dialog.setContentText(T.t("Name"));
        Optional<String> answer = dialog.showAndWait();
        FileActions.RenameAsk ask = FileActions.readRenameAnswer(e.name, answer);
        if (ask == FileActions.RenameAsk.CANCELLED || ask == FileActions.RenameAsk.UNCHANGED) return;
        renameEntry(e.path, answer.get().trim());
    }

    /** Confirms, then deletes the entry from the disk. A dismissed dialog changes nothing. */
    private void askDelete(Explorer.Entry e) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle(T.t("Delete"));
        alert.setHeaderText(T.fmt("Delete {0}?", e.name));
        alert.setContentText(T.t("It is removed from the disk, not just from this list."));
        if (!FileActions.deleteConfirmed(alert.showAndWait())) return;
        deleteEntry(e.path);
    }

    /**
     * Renames the entry at {@code p} on disk and redraws the list from the disk. Returns the reason it was refused, or
     * an empty string when the name really changed.
     */
    public String renameEntry(Path p, String newName) {
        String problem = explorer.rename(p, newName);
        if (problem != null && !problem.isBlank()) {
            ctx.notifications.warn(T.t("Rename"), problem);
            return problem;
        }
        Path target = p.resolveSibling(newName.trim());
        if (p.equals(current)) {
            // The folder being looked at was renamed, so the page follows it rather than showing a path that is gone.
            explorer.visit(target);
            current = target;
        }
        refresh();
        ctx.notifications.success(T.t("Rename"), T.fmt("Renamed to {0}", newName.trim()));
        return "";
    }

    /**
     * Deletes the entry at {@code p} from the disk and redraws the list from the disk. Returns the reason it was
     * refused, or an empty string when the entry is really gone.
     */
    public String deleteEntry(Path p) {
        if (p != null && p.equals(current)) {
            String refusal = T.t("That is the folder you are looking at, so it was not deleted.");
            ctx.notifications.warn(T.t("Delete"), refusal);
            return refusal;
        }
        String problem = explorer.delete(p);
        if (problem != null && !problem.isBlank()) {
            ctx.notifications.warn(T.t("Delete"), problem);
            return problem;
        }
        refresh();
        ctx.notifications.success(T.t("Delete"), T.fmt("Deleted {0}", p == null ? "" : p.getFileName().toString()));
        return "";
    }

    private void createFolder() {
        if (current == null) return;
        TextInputDialog dialog = new TextInputDialog();
        dialog.setTitle(T.t("New folder"));
        dialog.setHeaderText(T.t("Type a name"));
        dialog.setContentText(T.t("Name"));
        Optional<String> name = dialog.showAndWait();
        if (name.isEmpty() || name.get().isBlank()) return;
        String problem = explorer.newFolder(current, name.get().trim());
        if (problem != null) ctx.notifications.warn(T.t("New folder"), problem);
        refresh();
    }

    /** True when the folder exists, which the page uses before it claims to be showing one. */
    public boolean showing(Path dir) { return dir != null && Files.isDirectory(dir); }

    /** The rows currently on screen, for a test that does not want to reach into the scene graph. */
    public List<Explorer.Entry> listed() { return explorer.list(current, filter.getText()).entries; }
}

package com.dsx.ui.views;

import com.dsx.i18n.T;
import com.dsx.recovery.Backup;
import com.dsx.ui.AppContext;
import com.dsx.ui.Shell;
import com.dsx.ui.View;
import com.dsx.ui.components.Card;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.nio.file.Path;
import java.util.List;

/** Recovery and backup: make a backup of this app's own data, verify one, restore one. */
public final class RecoveryView implements View {
    private final AppContext ctx;
    private final Shell shell;
    private final ScrollPane root = new ScrollPane();
    private final VBox content = new VBox(14);
    private final ListView<String> history = new ListView<>();
    private final Label details = new Label();
    private final Label backupResult = new Label();
    private final Label restoreResult = new Label();
    private final Label count = new Label();
    private boolean built;
    private List<Path> files = List.of();

    public RecoveryView(AppContext ctx, Shell shell) {
        this.ctx = ctx;
        this.shell = shell;
        root.setFitToWidth(true);
        content.setPadding(new Insets(18, 20, 26, 20));
        root.setContent(content);
    }

    @Override public String id() { return "recovery"; }
    @Override public String title() { return T.t("Recovery & Backup"); }
    @Override public Node node() { return root; }

    @Override public void onShow() {
        if (!built) build();
        refresh();
    }

    private void build() {
        built = true;

        VBox titles = new VBox(2);
        Label t = new Label(T.t("Recovery & backup"));
        t.getStyleClass().add("section-title");
        Label sub = new Label(T.t("A backup holds this app's own data: settings, profiles, theme choices and widget layouts. "
                + "Your model key is left out on purpose, so a backup can be moved or shared without handing over a credential. "
                + "A restore copies the current state to a new backup first, so it can be undone."));
        sub.getStyleClass().add("section-sub");
        sub.setWrapText(true);
        titles.getChildren().addAll(t, sub);

        Card make = new Card(T.t("MAKE A BACKUP")).withAccentBar();
        count.getStyleClass().addAll("badge", "badge-ok");
        make.headerRight(count);
        Label where = new Label(T.t("Backups are written to the backups folder inside this app's data folder. "
                + "Logs and the model key are never included."));
        where.getStyleClass().add("metric-note");
        where.setWrapText(true);
        Button now = new Button(T.t("Create backup now"));
        now.getStyleClass().add("primary-button");
        now.setOnAction(e -> {
            try {
                Backup.Summary s = Backup.create(com.dsx.ui.DsxApp.version());
                backupResult.setText(T.t("Made") + " " + s.file.getFileName() + " - " + s.entries.size() + " "
                        + T.t("files, checksums recorded") + ".");
                refresh();
            } catch (Exception ex) {
                backupResult.setText(T.t("The backup failed") + ": " + com.dsx.core.Log.describe(ex));
            }
        });
        backupResult.getStyleClass().add("metric-note");
        backupResult.setWrapText(true);
        HBox row = new HBox(8, now);
        row.setAlignment(Pos.CENTER_LEFT);
        make.setBody(new VBox(8, where, row, backupResult));

        Card restore = new Card(T.t("RESTORE")).withAccentBar();
        history.setPrefHeight(140);
        history.setMaxHeight(170);
        history.setMinHeight(110);
        history.getSelectionModel().selectedIndexProperty().addListener((o, ov, nv) -> showDetails());
        details.getStyleClass().add("metric-note");
        details.setWrapText(true);

        Button verify = new Button(T.t("Verify"));
        verify.getStyleClass().add("ghost-button");
        verify.setOnAction(e -> {
            Path p = selected();
            if (p == null) { restoreResult.setText(T.t("Pick a backup first.")); return; }
            try {
                restoreResult.setText(Backup.inspect(p).describe());
            } catch (Exception ex) {
                restoreResult.setText(T.t("Cannot read that file") + ": " + com.dsx.core.Log.describe(ex));
            }
        });
        Button doRestore = new Button(T.t("Restore this backup"));
        doRestore.getStyleClass().add("danger-button");
        doRestore.setOnAction(e -> {
            Path p = selected();
            if (p == null) { restoreResult.setText(T.t("Pick a backup first.")); return; }
            Alert a = new Alert(Alert.AlertType.CONFIRMATION);
            a.setTitle(T.t("Restore a backup"));
            a.setHeaderText(T.t("Replace the current settings with this backup?"));
            a.setContentText(p.getFileName() + "\n" + T.t("The current state is copied to a new backup before anything is replaced."));
            ButtonType yes = new ButtonType(T.t("Restore"), ButtonBar.ButtonData.YES);
            ButtonType no = new ButtonType(T.t("Cancel"), ButtonBar.ButtonData.CANCEL_CLOSE);
            a.getButtonTypes().setAll(no, yes);
            if (a.showAndWait().filter(b -> b == yes).isEmpty()) {
                restoreResult.setText(T.t("Restore cancelled; nothing was changed."));
                return;
            }
            try {
                List<String> written = Backup.restore(p, com.dsx.ui.DsxApp.version());
                restoreResult.setText(T.t("Restored") + " " + written.size() + " " + T.t("files") + ". "
                        + T.t("A copy of the previous state is in the backups folder."));
                refresh();
            } catch (Exception ex) {
                restoreResult.setText(T.t("The restore failed") + ": " + com.dsx.core.Log.describe(ex));
            }
        });
        HBox actions = new HBox(8, verify, doRestore);
        actions.setAlignment(Pos.CENTER_LEFT);
        restoreResult.getStyleClass().add("metric-note");
        restoreResult.setWrapText(true);
        restore.setBody(new VBox(8, history, details, actions, restoreResult));

        content.getChildren().addAll(titles, make, restore);
    }

    private Path selected() {
        int i = history.getSelectionModel().getSelectedIndex();
        return i < 0 || i >= files.size() ? null : files.get(i);
    }

    private void showDetails() {
        Path p = selected();
        if (p == null) { details.setText(""); return; }
        try {
            details.setText(Backup.inspect(p).describe());
        } catch (Exception ex) {
            details.setText(T.t("Cannot read that file") + ": " + com.dsx.core.Log.describe(ex));
        }
    }

    private void refresh() {
        files = Backup.history();
        history.getItems().clear();
        for (Path p : files) {
            long kb = 0;
            try { kb = Math.max(1, java.nio.file.Files.size(p) / 1024); } catch (Exception ignored) { }
            history.getItems().add(p.getFileName() + "  (" + kb + " KB)");
        }
        count.setText(files.isEmpty() ? T.t("NO BACKUPS YET")
                : files.size() == 1 ? "1 " + T.t("BACKUP") : files.size() + " " + T.t("BACKUPS"));
        history.setPrefHeight(Math.min(170, 44 + 34 * Math.max(1, files.size())));
        if (!files.isEmpty()) history.getSelectionModel().select(0);
        showDetails();
    }
}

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
        Label t = new Label(T.t("Recovery & backup"));
        t.getStyleClass().add("section-title");
        String subText = T.t("A backup holds this app's own data: settings, profiles, theme choices and widget layouts. "
                + "Your model key is left out on purpose, so a backup can be moved or shared without handing over a credential. "
                + "A restore copies the current state to a new backup first, so it can be undone.");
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
                backupResult.setText(T.t("The backup failed") + ": " + com.dsx.core.Log.describeForPerson(ex));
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
                restoreResult.setText(T.t("Cannot read that file") + ": " + com.dsx.core.Log.describeForPerson(ex));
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
                restoreResult.setText(T.t("The restore failed") + ": " + com.dsx.core.Log.describeForPerson(ex));
            }
        });
        HBox actions = new HBox(8, verify, doRestore);
        actions.setAlignment(Pos.CENTER_LEFT);
        restoreResult.getStyleClass().add("metric-note");
        restoreResult.setWrapText(true);
        restore.setBody(new VBox(8, history, details, actions, restoreResult));

        content.getChildren().addAll(titles, make, restore, uninstallCard());
    }


    /**
     * What the app has put on this machine, by kind, with what an uninstall would take and what an upgrade keeps.
     *
     * <p>The removal itself never touches the user's own files: the inventory refuses them even when a plan contains
     * them, and this card says so rather than offering a button that would fail.
     */
    private Card uninstallCard() {
        Card card = new Card(T.t("Uninstall and upgrade")).withAccentBar();
        com.dsx.core.UninstallInventory inv;
        try {
            inv = new com.dsx.core.UninstallInventory(com.dsx.core.AppPaths.root()).scan();
        } catch (Exception e) {
            card.setBody(new Label(T.t("The data folder could not be read") + ": " + com.dsx.core.Log.describe(e)));
            return card;
        }
        VBox box = new VBox(8);
        Label intro = new Label(T.t("Everything the app keeps in its data folder, sorted by what it is. "
                + "Your own files are never removed by the app."));
        intro.setWrapText(true);
        intro.getStyleClass().add("metric-note");
        box.getChildren().add(intro);

        java.util.Map<com.dsx.core.UninstallInventory.Kind, javafx.scene.control.CheckBox> keeps = new java.util.LinkedHashMap<>();
        for (com.dsx.core.UninstallInventory.Kind kind : inv.kindsPresent()) {
            HBox row = new HBox(10);
            row.setAlignment(Pos.CENTER_LEFT);
            Label name = new Label(T.t(kind.label));
            name.setMinWidth(150);
            Label size = new Label(inv.countOf(kind) + " " + T.t(inv.countOf(kind) == 1 ? "file" : "files") + " · "
                    + com.dsx.core.UninstallInventory.humanBytes(inv.bytesOf(kind)));
            size.getStyleClass().add("metric-note");
            javafx.scene.layout.Region spacer = new javafx.scene.layout.Region();
            HBox.setHgrow(spacer, javafx.scene.layout.Priority.ALWAYS);
            javafx.scene.control.CheckBox keep = new javafx.scene.control.CheckBox(T.t("Keep"));
            keep.setSelected(kind.keptByDefault);
            keeps.put(kind, keep);
            row.getChildren().addAll(name, size, spacer, keep);
            box.getChildren().add(row);
        }

        Label planText = new Label(T.t("Nothing chosen yet. Show the plan to see exactly what would go."));
        planText.setWrapText(true);
        planText.getStyleClass().add("metric-note");
        final com.dsx.core.UninstallInventory.Plan[] plan = {null};
        final com.dsx.core.UninstallInventory inventory = inv;

        javafx.scene.control.Button preview = new javafx.scene.control.Button(T.t("Show the plan"));
        preview.setOnAction(e -> {
            java.util.Set<com.dsx.core.UninstallInventory.Kind> keepSet =
                    java.util.EnumSet.noneOf(com.dsx.core.UninstallInventory.Kind.class);
            for (java.util.Map.Entry<com.dsx.core.UninstallInventory.Kind, javafx.scene.control.CheckBox> en : keeps.entrySet()) {
                if (en.getValue().isSelected()) keepSet.add(en.getKey());
            }
            com.dsx.core.UninstallInventory.Plan p = inventory.planRemoval(keepSet, false);
            plan[0] = p;
            StringBuilder text = new StringBuilder(p.summary());
            if (p.refused()) text.append(" · ").append(p.refusals.size())
                    .append(" ").append(T.t("of your own files stay, whatever you choose here"));
            planText.setText(text.toString());
        });

        javafx.scene.control.Button remove = new javafx.scene.control.Button(T.t("Remove what is not kept"));
        remove.setOnAction(e -> {
            if (plan[0] == null) {
                planText.setText(T.t("Show the plan first, so nothing goes that you have not seen."));
                return;
            }
            javafx.scene.control.Alert confirm = new javafx.scene.control.Alert(
                    javafx.scene.control.Alert.AlertType.CONFIRMATION, plan[0].summary(),
                    javafx.scene.control.ButtonType.CANCEL, javafx.scene.control.ButtonType.OK);
            confirm.setHeaderText(T.t("Remove the files listed in the plan?"));
            confirm.initOwner(root.getScene() == null ? null : root.getScene().getWindow());
            if (confirm.showAndWait().orElse(javafx.scene.control.ButtonType.CANCEL) != javafx.scene.control.ButtonType.OK) {
                planText.setText(T.t("Nothing was removed."));
                return;
            }
            try {
                int n = inventory.execute(plan[0]);
                planText.setText(n + " " + T.t("files removed") + " · "
                        + com.dsx.core.UninstallInventory.humanBytes(plan[0].bytesFreed) + " " + T.t("freed"));
                refresh();
            } catch (Exception ex) {
                planText.setText(T.t("Nothing was removed") + ": " + com.dsx.core.Log.describeForPerson(ex));
            }
        });
        HBox actions = new HBox(8, preview, remove);
        actions.setAlignment(Pos.CENTER_LEFT);

        com.dsx.core.UninstallInventory.Plan upgrade = inventory.planUpgrade();
        Label upgradeLine = new Label(T.t("An upgrade keeps") + " " + upgrade.keep.size() + " " + T.t("files")
                + ": " + T.t("settings, profiles, downloaded themes and skins, optional resources and your own files")
                + ".");
        upgradeLine.setWrapText(true);
        upgradeLine.getStyleClass().add("metric-note");

        box.getChildren().addAll(planText, actions, upgradeLine);
        card.setBody(box);
        return card;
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
            details.setText(T.t("Cannot read that file") + ": " + com.dsx.core.Log.describeForPerson(ex));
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

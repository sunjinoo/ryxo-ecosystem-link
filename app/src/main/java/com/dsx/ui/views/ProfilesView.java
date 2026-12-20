package com.dsx.ui.views;

import com.dsx.core.Profile;
import com.dsx.i18n.T;
import com.dsx.profiles.ProfileEngine;
import com.dsx.profiles.ProfileStore;
import com.dsx.ui.AppContext;
import com.dsx.ui.Shell;
import com.dsx.ui.View;
import com.dsx.ui.components.Card;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.FileChooser;

import java.io.File;
import java.nio.file.Path;
import java.util.List;

/**
 * Profiles: named snapshots of the whole desktop - theme or composition, widgets and their places,
 * wallpaper and fit, language, effects and which automation rules are on - saved as files and put
 * back with one action.
 */
public final class ProfilesView implements View {

    private final AppContext ctx;
    private final Shell shell;
    private final ScrollPane root = new ScrollPane();
    private final VBox content = new VBox(14);
    private final VBox listBox = new VBox(8);
    private final VBox historyBox = new VBox(8);
    private boolean built;

    public ProfilesView(AppContext ctx, Shell shell) {
        this.ctx = ctx;
        this.shell = shell;
        root.setFitToWidth(true);
        content.setPadding(new Insets(18, 20, 26, 20));
        // The column fills the viewport (fitToWidth), so its own minimum only needs to be its padding. Left at its
        // computed minimum it is wider than the viewport whenever the window is narrow, and a ScrollPane places its
        // content against the viewport's leading edge: the surplus ran off the right in English, inside the clip, and
        // off the LEFT in Arabic, where the column is the leftmost thing in the window. Measured on the dashboard,
        // which carried the same shape: at a 700-wide window its hero sat at x=-5 in Arabic and x=249 in English.
        content.setMinWidth(0);
        root.setContent(content);
    }

    @Override public String id() { return "profiles"; }
    @Override public String title() { return T.t("Profiles"); }
    @Override public Node node() { return root; }

    @Override
    public void onShow() {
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
        Label t = new Label(T.t("Profiles"));
        t.getStyleClass().add("section-title");
        Label sub = new Label(T.t("A profile remembers the whole desktop: the theme, the widgets and where they sit, "
                + "the wallpaper, the language, the effects setting and which rules are on. Applying one puts all of it back."));
        sub.getStyleClass().add("section-sub");
        sub.setWrapText(true);
        titles.getChildren().addAll(t, sub);
        content.getChildren().addAll(titles, savedCard(), createCard(), historyCard(), importCard());
    }

    private Card savedCard() {
        Card c = new Card(T.t("SAVED PROFILES")).withAccentBar();
        listBox.setFillWidth(true);
        c.setBody(listBox);
        return c;
    }

    private Card createCard() {
        Card c = new Card(T.t("SAVE THE CURRENT DESKTOP")).withAccentBar();
        TextField name = new TextField();
        name.setPromptText(T.t("Profile name"));
        name.setPrefWidth(280);
        Button save = new Button(T.t("Save as profile"));
        save.getStyleClass().add("primary-button");
        save.setOnAction(e -> {
            Profile p = ProfileEngine.capture(ctx, name.getText());
            Path f = ProfileStore.save(p);
            if (f == null) {
                ctx.notifications.error("Profile not saved", "The profile file could not be written.");
            } else {
                name.clear();
                ctx.notifications.success("Profile saved", p.name + " - " + f.getFileName());
                refresh();
            }
        });
        HBox row = new HBox(10, name, save);
        row.setAlignment(Pos.CENTER_LEFT);
        Label note = new Label(T.t("It records the state as it is now. Changing the desktop afterwards does not change the profile until you update it."));
        note.getStyleClass().add("metric-note");
        note.setWrapText(true);
        VBox box = new VBox(10, row, note);
        c.setBody(box);
        return c;
    }

    private Card historyCard() {
        Card c = new Card(T.t("PREVIOUS STATES")).withAccentBar();
        c.subtitle(T.t("Every switch keeps what the desktop looked like before it, so a profile you did not like can be undone."));
        historyBox.setFillWidth(true);
        c.setBody(historyBox);
        return c;
    }

    private void refreshHistory() {
        historyBox.getChildren().clear();
        List<Profile> past = ProfileStore.history();
        if (past.isEmpty()) {
            Label l = new Label(T.t("Nothing recorded yet. The first switch will keep a copy of the state before it."));
            l.getStyleClass().add("metric-note");
            historyBox.getChildren().add(l);
            return;
        }
        int shown = 0;
        for (Profile h : past) {
            if (shown++ >= 6) break;
            VBox text = new VBox(2);
            Label name = new Label(h.name);
            name.getStyleClass().add("metric-small");
            Label desc = new Label(h.describe());
            desc.getStyleClass().add("metric-note");
            desc.setWrapText(true);
            text.getChildren().addAll(name, desc);
            HBox.setHgrow(text, Priority.ALWAYS);
            Button back = new Button(T.t("Restore"));
            back.getStyleClass().add("ghost-button");
            back.setOnAction(e -> {
                ProfileEngine.Applied a = ProfileEngine.apply(ctx, h);
                shell.refreshThemeChips(ctx.themeEngine.current());
                ctx.notifications.success("Previous state restored", a.summary());
                refresh();
            });
            HBox row = new HBox(12, text, back);
            row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().add("hero");
            row.setPadding(new Insets(10));
            historyBox.getChildren().add(row);
        }
    }

    private Card importCard() {
        Card c = new Card(T.t("IMPORT AND EXPORT")).withAccentBar();
        Button imp = new Button(T.t("Import a profile file"));
        imp.getStyleClass().add("ghost-button");
        imp.setOnAction(e -> {
            FileChooser fc = new FileChooser();
            fc.setTitle(T.t("Choose a profile file"));
            fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("Profile JSON", "*.json"));
            File f = fc.showOpenDialog(node().getScene() == null ? null : node().getScene().getWindow());
            if (f == null) return;
            try {
                Profile p = ProfileStore.importFrom(f.toPath());
                java.util.List<String> problems = ProfileEngine.validate(p);
                if (!problems.isEmpty()) {
                    Alert warn = new Alert(Alert.AlertType.CONFIRMATION);
                    warn.setHeaderText(T.t("This profile has problems"));
                    warn.setContentText(T.t("Nothing has been applied. The file names things this build does not have:")
                            + "\n\n- " + String.join("\n- ", problems)
                            + "\n\n" + T.t("Import it anyway and it will report these again when you apply it?"));
                    java.util.Optional<ButtonType> answer = warn.showAndWait();
                    if (answer.isEmpty() || answer.get() != ButtonType.OK) return;
                    p.note = "Imported with problems: " + String.join("; ", problems);
                }
                ProfileStore.save(p);
                ctx.notifications.success("Profile imported", p.name);
                refresh();
            } catch (Exception ex) {
                ctx.notifications.error("Profile not imported", com.dsx.core.Log.describe(ex));
            }
        });
        Label note = new Label(T.t("A profile is a JSON file in the application's data folder. Export copies it somewhere else; import adds a copy under a new id so it cannot overwrite an existing profile."));
        note.getStyleClass().add("metric-note");
        note.setWrapText(true);
        c.setBody(new VBox(10, imp, note));
        return c;
    }

    private void refresh() {
        listBox.getChildren().clear();
        seedIfFirstRun();
        List<Profile> profiles = ProfileStore.list();
        if (profiles.isEmpty()) {
            Label l = new Label(T.t("No profiles yet. Set the desktop the way you want it, then save it here."));
            l.getStyleClass().add("metric-note");
            listBox.getChildren().add(l);
            refreshHistory();
            return;
        }
        for (Profile p : profiles) listBox.getChildren().add(row(p));
        refreshHistory();
    }

    /** The starter profiles the specification names, written once, only when there are none. */
    private void seedIfFirstRun() {
        if (ctx.settings.getBool("profiles.seeded", false)) return;
        if (!ProfileStore.list().isEmpty()) { ctx.settings.set("profiles.seeded", true); return; }
        for (Profile p : ProfileEngine.presets()) ProfileStore.save(p);
        ctx.settings.set("profiles.seeded", true);
        ctx.settings.save();
    }

    private Node row(Profile p) {
        VBox text = new VBox(3);
        HBox nameRow = new HBox(8);
        nameRow.setAlignment(Pos.CENTER_LEFT);
        // A preset carries an English name; a profile the person named keeps its own words, because the table
        // returns what it was given when there is no row.
        Label name = new Label(T.t(p.name));
        name.getStyleClass().add("metric-small");
        nameRow.getChildren().add(name);
        if (p.id.equals(ctx.settings.getString("profiles.active", ""))) {
            Label active = new Label(T.t("ACTIVE"));
            active.getStyleClass().add("badge");
            active.setStyle("-fx-background-color: rgba(47,129,247,0.18); -fx-text-fill: #7fb0ff;");
            nameRow.getChildren().add(active);
        }
        Label desc = new Label(p.describe());
        desc.getStyleClass().add("metric-note");
        desc.setWrapText(true);
        text.getChildren().addAll(nameRow, desc);
        HBox.setHgrow(text, Priority.ALWAYS);

        Button apply = new Button(T.t("Apply"));
        apply.getStyleClass().add("primary-button");
        apply.setOnAction(e -> {
            ProfileEngine.Applied a = ProfileEngine.apply(ctx, p);
            shell.refreshThemeChips(ctx.themeEngine.current());
            if (a.ok()) ctx.notifications.success("Profile applied", p.name + ". " + a.summary());
            else ctx.notifications.warn("Profile applied with gaps", a.summary());
            refresh();
        });

        Button update = new Button(T.t("Update"));
        update.getStyleClass().add("ghost-button");
        update.setOnAction(e -> {
            Profile now = ProfileEngine.capture(ctx, p.name);
            now.id = p.id;
            now.note = p.note;
            ProfileStore.save(now);
            ctx.notifications.success("Profile updated", p.name);
            refresh();
        });

        Button duplicate = new Button(T.t("Duplicate"));
        duplicate.getStyleClass().add("ghost-button");
        duplicate.setOnAction(e -> {
            Profile copy = ProfileEngine.duplicate(p, p.name + " copy");
            ProfileStore.save(copy);
            ctx.notifications.success("Profile duplicated", copy.name);
            refresh();
        });

        Button rename = new Button(T.t("Rename"));
        rename.getStyleClass().add("ghost-button");
        rename.setOnAction(e -> {
            TextInputDialog d = new TextInputDialog(p.name);
            d.setHeaderText(T.t("Rename this profile"));
            d.setContentText(T.t("Name"));
            d.showAndWait().ifPresent(v -> {
                if (v.isBlank()) return;
                p.name = v.trim();
                ProfileStore.save(p);
                refresh();
            });
        });

        Button export = new Button(T.t("Export"));
        export.getStyleClass().add("ghost-button");
        export.setOnAction(e -> {
            FileChooser fc = new FileChooser();
            fc.setTitle(T.t("Save a copy of this profile"));
            fc.setInitialFileName(p.name.replaceAll("[^A-Za-z0-9 _-]", "").trim() + ".json");
            fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("Profile JSON", "*.json"));
            File f = fc.showSaveDialog(node().getScene() == null ? null : node().getScene().getWindow());
            if (f == null) return;
            try {
                ProfileStore.exportTo(p, f.toPath());
                ctx.notifications.success("Profile exported", f.getAbsolutePath());
            } catch (Exception ex) {
                ctx.notifications.error("Profile not exported", com.dsx.core.Log.describe(ex));
            }
        });

        Button delete = new Button(T.t("Delete"));
        delete.getStyleClass().add("ghost-button");
        delete.setOnAction(e -> {
            Alert a = new Alert(Alert.AlertType.CONFIRMATION);
            a.setHeaderText(T.t("Delete this profile?"));
            a.setContentText(p.name + T.t(" - the file is removed from disk. This does not change the desktop."));
            a.showAndWait().filter(b -> b == ButtonType.OK).ifPresent(b -> {
                ProfileStore.delete(p);
                refresh();
            });
        });

        HBox actions = new HBox(8, apply, update, duplicate, rename, export, delete);
        actions.setAlignment(Pos.CENTER_RIGHT);
        actions.setMinWidth(Region.USE_PREF_SIZE);
        HBox row = new HBox(14, text, actions);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("hero");
        row.setPadding(new Insets(12));
        return row;
    }
}

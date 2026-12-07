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
    private boolean built;

    public ProfilesView(AppContext ctx, Shell shell) {
        this.ctx = ctx;
        this.shell = shell;
        root.setFitToWidth(true);
        content.setPadding(new Insets(18, 20, 26, 20));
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
        content.getChildren().addAll(titles, savedCard(), createCard(), importCard());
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
                ProfileStore.save(p);
                ctx.notifications.success("Profile imported", p.name);
                refresh();
            } catch (Exception ex) {
                ctx.notifications.error("Profile not imported", ex.getMessage());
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
        List<Profile> profiles = ProfileStore.list();
        if (profiles.isEmpty()) {
            Label l = new Label(T.t("No profiles yet. Set the desktop the way you want it, then save it here."));
            l.getStyleClass().add("metric-note");
            listBox.getChildren().add(l);
            return;
        }
        for (Profile p : profiles) listBox.getChildren().add(row(p));
    }

    private Node row(Profile p) {
        VBox text = new VBox(3);
        Label name = new Label(p.name);
        name.getStyleClass().add("metric-small");
        Label desc = new Label(T.t(p.describe()));
        desc.getStyleClass().add("metric-note");
        desc.setWrapText(true);
        text.getChildren().addAll(name, desc);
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
                ctx.notifications.error("Profile not exported", ex.getMessage());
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

        FlowPane actions = new FlowPane(8, 8, apply, update, rename, export, delete);
        actions.setPrefWrapLength(430);
        HBox row = new HBox(14, text, actions);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("hero");
        row.setPadding(new Insets(12));
        return row;
    }
}

package com.dsx.ui.views;

import com.dsx.appskin.AppSkin;
import com.dsx.appskin.AppSkins;
import com.dsx.desktop.DesktopThemeSpec;
import com.dsx.desktop.DesktopThemes;
import com.dsx.i18n.T;
import com.dsx.modforge.ModPackage;
import com.dsx.modforge.ModProject;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Mod Forge: build a .ryxomod from real installed components, check it, and see what is built. */
public final class ModForgeView implements View {
    private final AppContext ctx;
    private final Shell shell;
    private final ScrollPane root = new ScrollPane();
    private final VBox content = new VBox(14);
    private final TextField idField = new TextField();
    private final TextField nameField = new TextField();
    private final TextField versionField = new TextField("1.0.0");
    private final TextField authorField = new TextField();
    private final TextArea descriptionField = new TextArea();
    private final ComboBox<String> templatePicker = new ComboBox<>();
    private final ComboBox<String> themePicker = new ComboBox<>();
    private final ComboBox<String> skinPicker = new ComboBox<>();
    private final TextField accentField = new TextField();
    private final Map<String, CheckBox> widgetBoxes = new LinkedHashMap<>();
    private final VBox problems = new VBox(4);
    private final Label buildResult = new Label();
    private final ListView<String> builtList = new ListView<>();
    private final Label checkResult = new Label();
    private boolean built;

    public ModForgeView(AppContext ctx, Shell shell) {
        this.ctx = ctx;
        this.shell = shell;
        root.setFitToWidth(true);
        content.setPadding(new Insets(18, 20, 26, 20));
        root.setContent(content);
    }

    @Override public String id() { return "modforge"; }
    @Override public String title() { return T.t("Mod Forge"); }
    @Override public Node node() { return root; }

    @Override
    public void onShow() {
        if (!built) build();
        refreshBuilt();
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
        Label t = new Label(T.t("Mod Forge"));
        t.getStyleClass().add("section-title");
        Label sub = new Label(T.t("Build a modification from components this copy really has: a desktop theme, a skin, an accent and a set of widgets. "
                + "A built mod is a .ryxomod package holding a description, not a program - it changes nothing on your system by itself."));
        sub.getStyleClass().add("section-sub");
        sub.setWrapText(true);
        titles.getChildren().addAll(t, sub);

        // ---- project
        Card project = new Card(T.t("PROJECT")).withAccentBar();
        idField.setPromptText(T.t("my.accent"));
        nameField.setPromptText(T.t("My accent"));
        authorField.setPromptText(T.t("Your name"));
        descriptionField.setPrefRowCount(2);
        descriptionField.setWrapText(true);
        for (ModProject.Template tp : ModProject.Template.values()) templatePicker.getItems().add(T.t(tp.label));
        templatePicker.getSelectionModel().select(0);
        templatePicker.setMaxWidth(Double.MAX_VALUE);
        GridPane form = grid();
        form.add(eyebrow(T.t("ID")), 0, 0);
        form.add(eyebrow(T.t("NAME")), 1, 0);
        form.add(idField, 0, 1);
        form.add(nameField, 1, 1);
        form.add(eyebrow(T.t("VERSION")), 0, 2);
        form.add(eyebrow(T.t("AUTHOR")), 1, 2);
        form.add(versionField, 0, 3);
        form.add(authorField, 1, 3);
        form.add(eyebrow(T.t("TEMPLATE")), 0, 4);
        form.add(eyebrow(T.t("DESCRIPTION")), 1, 4);
        form.add(templatePicker, 0, 5);
        form.add(descriptionField, 1, 5);
        project.setBody(form);

        // ---- components
        Card comps = new Card(T.t("COMPONENTS FROM THIS BUILD")).withAccentBar();
        for (DesktopThemeSpec th : DesktopThemes.ALL) {
            themePicker.getItems().add(th.number + " - " + th.nameEn);
        }
        themePicker.getSelectionModel().select(0);
        themePicker.setMaxWidth(Double.MAX_VALUE);
        skinPicker.getItems().add(T.t("No skin"));
        for (AppSkin s : AppSkins.all()) skinPicker.getItems().add(s.id + " - " + s.name);
        skinPicker.getSelectionModel().select(0);
        skinPicker.setMaxWidth(Double.MAX_VALUE);
        accentField.setPromptText("#3b82f6");

        FlowPane widgets = new FlowPane(10, 6);
        for (DesktopThemeSpec.Widget w : DesktopThemeSpec.Widget.values()) {
            // The kind has a label; its enum name is an identifier and read as English on an Arabic page.
            CheckBox cb = new CheckBox(T.t(w.label()));
            widgetBoxes.put(w.name(), cb);
            widgets.getChildren().add(cb);
        }
        GridPane cg = grid();
        cg.add(eyebrow(T.t("DESKTOP THEME")), 0, 0);
        cg.add(eyebrow(T.t("SKIN")), 1, 0);
        cg.add(themePicker, 0, 1);
        cg.add(skinPicker, 1, 1);
        cg.add(eyebrow(T.t("ACCENT")), 0, 2);
        cg.add(accentField, 0, 3);
        Label wl = new Label(T.t("WIDGETS"));
        wl.getStyleClass().add("eyebrow");
        comps.setBody(new VBox(8, cg, wl, widgets));

        // ---- build
        Card build = new Card(T.t("CHECK AND BUILD")).withAccentBar();
        Button check = new Button(T.t("Check"));
        check.getStyleClass().add("ghost-button");
        check.setOnAction(e -> {
            problems.getChildren().clear();
            List<String> list = ModPackage.validate(project());
            if (list.isEmpty()) {
                Label ok = new Label(T.t("Everything checks out; this can be built."));
                ok.getStyleClass().add("metric-note");
                problems.getChildren().add(ok);
            } else {
                for (String s : list) {
                    Label l = new Label("- " + s);
                    l.getStyleClass().add("metric-note");
                    l.setWrapText(true);
                    problems.getChildren().add(l);
                }
            }
        });
        Button doBuild = new Button(T.t("Build the package"));
        doBuild.getStyleClass().add("primary-button");
        doBuild.setOnAction(e -> {
            problems.getChildren().clear();
            try {
                Path f = ModPackage.build(project());
                buildResult.setText(T.t("Built") + " " + f.getFileName() + " " + T.t("in the mods folder") + ".");
                refreshBuilt();
            } catch (Exception ex) {
                buildResult.setText(T.t("Not built") + ": " + com.dsx.core.Log.describe(ex));
            }
        });
        buildResult.getStyleClass().add("metric-note");
        buildResult.setWrapText(true);
        HBox buildRow = new HBox(8, check, doBuild);
        buildRow.setAlignment(Pos.CENTER_LEFT);
        build.setBody(new VBox(8, buildRow, problems, buildResult));

        // ---- built mods
        Card list = new Card(T.t("BUILT MODS")).withAccentBar();
        builtList.setPrefHeight(140);
        builtList.setMaxHeight(170);
        checkResult.getStyleClass().add("metric-note");
        checkResult.setWrapText(true);
        Button verify = new Button(T.t("Check the selected package"));
        verify.getStyleClass().add("ghost-button");
        verify.setOnAction(e -> {
            int i = builtList.getSelectionModel().getSelectedIndex();
            List<Path> files = ModPackage.installed();
            if (i < 0 || i >= files.size()) { checkResult.setText(T.t("Pick a package first.")); return; }
            List<String> p = ModPackage.check(files.get(i));
            checkResult.setText(p.isEmpty() ? T.t("This package is valid for this build.") : String.join("; ", p));
        });
        list.setBody(new VBox(8, builtList, verify, checkResult));

        content.getChildren().addAll(titles, project, comps, build, list);
    }

    private ModProject project() {
        ModProject p = new ModProject();
        p.id = text(idField);
        p.name = text(nameField);
        p.version = text(versionField);
        p.author = text(authorField);
        p.description = descriptionField.getText() == null ? "" : descriptionField.getText().trim();
        int ti = templatePicker.getSelectionModel().getSelectedIndex();
        p.template = ModProject.Template.values()[Math.max(0, ti)].id;
        int si = skinPicker.getSelectionModel().getSelectedIndex();
        p.skinId = si <= 0 ? null : skinPicker.getItems().get(si).split(" - ")[0];
        p.accent = text(accentField);
        for (Map.Entry<String, CheckBox> e : widgetBoxes.entrySet()) if (e.getValue().isSelected()) p.widgets.add(e.getKey());
        int th = themePicker.getSelectionModel().getSelectedIndex();
        p.themeNumber = th < 0 ? 0 : DesktopThemes.ALL.get(th).number;
        return p;
    }

    private void refreshBuilt() {
        builtList.getItems().clear();
        for (Path p : ModPackage.installed()) builtList.getItems().add(p.getFileName().toString());
        if (!builtList.getItems().isEmpty()) builtList.getSelectionModel().select(0);
    }

    private static String text(TextField f) {
        return f.getText() == null ? "" : f.getText().trim();
    }

    private static Label eyebrow(String s) {
        Label l = new Label(s);
        l.getStyleClass().add("eyebrow");
        return l;
    }

    private static GridPane grid() {
        GridPane g = new GridPane();
        g.setHgap(12);
        g.setVgap(6);
        ColumnConstraints c1 = new ColumnConstraints();
        c1.setPercentWidth(50);
        ColumnConstraints c2 = new ColumnConstraints();
        c2.setPercentWidth(50);
        g.getColumnConstraints().addAll(c1, c2);
        return g;
    }
}

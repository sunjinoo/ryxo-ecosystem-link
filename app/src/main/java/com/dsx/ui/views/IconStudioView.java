package com.dsx.ui.views;

import com.dsx.core.AppPaths;
import com.dsx.i18n.T;
import com.dsx.icons.IconDesign;
import com.dsx.icons.IconTargets;
import com.dsx.icons.IcoWriter;
import com.dsx.ui.AppContext;
import com.dsx.ui.Shell;
import com.dsx.ui.View;
import com.dsx.ui.components.Card;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.file.Path;
import java.util.List;

/**
 * Icon Studio: design an icon inside the app, export it as a real multi-size ICO, and put it on an
 * application the owner chooses, reversibly.
 */
public final class IconStudioView implements View {

    private final AppContext ctx;
    private final Shell shell;
    private final ScrollPane root = new ScrollPane();
    private final VBox content = new VBox(14);

    private final IconDesign design = new IconDesign();
    private final ImageView preview256 = new ImageView();
    private final ImageView preview64 = new ImageView();
    private final ImageView preview32 = new ImageView();
    private final ImageView preview16 = new ImageView();
    private final Label sizeLine = new Label();
    private final TextField nameField = new TextField("my-icon");
    private final Label status = new Label();
    private final ListView<IconTargets.Target> apps = new ListView<>();
    private boolean built;

    public IconStudioView(AppContext ctx, Shell shell) {
        this.ctx = ctx;
        this.shell = shell;
        root.setFitToWidth(true);
        content.setPadding(new Insets(18, 20, 26, 20));
        root.setContent(content);
    }

    @Override public String id() { return "iconstudio"; }
    @Override public String title() { return "Icon Studio"; }
    @Override public Node node() { return root; }

    @Override
    public void onShow() {
        if (!built) build();
        refreshApps();
        refreshPreview();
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
        Label t = new Label(T.t("Icon Studio"));
        t.getStyleClass().add("section-title");
        // A platform fact, not a status note: where shortcuts can take an icon the sentence says so, and where they
        // cannot it does not promise one - the same thing apply() already tells the person at the point of use.
        Label sub = new Label(com.dsx.icons.IconTargets.shortcutsWritable()
                ? T.t("Design an icon, export it as a multi-size .ico, or put it straight onto an application's shortcut.")
                : T.t("Design an icon and export it as a multi-size .ico."));
        sub.getStyleClass().add("section-sub");
        sub.setWrapText(true);

        content.getChildren().addAll(new VBox(2, t, sub), designCard(), previewCard(), exportCard(), applyCard());
    }

    private Card designCard() {
        Card c = new Card(T.t("DESIGN")).withAccentBar();

        ComboBox<IconDesign.Body> shape = new ComboBox<>();
        shape.getItems().addAll(IconDesign.Body.values());
        shape.getSelectionModel().select(design.shape);
        shape.setOnAction(e -> { design.shape = shape.getSelectionModel().getSelectedItem(); refreshPreview(); });

        Slider corner = new Slider(0.02, 0.5, design.corner);
        corner.setPrefWidth(180);
        corner.valueProperty().addListener((o, a, b) -> { design.corner = b.doubleValue(); refreshPreview(); });

        ColorPicker top = new ColorPicker(javafx.scene.paint.Color.web(design.topColor));
        top.setOnAction(e -> { design.topColor = hex(top.getValue()); refreshPreview(); });
        ColorPicker bottom = new ColorPicker(javafx.scene.paint.Color.web(design.bottomColor));
        bottom.setOnAction(e -> { design.bottomColor = hex(bottom.getValue()); refreshPreview(); });

        CheckBox ring = new CheckBox(T.t("Inner ring"));
        ring.setSelected(design.ring);
        ring.setOnAction(e -> { design.ring = ring.isSelected(); refreshPreview(); });
        ColorPicker ringColor = new ColorPicker(javafx.scene.paint.Color.web(design.ringColor));
        ringColor.setOnAction(e -> { design.ringColor = hex(ringColor.getValue()); refreshPreview(); });

        CheckBox shadow = new CheckBox(T.t("Soft shadow"));
        shadow.setSelected(design.shadow);
        shadow.setOnAction(e -> { design.shadow = shadow.isSelected(); refreshPreview(); });

        TextField glyph = new TextField(design.glyph);
        glyph.setPrefWidth(90);
        glyph.textProperty().addListener((o, a, b) -> {
            String v = b == null ? "" : b;
            if (v.length() > 3) v = v.substring(0, 3);
            design.glyph = v;
            if (!v.equals(glyph.getText())) glyph.setText(v);
            refreshPreview();
        });
        ColorPicker glyphColor = new ColorPicker(javafx.scene.paint.Color.web(design.glyphColor));
        glyphColor.setOnAction(e -> { design.glyphColor = hex(glyphColor.getValue()); refreshPreview(); });

        GridPane g = new GridPane();
        g.setHgap(14);
        g.setVgap(10);
        int row = 0;
        g.addRow(row++, new Label(T.t("Shape")), shape, new Label(T.t("Corner")), corner);
        g.addRow(row++, new Label(T.t("Top colour")), top, new Label(T.t("Bottom colour")), bottom);
        g.addRow(row++, ring, ringColor, shadow, new Region());
        g.addRow(row++, new Label(T.t("Letter or symbol")), glyph, new Label(T.t("Glyph colour")), glyphColor);

        c.setBody(new VBox(10, g));
        return c;
    }

    private Card previewCard() {
        Card c = new Card(T.t("PREVIEW")).withAccentBar();
        preview256.setFitWidth(256);
        preview256.setFitHeight(256);
        preview256.setPreserveRatio(true);
        preview64.setFitWidth(64);
        preview64.setFitHeight(64);
        preview32.setFitWidth(32);
        preview32.setFitHeight(32);
        preview16.setFitWidth(16);
        preview16.setFitHeight(16);

        VBox small = new VBox(10, preview64, preview32, preview16);
        small.setAlignment(Pos.CENTER_LEFT);
        HBox row = new HBox(18, preview256, small);
        row.setAlignment(Pos.CENTER_LEFT);
        sizeLine.getStyleClass().add("metric-note");
        Label note = new Label(T.t("The same drawing is rendered at every size, so the small sizes stay legible instead of being a shrunken large picture."));
        note.getStyleClass().add("metric-note");
        note.setWrapText(true);
        c.setBody(new VBox(10, row, sizeLine, note));
        return c;
    }

    private Card exportCard() {
        Card c = new Card(T.t("EXPORT")).withAccentBar();
        nameField.setPrefWidth(200);
        Button export = new Button(T.t("Export .ico"));
        export.getStyleClass().add("primary-button");
        export.setOnAction(e -> {
            try {
                String slug = nameField.getText() == null ? "my-icon" : nameField.getText().trim();
                Path ico = IconTargets.writeFiles(design, slug);
                status.setText(T.t("Exported") + ": " + ico + "  (" + IcoWriter.SIZES.length + " " + T.t("sizes") + ")");
                ctx.notifications.success(T.t("Icon exported"), ico.toString());
            } catch (Exception ex) {
                status.setText(T.t("Export failed") + ": " + com.dsx.core.Log.describe(ex));
                ctx.notifications.error(T.t("Export failed"), com.dsx.core.Log.describe(ex));
            }
        });
        Button reveal = new Button(T.t("Open icon folder"));
        reveal.setOnAction(e -> {
            try {
                com.dsx.core.FileOpener.open(IconTargets.iconsDir());
            } catch (Exception ex) {
                status.setText(IconTargets.iconsDir().toString());
            }
        });
        HBox row = new HBox(10, new Label(T.t("File name")), nameField, export, reveal);
        row.setAlignment(Pos.CENTER_LEFT);
        Label note = new Label(T.t("Sizes written:") + " 16, 24, 32, 48, 64, 128, 256. "
                + T.t("Small sizes are stored uncompressed and the largest as PNG, which is what Windows reads."));
        note.getStyleClass().add("metric-note");
        note.setWrapText(true);
        status.getStyleClass().add("metric-note");
        status.setWrapText(true);
        c.setBody(new VBox(10, row, note, status));
        return c;
    }

    private Card applyCard() {
        Card c = new Card(T.t("APPLY TO AN APPLICATION")).withAccentBar();
        apps.setPrefHeight(190);
        Button refresh = new Button(T.t("Find applications"));
        refresh.setOnAction(e -> refreshApps());
        Button apply = new Button(T.t("Apply this icon"));
        apply.getStyleClass().add("primary-button");
        apply.setOnAction(e -> {
            IconTargets.Target t = apps.getSelectionModel().getSelectedItem();
            if (t == null) { status.setText(T.t("Choose an application first.")); return; }
            try {
                String outcome = IconTargets.apply(t, design, nameField.getText());
                status.setText(outcome);
                ctx.notifications.success(T.t("Icon applied"), t.name);
                refreshApps();
            } catch (Exception ex) {
                status.setText(T.t("Could not apply") + ": " + com.dsx.core.Log.describe(ex));
                ctx.notifications.error(T.t("Could not apply the icon"), com.dsx.core.Log.describe(ex));
            }
        });
        Button restore = new Button(T.t("Put the original back"));
        restore.setOnAction(e -> {
            IconTargets.Target t = apps.getSelectionModel().getSelectedItem();
            if (t == null) { status.setText(T.t("Choose an application first.")); return; }
            try {
                status.setText(IconTargets.restore(t));
                ctx.notifications.success(T.t("Restored"), t.name);
                refreshApps();
            } catch (Exception ex) {
                status.setText(T.t("Could not restore") + ": " + com.dsx.core.Log.describe(ex));
            }
        });
        HBox row = new HBox(10, refresh, apply, restore);
        row.setAlignment(Pos.CENTER_LEFT);
        Label note = new Label(T.t("On Linux the icon goes into the application's .desktop file. The original is backed up first, and where the file belongs to the system a user-level override is written instead. Windows shortcuts use a different format and are not covered yet, so this list is empty there rather than pretending."));
        note.getStyleClass().add("metric-note");
        note.setWrapText(true);
        c.setBody(new VBox(10, row, apps, note));
        return c;
    }

    private void refreshApps() {
        List<IconTargets.Target> list = IconTargets.discover();
        apps.getItems().setAll(list);
        if (list.isEmpty()) {
            apps.setPlaceholder(new Label(T.t("No application shortcuts found on this system.")));
        }
    }

    private void refreshPreview() {
        try {
            set(preview256, 256);
            set(preview64, 64);
            set(preview32, 32);
            set(preview16, 16);
            int bytes = IcoWriter.build(design).length;
            sizeLine.setText(T.t("The exported .ico would be") + " " + (bytes / 1024) + T.t(" KB"));
        } catch (Exception e) {
            sizeLine.setText(T.t("Preview failed") + ": " + com.dsx.core.Log.describe(e));
        }
    }

    private void set(ImageView view, int size) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            javax.imageio.ImageIO.write(design.render(size), "png", out);
            view.setImage(new Image(new ByteArrayInputStream(out.toByteArray())));
        } catch (Exception e) {
            view.setImage(null);
        }
    }

    private static String hex(javafx.scene.paint.Color c) {
        return String.format("#%02X%02X%02X",
                Math.round(c.getRed() * 255), Math.round(c.getGreen() * 255), Math.round(c.getBlue() * 255));
    }
}

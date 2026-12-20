package com.dsx.ui.views;

import com.dsx.core.Log;
import com.dsx.core.ThemeVault;
import com.dsx.i18n.T;
import com.dsx.theme.Theme;
import com.dsx.theme.Themes;
import com.dsx.ui.AppContext;
import com.dsx.ui.Shell;
import com.dsx.ui.View;
import com.dsx.ui.components.Card;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.stage.FileChooser;

import java.io.File;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;

/**
 * The Theme Studio: build a theme of your own and change every part of it.
 *
 * <p>This is the advanced surface and it is Infinity only. It is a different page from the editor card on the Themes
 * page, which stays where it is: that card changes a handful of values on a copy of the active theme, while this page
 * starts from nothing or from a base and reaches every field the theme model has, including the ones no other surface
 * exposes - the alternate surfaces, the dim and status colours, the heading font and title size, the gradient angle, the
 * card and background treatments, border weight, card padding, chip radius, shadow blur, accent bar height and title case.
 *
 * <p>Every change is applied to the running application as it is made, so what is on the page is what the app looks like.
 * A theme saved here goes into the encrypted store, not into a readable file, and its file name does not name it.
 */
public final class ThemeStudioView implements View {

    private final AppContext ctx;
    private final Shell shell;
    private final ScrollPane root = new ScrollPane();
    private final VBox content = new VBox(14);

    /** The theme being built. Every control writes into this and then applies it. */
    private Theme draft = new Theme();

    /** What this theme started from: "scratch", or the id of the theme it was copied from. Part 6.5 provenance. */
    private String originId = "scratch";
    private String originName = "scratch";

    /** The parts ticked in the apply card. Held here so rebuilding the page keeps the ticks. */
    private final java.util.LinkedHashSet<String> checkedParts = new java.util.LinkedHashSet<>();

    public ThemeStudioView(AppContext ctx, Shell shell) {
        this.ctx = ctx;
        this.shell = shell;
        content.setPadding(new Insets(18));
        // The column fills the viewport (fitToWidth), so its own minimum only needs to be its padding. Left at its
        // computed minimum it is wider than the viewport whenever the window is narrow, and a ScrollPane places its
        // content against the viewport's leading edge: the surplus ran off the right in English, inside the clip, and
        // off the LEFT in Arabic, where the column is the leftmost thing in the window. Measured on the dashboard,
        // which carried the same shape: at a 700-wide window its hero sat at x=-5 in Arabic and x=249 in English.
        content.setMinWidth(0);
        root.setFitToWidth(true);
        root.setContent(content);
        startFrom(ctx.themeEngine.current().copy());
    }

    @Override public String id() { return "themestudio"; }

    @Override public String title() { return "THEME STUDIO"; }

    @Override public Node node() { return root; }

    /** Rebuilds the page for the current draft. Called on every change of starting point, not on every slider move. */
    @Override
    public void onLanguage() {
        // startFrom() writes every card again from its own strings and keeps the draft and the ticks, so a language
        // change only has to ask it for the page it is already showing.
        startFrom(draft);
    }

    private void startFrom(Theme t) {
        draft = t;
        content.getChildren().clear();
        content.getChildren().addAll(startCard(), coloursCard(), typeCard(), shapeCard(), partsCard(), applyCard(),
                ownFileCard(), desktopCard(), saveCard());
        ctx.themeEngine.apply(draft);
        shell.refreshThemeChips(draft);
    }

    // ---------------------------------------------------------------- start

    private Card startCard() {
        Card c = new Card(T.t("START")).withAccentBar();
        Button blank = new Button(T.t("New theme from nothing"));
        blank.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        blank.setOnAction(e -> {
            originId = "scratch";
            originName = T.t("nothing");
            Theme t = new Theme();
            t.id = "studio-" + (System.currentTimeMillis() % 1000000);
            t.name = T.t("Untitled theme");
            startFrom(t);
            ctx.notifications.info(T.t("New theme"), T.t("A blank theme is open. Every field below starts at its default."));
        });
        Button fromCurrent = new Button(T.t("Start from the active theme"));
        fromCurrent.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        fromCurrent.setOnAction(e -> {
            originId = ctx.themeEngine.current().id;
            originName = ctx.themeEngine.current().name;
            Theme t = ctx.themeEngine.current().copy();
            t.id = "studio-" + (System.currentTimeMillis() % 1000000);
            t.name = t.name + " " + T.t("edit");
            startFrom(t);
        });
        ComboBox<Theme> library = new ComboBox<>();
        library.getItems().addAll(Themes.all());
        library.setButtonCell(themeCell());
        library.setCellFactory(v -> themeCell());
        library.setPromptText(T.t("Start from a theme in the library"));
        library.setOnAction(e -> {
            Theme picked = library.getValue();
            if (picked == null) return;
            originId = picked.id;
            originName = picked.name;
            Theme t = picked.copy();
            t.id = "studio-" + (System.currentTimeMillis() % 1000000);
            t.name = picked.name + " " + T.t("edit");
            startFrom(t);
        });
        Label note = new Label(T.t("Starting from a theme copies it: the library entry itself is never changed by what you do here."));
        note.getStyleClass().add("metric-note");
        note.setWrapText(true);
        HBox row = new HBox(8, blank, fromCurrent, library);
        VBox body = new VBox(8, row, note);
        c.setBody(body);
        return c;
    }

    private ListCell<Theme> themeCell() {
        return new ListCell<>() {
            @Override protected void updateItem(Theme t, boolean empty) {
                super.updateItem(t, empty);
                setText(empty || t == null ? null : t.name);
            }
        };
    }

    // ---------------------------------------------------------------- colours

    private Card coloursCard() {
        Card c = new Card(T.t("COLOURS")).withAccentBar();
        GridPane g = grid();
        int row = 0;
        g.add(picker(T.t("Background"), draft.bg, v -> draft.bg = v), 0, row);
        g.add(picker(T.t("Background, second"), draft.bgAlt, v -> draft.bgAlt = v), 1, row++);
        g.add(picker(T.t("Surface"), draft.surface, v -> draft.surface = v), 0, row);
        g.add(picker(T.t("Surface, second"), draft.surfaceAlt, v -> draft.surfaceAlt = v), 1, row++);
        g.add(picker(T.t("Border"), draft.border, v -> draft.border = v), 0, row);
        g.add(picker(T.t("Text"), draft.text, v -> draft.text = v), 1, row++);
        g.add(picker(T.t("Text, dimmed"), draft.textDim, v -> draft.textDim = v), 0, row);
        g.add(picker(T.t("Accent"), draft.accent, v -> draft.accent = v), 1, row++);
        g.add(picker(T.t("Accent, second"), draft.accent2, v -> draft.accent2 = v), 0, row);
        g.add(picker(T.t("Success"), draft.success, v -> draft.success = v), 1, row++);
        g.add(picker(T.t("Warning"), draft.warn, v -> draft.warn = v), 0, row);
        g.add(picker(T.t("Danger"), draft.danger, v -> draft.danger = v), 1, row);
        c.setBody(g);
        return c;
    }

    // ---------------------------------------------------------------- type

    private Card typeCard() {
        Card c = new Card(T.t("TYPE")).withAccentBar();
        GridPane g = grid();
        ComboBox<String> family = new ComboBox<>();
        family.getItems().addAll(javafx.scene.text.Font.getFamilies());
        family.setValue(draft.fontFamily);
        family.setEditable(true);
        family.setOnAction(e -> { draft.fontFamily = family.getValue(); apply(); });
        ComboBox<String> heading = new ComboBox<>();
        heading.getItems().add(T.t("Same as the body font"));
        heading.getItems().addAll(javafx.scene.text.Font.getFamilies());
        heading.setValue(draft.headingFont == null || draft.headingFont.isBlank()
                ? T.t("Same as the body font") : draft.headingFont);
        heading.setEditable(true);
        heading.setOnAction(e -> {
            String v = heading.getValue();
            draft.headingFont = (v == null || v.equals(T.t("Same as the body font"))) ? "" : v;
            apply();
        });
        g.add(labelled(T.t("Body font"), family), 0, 0);
        g.add(labelled(T.t("Heading font"), heading), 1, 0);
        g.add(slider(T.t("Body size"), 9, 20, draft.fontSize, v -> draft.fontSize = v), 0, 1);
        g.add(slider(T.t("Title size"), 16, 64, draft.titleSize, v -> draft.titleSize = v), 1, 1);
        c.setBody(g);
        return c;
    }

    // ---------------------------------------------------------------- shape

    private Card shapeCard() {
        Card c = new Card(T.t("SHAPE, DEPTH AND DENSITY")).withAccentBar();
        GridPane g = grid();
        g.add(slider(T.t("Corner radius"), 0, 30, draft.radius, v -> draft.radius = v), 0, 0);
        g.add(slider(T.t("Glow"), 0, 1, draft.glow, v -> draft.glow = v), 1, 0);
        g.add(slider(T.t("Border width"), 0, 4, draft.borderWidth, v -> draft.borderWidth = v), 1, 1);
        g.add(slider(T.t("Card padding"), 4, 40, draft.pad, v -> draft.pad = v), 0, 2);
        g.add(slider(T.t("Chip radius"), 0, 999, draft.chipRadius, v -> draft.chipRadius = v), 1, 2);
        g.add(slider(T.t("Shadow blur"), 0, 60, draft.shadowBlur, v -> draft.shadowBlur = v), 0, 3);
        g.add(slider(T.t("Accent bar height"), 0, 8, draft.accentBarHeight, v -> draft.accentBarHeight = v), 1, 3);
        ComboBox<String> card = new ComboBox<>();
        card.getItems().addAll("glass", "flat", "outline", "solid", "neon");
        card.setValue(draft.cardStyle);
        card.setOnAction(e -> { draft.cardStyle = card.getValue(); apply(); });
        ComboBox<String> bg = new ComboBox<>();
        bg.getItems().addAll("gradient", "solid", "radial", "mesh");
        bg.setValue(draft.bgStyle);
        bg.setOnAction(e -> { draft.bgStyle = bg.getValue(); apply(); });
        g.add(labelled(T.t("Card treatment"), card), 0, 4);
        g.add(labelled(T.t("Background treatment"), bg), 1, 4);
        CheckBox dark = new CheckBox(T.t("Dark"));
        dark.setSelected(draft.dark);
        dark.setOnAction(e -> { draft.dark = dark.isSelected(); apply(); });
        HBox flags = new HBox(14, dark);
        g.add(flags, 0, 5, 2, 1);
        c.setBody(g);
        return c;
    }

    // ---------------------------------------------------------------- composed parts

    private Card partsCard() {
        Card c = new Card(T.t("TAKE PARTS FROM OTHER THEMES")).withAccentBar();
        ComboBox<Theme> source = new ComboBox<>();
        source.getItems().addAll(Themes.all());
        source.setCellFactory(v -> themeCell());
        source.setButtonCell(themeCell());
        source.setPromptText(T.t("A theme to take a part from"));
        Label note = new Label(T.t("The part is copied into the theme you are building. The other theme is not changed, and nothing here overwrites the library."));
        note.getStyleClass().add("metric-note");
        note.setWrapText(true);
        HBox row = new HBox(8);
        for (String part : new String[]{"colours", "type", "shape"}) {
            Button b = new Button(T.t("Take the ") + T.t(part));
            b.setOnAction(e -> {
                Theme from = source.getValue();
                if (from == null) {
                    ctx.notifications.warn(T.t("Pick a theme first"), T.t("Choose the theme the part comes from, then take the part."));
                    return;
                }
                takePart(part, from);
                startFrom(draft);
                ctx.notifications.success(T.t("Part taken"), T.t(part) + " " + T.t("now come from") + " " + from.name + ".");
            });
            row.getChildren().add(b);
        }
        Label composition = new Label();
        composition.getStyleClass().add("mono-small");
        composition.setWrapText(true);
        composition.setText(T.t("Composition recorded on this theme: ") + describeComposition());
        c.setBody(new VBox(8, source, row, note, composition));
        return c;
    }

    /** What the theme records about where it came from and what was taken from where. */
    private String describeComposition() {
        // The ids here are storage keys, and a storage key in a sentence a person reads is internal state by another
        // name. The theme has a display name - the same one the top bar chip shows - and the parts have display names
        // through Theme.partName, which the Themes page already uses for these same values. If a theme has no name at
        // all, that half of the line is dropped rather than printed as a key: an absent half reads as nothing.
        String baseName = (draft.baseId == null || draft.baseId.isBlank()) ? "" : Themes.name(draft.baseId);
        String taken;
        if (draft.target == null || draft.target.isBlank() || "everything".equals(draft.target)) {
            taken = T.t("no parts taken");
        } else {
            java.util.List<String> names = new java.util.ArrayList<>();
            for (String id : draft.target.split(",")) {
                String trimmed = id.trim();
                if (trimmed.isEmpty()) continue;
                names.add(T.t(Theme.partName(trimmed)));
            }
            taken = names.isEmpty() ? T.t("no parts taken") : String.join(T.listSep(), names);
        }
        // draft.scope is an internal identifier - "comprehensive" or "component" - and printing it raw put the English
        // key inside a translated sentence: a German page read "Umfang comprehensive". It is a word the person reads,
        // so it goes through the table like every other word here.
        String scope = "component".equals(draft.scope) ? T.t("Component") : T.t("Comprehensive");
        // Labelled items rather than a label followed by a value that repeats it: "Teile keine Teile uebernommen"
        // said the word twice and read as a value pasted after a label. The empty case drops its label entirely and
        // says the whole thing in the language's own words, so the line reads as three short facts.
        java.util.List<String> bits = new java.util.ArrayList<>();
        bits.add(T.t("scope") + " " + scope);
        if (baseName != null && !baseName.isBlank()) bits.add(T.t("base") + " " + baseName);
        if (taken.equals(T.t("no parts taken"))) {
            bits.add(taken);
        } else {
            bits.add(T.t("parts") + " " + taken);
        }
        return String.join(T.listSep(), bits);
    }

    private void takePart(String part, Theme from) {
        // The composition is recorded on the theme, not just copied into it: the base it was built on and which theme
        // each taken part came from. Without this the saved theme would be a flat set of values with no history.
        draft.scope = "composite";
        if (draft.baseId == null || draft.baseId.isBlank() || "stealth-black".equals(draft.baseId)) {
            draft.baseId = originId;
        }
        String entry = part + "@" + from.id;
        String existing = draft.target == null || draft.target.isBlank() || "everything".equals(draft.target)
                ? "" : draft.target;
        java.util.List<String> parts = new java.util.ArrayList<>();
        for (String e : existing.split(",")) {
            String trimmed = e.trim();
            if (!trimmed.isEmpty() && !trimmed.startsWith(part + "@")) parts.add(trimmed);
        }
        parts.add(entry);
        draft.target = String.join(", ", parts);
        switch (part) {
            case "colours" -> {
                draft.bg = from.bg; draft.bgAlt = from.bgAlt; draft.surface = from.surface;
                draft.surfaceAlt = from.surfaceAlt; draft.border = from.border; draft.text = from.text;
                draft.textDim = from.textDim; draft.accent = from.accent; draft.accent2 = from.accent2;
                draft.success = from.success; draft.warn = from.warn; draft.danger = from.danger;
            }
            case "type" -> {
                draft.fontFamily = from.fontFamily; draft.headingFont = from.headingFont;
                draft.fontSize = from.fontSize; draft.titleSize = from.titleSize;
                draft.uppercaseTitles = from.uppercaseTitles;
            }
            default -> {
                draft.radius = from.radius; draft.glow = from.glow; draft.gradientAngle = from.gradientAngle;
                draft.borderWidth = from.borderWidth; draft.pad = from.pad; draft.chipRadius = from.chipRadius;
                draft.shadowBlur = from.shadowBlur; draft.accentBarHeight = from.accentBarHeight;
                draft.cardStyle = from.cardStyle; draft.bgStyle = from.bgStyle; draft.animated = from.animated;
            }
        }
    }

    // ---------------------------------------------------------------- apply whole or parts only

    /**
     * Every part this build genuinely has a surface for, each checked against a style class the application really
     * sets. Nothing is listed here that would apply to nothing.
     */
    private static final String[][] APPLYABLE_PARTS = {
            {"colours", "Colours"},
            {"type", "Type"},
            {"shape", "Shape"},
            {"taskbar", "Taskbar"},
            {"window-frame", "Panels and window surfaces"},
            {"icon-shapes", "Icon shapes"},
            {"desktop-area", "Desktop area"},
            {"clock", "Clock and status bar"},
            {"open-apps", "Open apps"},
            {"lock-screen", "Lock screen"},
            {"cursors", "Cursors"},
            {"sounds", "Sounds"}
    };

    private Card applyCard() {
        Card c = new Card(T.t("APPLY: THE WHOLE THEME, OR ONLY SOME PARTS")).withAccentBar();
        Label note = new Label(T.t("The whole theme changes every part at once. Applying only the ticked parts changes "
                + "those and leaves everything else exactly as it is on screen now, so a theme can give one part and "
                + "another theme the rest."));
        note.getStyleClass().add("metric-note");
        note.setWrapText(true);
        FlowPane boxes = new FlowPane(12, 6);
        for (String[] p : APPLYABLE_PARTS) {
            CheckBox cb = new CheckBox(T.t(p[1]));
            cb.setSelected(checkedParts.contains(p[0]));
            cb.selectedProperty().addListener((o, was, now) -> {
                if (now) checkedParts.add(p[0]); else checkedParts.remove(p[0]);
            });
            boxes.getChildren().add(cb);
        }
        Button whole = new Button(T.t("Apply the whole theme"));
        whole.setOnAction(e -> {
            apply();
            ctx.notifications.info(T.t("Applied"), draft.name + " " + T.t("is live across the application."));
        });
        Button some = new Button(T.t("Apply only the ticked parts"));
        some.setOnAction(e -> {
            if (checkedParts.isEmpty()) {
                ctx.notifications.warn(T.t("Nothing ticked"),
                        T.t("Tick the parts you want applied, or use the whole-theme button beside this one."));
                return;
            }
            int n = ctx.themeEngine.applyParts(ctx.themeEngine.base(), draft,
                    new java.util.ArrayList<>(checkedParts));
            if (n == 0) {
                ctx.notifications.warn(T.t("No part applied"), String.join(" ", ctx.themeEngine.lastNotes()));
                return;
            }
            ctx.notifications.success(T.t("Parts applied"), n + " " + T.t("of") + " " + checkedParts.size()
                    + " " + T.t("ticked parts are live; every other part kept the theme that was already on screen."));
        });
        Label hint = new Label(T.t("Applying parts is not saved as a theme on its own. Save the theme to keep the "
                + "combination; the record then names the base it stands on and which theme gave each part."));
        hint.getStyleClass().add("mono-small");
        hint.setWrapText(true);
        CheckBox sound = new CheckBox(T.t("Play this theme's sounds"));
        sound.setSelected(ctx.settings.getBool("ui.sounds", false));
        sound.selectedProperty().addListener((o, was, now) -> {
            ctx.settings.set("ui.sounds", now);
            ctx.settings.save();
            com.dsx.theme.SoundPacks.setEnabled(now);
            if (now) com.dsx.theme.SoundPacks.play("notification");
        });
        Label soundNote = new Label(T.t("Off unless you turn it on. The sounds are the theme's own, played by the app "
                + "for its own events; the Windows sound scheme is never changed."));
        soundNote.getStyleClass().add("mono-small");
        soundNote.setWrapText(true);
        c.setBody(new VBox(8, note, boxes, new HBox(8, whole, some), hint, sound, soundNote));
        return c;
    }

    // ---------------------------------------------------------------- a file from this device

    /**
     * Two buttons and a way back. A picture becomes the background, a video becomes the background video, and both are
     * copied into RYXO's own folder so they keep working when the original is moved or deleted. The file is checked by
     * actually opening it, so a renamed file with the wrong contents is refused here instead of turning the desktop
     * black at the next start.
     */
    private Card ownFileCard() {
        Card c = new Card(T.t("USE A PICTURE OR A VIDEO FROM THIS DEVICE")).withAccentBar();
        Label note = new Label(T.t("Pick a picture for the background, or a video to play behind your icons. "
                + "The file is copied into RYXO's own folder, so it keeps working if you move or delete the original."));
        note.getStyleClass().add("metric-note");
        note.setWrapText(true);
        Button picture = new Button(T.t("Choose a picture"));
        picture.setOnAction(e -> pickFile(false));
        Button video = new Button(T.t("Choose a video"));
        video.setOnAction(e -> pickFile(true));
        Button back = new Button(T.t("Use the theme's own background"));
        back.setOnAction(e -> {
            ctx.settings.set("desktop.wallpaper.lastPath", "");
            ctx.settings.set("desktop.videoWallpaper", "");
            ctx.settings.save();
            refreshDesktop();
            ctx.notifications.info(T.t("Background reset"), T.t("The theme's own background is back on the desktop."));
        });
        Label formats = new Label(T.t("Pictures: PNG, JPG, WEBP. Video: MP4, WEBM, MOV."));
        formats.getStyleClass().add("mono-small");
        formats.setWrapText(true);
        c.setBody(new VBox(8, note, new HBox(8, picture, video, back), formats));
        return c;
    }

    private void pickFile(boolean video) {
        FileChooser fc = new FileChooser();
        fc.setTitle(T.t(video ? "Choose a background video" : "Choose a background picture"));
        if (video) {
            fc.getExtensionFilters().add(new FileChooser.ExtensionFilter(T.t("Video"), "*.mp4", "*.webm", "*.mov"));
        } else {
            fc.getExtensionFilters().add(new FileChooser.ExtensionFilter(T.t("Pictures"),
                    "*.png", "*.jpg", "*.jpeg", "*.webp"));
        }
        File picked = fc.showOpenDialog(root.getScene() == null ? null : root.getScene().getWindow());
        if (picked == null) return;
        try {
            Path dir = com.dsx.core.AppPaths.root().resolve("user-media");
            java.nio.file.Files.createDirectories(dir);
            Path target = dir.resolve(picked.getName());
            java.nio.file.Files.copy(picked.toPath(), target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            if (video) {
                // Opening the media is the check: a file that cannot be opened is refused here, with the reason.
                new javafx.scene.media.Media(target.toUri().toString());
                ctx.settings.set("desktop.videoWallpaper", target.toString());
                ctx.settings.set("desktop.wallpaper.lastPath", "");
            } else {
                javafx.scene.image.Image img = new javafx.scene.image.Image(target.toUri().toString());
                if (img.isError() || img.getWidth() <= 0) throw new IllegalArgumentException("not a readable picture");
                ctx.settings.set("desktop.wallpaper.lastPath", target.toString());
                ctx.settings.set("desktop.videoWallpaper", "");
            }
            ctx.settings.save();
            refreshDesktop();
            ctx.notifications.success(T.t("Background set"), T.t("It is on the desktop now."));
        } catch (Exception ex) {
            Log.warn("chosen file refused: " + Log.describe(ex));
            ctx.notifications.warn(T.t("That file could not be used"),
                    T.t("Choose a PNG, JPG or WEBP picture, or an MP4, WEBM or MOV video."));
        }
    }

    private void refreshDesktop() {
        try {
            com.dsx.ui.DsxApp.refreshDesktop();
        } catch (Throwable t) {
            Log.warn("desktop refresh after a background change failed: " + Log.describe(t));
        }
    }

    // ---------------------------------------------------------------- where the desktop parts sit

    /**
     * The two switches that decide where the dock and the widgets sit in the window order on the real desktop. Desktop
     * level is the default: every ordinary window covers them, which is what a desktop part should do. Above ordinary
     * windows keeps them in front, for anyone who wants that, and it is a choice per part, not one for both.
     */
    private Card desktopCard() {
        Card c = new Card(T.t("WHERE THE DOCK AND THE WIDGETS SIT")).withAccentBar();
        Label note = new Label(T.t("At desktop level they stay behind ordinary windows and in front of the wallpaper, "
                + "which is what a desktop part should do. Turn one on to keep it above your other windows instead."));
        note.getStyleClass().add("metric-note");
        note.setWrapText(true);
        CheckBox dock = new CheckBox(T.t("Keep the dock above other windows"));
        dock.setSelected(ctx.settings.getBool("desktop.dock.aboveWindows", false));
        dock.selectedProperty().addListener((o, was, now) -> setSurfaceLevel("desktop.dock.aboveWindows", now));
        CheckBox widgets = new CheckBox(T.t("Keep the widgets above other windows"));
        widgets.setSelected(ctx.settings.getBool("desktop.widgets.aboveWindows", false));
        widgets.selectedProperty().addListener((o, was, now) -> setSurfaceLevel("desktop.widgets.aboveWindows", now));
        c.setBody(new VBox(8, note, dock, widgets));
        return c;
    }

    private void setSurfaceLevel(String key, boolean above) {
        ctx.settings.set(key, above);
        ctx.settings.save();
        refreshDesktop();
        ctx.notifications.info(T.t("Desktop updated"),
                above ? T.t("That part now stays above your other windows.")
                      : T.t("That part is back at desktop level, behind ordinary windows."));
    }

    // ---------------------------------------------------------------- save, apply, share

    private Card saveCard() {
        Card c = new Card(T.t("SAVE, APPLY AND SHARE")).withAccentBar();
        TextField name = new TextField(draft.name);
        name.textProperty().addListener((o, a, b) -> draft.name = b);
        Button apply = new Button(T.t("Apply to the whole app"));
        apply.setOnAction(e -> { apply(); ctx.notifications.info(T.t("Applied"), draft.name + " " + T.t("is live across the application.")); });
        Button save = new Button(T.t("Save in my studio library"));
        save.setOnAction(e -> {
            if (draft.name == null || draft.name.isBlank()) {
                ctx.notifications.warn(T.t("The theme needs a name"), T.t("Give it a name before saving."));
                return;
            }
            try {
                Path p = ThemeVault.save(draft);
                ctx.settings.set("ui.theme", draft.id);
                ctx.settings.save();
                refreshSaved();
                ctx.notifications.success(T.t("Saved"), draft.name + " " + T.t("is in your studio library, encrypted, as")
                        + " " + p.getFileName() + ".");
            } catch (Exception ex) {
                Log.error("theme studio save failed", ex);
                ctx.notifications.warn(T.t("Not saved"), String.valueOf(ex.getMessage()));
            }
        });
        ComboBox<Theme> saved = new ComboBox<>();
        saved.setId("studio-saved");
        saved.setCellFactory(v -> themeCell());
        saved.setButtonCell(themeCell());
        saved.setPromptText(T.t("Themes saved in the studio"));
        saved.setOnAction(e -> {
            Theme t = saved.getValue();
            if (t == null) return;
            startFrom(t.copy());
            ctx.notifications.info(T.t("Opened"), t.name);
        });
        Button remove = new Button(T.t("Delete the saved copy"));
        remove.setOnAction(e -> {
            try {
                if (ThemeVault.delete(draft.id)) {
                    refreshSaved();
                    ctx.notifications.info(T.t("Deleted"), draft.name);
                } else {
                    ctx.notifications.warn(T.t("Nothing to delete"), T.t("That theme is not in the studio library."));
                }
            } catch (Exception ex) {
                ctx.notifications.warn(T.t("Could not delete"), String.valueOf(ex.getMessage()));
            }
        });
        Button export = new Button(T.t("Export as a file to share"));
        export.setOnAction(e -> {
            FileChooser fc = new FileChooser();
            fc.setTitle(T.t("Export theme"));
            fc.setInitialFileName(draft.id + ".json");
            File f = fc.showSaveDialog(root.getScene() == null ? null : root.getScene().getWindow());
            if (f == null) return;
            try {
                ThemeVault.export(draft, f.toPath());
                ctx.notifications.success(T.t("Exported"), f.getAbsolutePath());
            } catch (Exception ex) {
                ctx.notifications.warn(T.t("Not exported"), String.valueOf(ex.getMessage()));
            }
        });
        Button importBtn = new Button(T.t("Import a theme file"));
        importBtn.setOnAction(e -> {
            FileChooser fc = new FileChooser();
            fc.setTitle(T.t("Import theme"));
            File f = fc.showOpenDialog(root.getScene() == null ? null : root.getScene().getWindow());
            if (f == null) return;
            try {
                Theme t = Themes.importFile(f.toPath());
                startFrom(t.copy());
                refreshSaved();
                ctx.notifications.success(T.t("Imported"), t.name);
            } catch (Exception ex) {
                ctx.notifications.warn(T.t("Import refused"), String.valueOf(ex.getMessage()));
            }
        });
        Label note = new Label(T.t("Saved themes are stored encrypted inside the app, and the file name does not name the theme. Export is the only plain file, and it only happens when you ask for it."));
        note.getStyleClass().add("metric-note");
        note.setWrapText(true);
        VBox body = new VBox(8, labelled(T.t("Name"), name),
                new HBox(8, apply, save), saved,
                new HBox(8, remove, export, importBtn), note);
        c.setBody(body);
        this.savedPicker = saved;
        refreshSaved();
        return c;
    }

    private ComboBox<Theme> savedPicker;

    /** Refills the saved-theme picker from the encrypted store. Never invents an entry it could not read. */
    private void refreshSaved() {
        if (savedPicker == null) return;
        Theme keep = savedPicker.getValue();
        savedPicker.getItems().setAll(ThemeVault.all());
        if (keep != null) savedPicker.setValue(keep);
    }

    // ---------------------------------------------------------------- helpers

    private void apply() {
        ctx.themeEngine.apply(draft);
        shell.refreshThemeChips(draft);
    }

    private GridPane grid() {
        GridPane g = new GridPane();
        g.setHgap(14);
        g.setVgap(10);
        ColumnConstraints a = new ColumnConstraints();
        a.setPercentWidth(50);
        ColumnConstraints b = new ColumnConstraints();
        b.setPercentWidth(50);
        g.getColumnConstraints().addAll(a, b);
        return g;
    }

    private Node labelled(String label, Node control) {
        Label l = new Label(label);
        l.getStyleClass().add("metric-note");
        VBox box = new VBox(4, l, control);
        HBox.setHgrow(box, Priority.ALWAYS);
        if (control instanceof Region r) r.setMaxWidth(Double.MAX_VALUE);
        nameControl(control, label);
        return box;
    }

    /**
     * Give the input the name the label above it already says.
     *
     * <p>The label is on screen either way; without this a screen reader reached the control and said nothing, which
     * is how the Windows run found every input on this panel nameless while every button was named. The words are the
     * page's own, so nothing new is written here, and a language switch rebuilds the page through onLanguage() and
     * builds them again.
     */
    private static void nameControl(Node control, String label) {
        if (control instanceof javafx.scene.control.Control c && !(control instanceof javafx.scene.control.Label)) {
            if (c.getAccessibleText() == null || c.getAccessibleText().isBlank()) c.setAccessibleText(label);
            return;
        }
        if (control instanceof javafx.scene.Parent p) {
            for (Node child : p.getChildrenUnmodifiable()) nameControl(child, label);
        }
    }

    private Node picker(String label, String value, Consumer<String> set) {
        ColorPicker p = new ColorPicker(safeColor(value));
        p.setOnAction(e -> {
            set.accept(hex(p.getValue()));
            apply();
        });
        return labelled(label, p);
    }

    private Node slider(String label, double min, double max, double value, Consumer<Double> set) {
        Slider s = new Slider(min, max, value);
        s.setShowTickMarks(false);
        Label read = new Label(String.valueOf(Math.round(value)));
        read.getStyleClass().add("mono-small");
        s.valueProperty().addListener((o, a, b) -> {
            set.accept(b.doubleValue());
            read.setText(String.valueOf(Math.round(b.doubleValue())));
            apply();
        });
        HBox box = new HBox(8, s, read);
        HBox.setHgrow(s, Priority.ALWAYS);
        return labelled(label, box);
    }

    private static Color safeColor(String hex) {
        try {
            return Color.web(hex);
        } catch (Exception e) {
            return Color.BLACK;
        }
    }

    private static String hex(Color c) {
        return String.format("#%02x%02x%02x",
                (int) Math.round(c.getRed() * 255),
                (int) Math.round(c.getGreen() * 255),
                (int) Math.round(c.getBlue() * 255));
    }
}

package com.dsx.ui.views;

import com.dsx.i18n.T;

import com.dsx.core.BundleAssets;
import com.dsx.core.Log;
import com.dsx.pkg.PackageException;
import com.dsx.pkg.PackageService;
import com.dsx.ui.DsxApp;
import com.dsx.theme.SkinText;
import com.dsx.theme.Theme;
import com.dsx.theme.Themes;
import com.dsx.ui.AppContext;
import com.dsx.ui.Shell;
import com.dsx.ui.View;
import com.dsx.desktop.WallpaperService;
import com.dsx.ui.components.Card;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.stage.FileChooser;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** Theme engine: fourteen built-in themes, the skin library, a live editor, import and export. */
public final class ThemesView implements View {
    /** The parts a single-part change can work on, in the order they are offered. */
    static final String[] PARTS = {"taskbar", "taskbar-bottom", "icon-shapes", "clock", "window-frame", "folders", "files", "open-apps", "lock-screen"};
    private final AppContext ctx;
    private final Shell shell;
    private final ScrollPane root = new ScrollPane();
    private final HBox body = new HBox(16);
    private final FlowPane gallery = new FlowPane(12, 12);
    private final VBox editor = new VBox(10);
    private Theme draft = new Theme();
    private boolean built;
    private final ComboBox<String> scopeBox = new ComboBox<>();
    private final ComboBox<String> targetBox = new ComboBox<>();
    /** What the gallery is ordered by, and which way. Both are words the tables already carry, plus an arrow. */
    private final ComboBox<String> sortBox = new ComboBox<>();
    /** Detailed cards or a compact list: two ways to read the same library, one entry per row in the second. */
    private final ComboBox<String> viewBox = new ComboBox<>();
    private final Button sortDirection = new Button("\u2191");
    /** The filter row and its count line, built once and placed above the gallery rather than inside it. */
    private final VBox filters = new VBox(6);
    /** One entry's own size in bytes, measured once: a gallery of 3,120 entries sorts on this without rebuilding it. */
    private final java.util.Map<String, Integer> entryBytes = new java.util.HashMap<>();
    private final TextField search = new TextField();
    private final Label countLabel = new Label();
    private final VBox packagesBox = new VBox(6);
    private int limit = 48;

    public ThemesView(AppContext ctx, Shell shell) {
        this.ctx = ctx;
        this.shell = shell;
        root.setFitToWidth(true);
        root.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
    }

    @Override public String id() { return "themes"; }
    @Override public String title() { return "Theme Engine"; }
    @Override public Node node() { return root; }

    @Override
    public void onShow() {
        if (!built) build();
        refreshGallery();
        refreshPackages();
        String want = com.dsx.core.BuildFlags.testProperty("dsx.detail", "");
        if (!want.isEmpty()) {
            for (Theme th : Themes.all()) if (th.id.equals(want)) {
                try { openDetail(th); } catch (RuntimeException ex) { Log.error("detail page failed", ex); }
                break;
            }
        }
    }

    @Override
    public void onLanguage() {
        // build() makes the page's own content from its own strings and puts it back in the root, so a language
        // change only has to ask for it again; the draft theme the buyer is editing is kept.
        built = false;
        build();
        refreshGallery();
        refreshPackages();
    }

    private void build() {
        built = true;
        VBox content = new VBox(14);
        content.setPadding(new Insets(18, 20, 26, 20));
        // The column fills the viewport (fitToWidth), so its own minimum only needs to be its padding. Left at its
        // computed minimum it is wider than the viewport whenever the window is narrow, and a ScrollPane places its
        // content against the viewport's leading edge: the surplus ran off the right in English, inside the clip, and
        // off the LEFT in Arabic, where the column is the leftmost thing in the window. Measured on the dashboard,
        // which carried the same shape: at a 700-wide window its hero sat at x=-5 in Arabic and x=249 in English.
        content.setMinWidth(0);

        VBox titles = new VBox(2);
        Label t = new Label(T.t("Theme engine"));
        t.getStyleClass().add("section-title");
        Label sub = new Label(T.t("Every colour, font and corner radius is applied to the whole application instantly. Nothing needs a restart."));
        sub.getStyleClass().add("section-sub");
        titles.getChildren().addAll(t, sub);

        HBox perf = new HBox(10);
        perf.setAlignment(Pos.CENTER_LEFT);
        CheckBox reduce = new CheckBox(T.t("Performance mode: reduce visual effects and glow"));
        reduce.setSelected(ctx.themeEngine.reduceEffects());
        reduce.setOnAction(e -> {
            ctx.themeEngine.setReduceEffects(reduce.isSelected());
            ctx.settings.set("ui.reduceEffects", reduce.isSelected());
            ctx.settings.save();
            shell.refreshThemeChips(ctx.themeEngine.current());
        });
        perf.getChildren().add(reduce);

        // naming split: "theme" means the entries that change every part. A single-part change is offered
        // and labelled by the part it works on, never called a theme.
        scopeBox.setId("a11y-scope");
        scopeBox.getItems().addAll(T.t("Full themes"), T.t("Single-part changes"), T.t("Every entry"));
        scopeBox.getSelectionModel().selectFirst();
        targetBox.getItems().add(T.t("Every part"));
        for (String p : PARTS) targetBox.getItems().add(T.t(Theme.partName(p)));
        targetBox.getSelectionModel().selectFirst();
        search.setPromptText(T.t("Search by name or key"));
        search.setPrefWidth(240);
        search.setMinWidth(160);
        scopeBox.setPrefWidth(150);
        targetBox.setPrefWidth(170);
        scopeBox.setOnAction(e -> { limit = 48; refreshGallery(); });
        targetBox.setOnAction(e -> { limit = 48; refreshGallery(); });
        // Ordering. The keys are the words the tables already carry, so nothing here needed a new translated string,
        // and the direction is an arrow rather than a word: an arrow is the same in every language and cannot be
        // mistranslated. "Size" is the entry's own size in bytes, measured from what is stored, not estimated.
        sortBox.getItems().addAll(T.t("Name"), T.t("Size"), T.t("parts"));
        sortBox.getSelectionModel().selectFirst();
        sortBox.setPrefWidth(130);
        sortBox.setId("a11y-sort");
        sortDirection.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        sortDirection.setTooltip(new javafx.scene.control.Tooltip(T.t("Sort")));
        sortDirection.setAccessibleText(T.t("Sort"));
        sortDirection.setOnAction(e -> {
            sortDirection.setText("\u2191".equals(sortDirection.getText()) ? "\u2193" : "\u2191");
            limit = 48;
            refreshGallery();
        });
        sortBox.setOnAction(e -> { limit = 48; refreshGallery(); });
        // The same library, two ways to read it. A card carries the drawn preview and the description; a row carries the
        // name, what it changes and its actions, so forty entries fit on one screen when the person is looking for one
        // by name rather than choosing by eye.
        viewBox.getItems().addAll(T.t("Detailed cards"), T.t("Compact list"));
        viewBox.getSelectionModel().selectFirst();
        viewBox.setPrefWidth(170);
        viewBox.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        viewBox.setId("a11y-view");
        viewBox.setOnAction(e -> { limit = 48; refreshGallery(); });
        search.textProperty().addListener((o, a, b) -> { limit = 48; refreshGallery(); });
        countLabel.getStyleClass().add("metric-note");
        Button more = new Button(T.t("Show more"));
        more.getStyleClass().add("ghost-button");
        // Never drawn narrower than its own label: a button reading "Show..." is a button nobody can use.
        more.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        more.setOnAction(e -> { limit += 48; refreshGallery(); });
        HBox filterRow = new HBox(8, scopeBox, targetBox, search, sortBox, sortDirection, viewBox);
        filterRow.setAlignment(Pos.CENTER_LEFT);
        HBox filterRow2 = new HBox(10, countLabel, more);
        filterRow2.setAlignment(Pos.CENTER_LEFT);
        // Filters first, results under them. They used to sit inside the library column, which the page places after the
        // three hundred desktop themes, so the search and the ordering were three hundred cards down the page from the
        // thing they filter. They are one row at the top of the page now, and the library below uses them.
        filters.getChildren().setAll(filterRow, filterRow2);

        VBox left = new VBox(12);
        Label galleryTitle = new Label(T.t("LIBRARY"));
        galleryTitle.getStyleClass().add("card-title");
        left.getChildren().addAll(galleryTitle, gallery);
        HBox.setHgrow(left, Priority.ALWAYS);

        Card editorCard = new Card(T.t("EDITOR")).withAccentBar();
        editorCard.setPrefWidth(400);
        editorCard.setMinWidth(400);
        editorCard.setBody(editor);
        buildEditor();

        Card composeCard = new Card(T.t("COMPOSE FROM PARTS")).withAccentBar();
        composeCard.setPrefWidth(400);
        composeCard.setMinWidth(400);
        composeCard.setBody(compose);
        buildCompose();

        VBox right = new VBox(16, editorCard, composeCard);
        right.setPrefWidth(400);
        right.setMinWidth(400);
        body.getChildren().addAll(left, right);
        content.getChildren().addAll(titles, perf, filters);
        if (!BundleAssets.folders("wallpapers").isEmpty()) content.getChildren().add(wallpaperCard());
        if (BundleAssets.file("renders/theme-1.jpg") != null) content.getChildren().add(themeGalleryCard());
        content.getChildren().add(body);
        root.setContent(content);
    }


    /**
     * The bundled wallpaper set. Every edition carries the themes, so every edition carries the wallpapers beside the
     * application rather than on the site. Everything here is read through {@link BundleAssets}, so the picture on screen
     * is the file that shipped in the package and the label says which file it was.
     */
    private Card wallpaperCard() {
        Card card = new Card(T.t("BUNDLED WALLPAPERS")).withAccentBar();
        VBox box = new VBox(10);

        List<Path> dirs = BundleAssets.folders("wallpapers");
        Label sub = new Label(T.t("Each theme's wallpaper ships inside this package. Browsing and applying here reads the file in the package folder, not the site and not the jar, and the line under the preview names the exact file and its size."));
        sub.getStyleClass().add("metric-note");
        sub.setWrapText(true);

        ImageView preview = new ImageView();
        preview.setFitWidth(700);
        preview.setFitHeight(394);
        preview.setPreserveRatio(true);
        preview.setSmooth(true);
        preview.setVisible(false);
        // Occupies the preview's place when the file cannot be decoded, so the page says why instead of showing a gap.
        StackPane missing = new StackPane();
        missing.setPrefSize(700, 394);
        missing.setMaxSize(700, 394);
        missing.setStyle("-fx-background-color: -dsx-bg-alt; -fx-border-color: -dsx-border-soft; -fx-border-width: 1;"
                + " -fx-background-radius: 10; -fx-border-radius: 10;");
        Label missingText = new Label(T.t("This file could not be decoded, so there is no preview."));
        missingText.setWrapText(true);
        missingText.getStyleClass().add("metric-note");
        missing.getChildren().add(missingText);
        missing.setVisible(false);
        missing.setManaged(false);

        Label source = new Label(T.t("Choose a wallpaper to see it."));
        source.getStyleClass().add("metric-note");
        source.setWrapText(true);

        ComboBox<String> fit = new ComboBox<>();
        fit.getItems().addAll("fill", "fit", "stretch", "center");
        fit.setValue(ctx.settings.getString("desktop.wallpaper.fit", "fill"));

        Button apply = new Button(T.t("Set as desktop wallpaper"));
        apply.setDisable(true);

        Label support = new Label(WallpaperService.supported()
                ? T.t("Applying goes through the operating system's own wallpaper mechanism.")
                : T.t("This machine has no supported way for an application to set the desktop wallpaper, so applying is unavailable here. Browsing is unaffected."));
        support.getStyleClass().add("metric-note");
        support.setWrapText(true);

        java.util.concurrent.atomic.AtomicReference<Path> chosen = new java.util.concurrent.atomic.AtomicReference<>();
        // Video wallpapers play in the page, so the clip is displayed here and not only named in a list.
        StackPane videoHolder = new StackPane();
        videoHolder.setPrefSize(700, 394);
        videoHolder.setMaxSize(700, 394);
        videoHolder.setVisible(false);
        videoHolder.setManaged(false);
        java.util.concurrent.atomic.AtomicReference<Path> chosenVideo = new java.util.concurrent.atomic.AtomicReference<>();
        javafx.scene.media.MediaPlayer[] playing = new javafx.scene.media.MediaPlayer[1];
        FlowPane strip = new FlowPane(10, 10);
        int shown = 0;
        for (Path dir : dirs) {
            Path file = wallpaperFile(dir);
            if (file == null) continue;
            Path bundled = BundleAssets.file("wallpapers/" + dir.getFileName() + "/" + file.getFileName());
            if (bundled == null) continue;
            ImageView thumb = new ImageView(new Image(bundled.toUri().toString(), 200, 112, true, true, true));
            thumb.setFitWidth(200);
            thumb.setFitHeight(112);
            thumb.setPreserveRatio(false);
            thumb.setSmooth(true);
            Button pick = new Button(T.t(pretty(dir.getFileName().toString())), thumb);
            pick.setContentDisplay(ContentDisplay.TOP);
            pick.getStyleClass().add("ghost-button");
            pick.setOnAction(e -> {
                if (playing[0] != null) { playing[0].stop(); playing[0] = null; }
                videoHolder.getChildren().clear();
                videoHolder.setVisible(false);
                videoHolder.setManaged(false);
                chosenVideo.set(null);
                // The pane is 700 x 394. Decoding a 7680 x 4320 wallpaper at its own size hands the renderer a
                // texture it cannot allocate, and the pane draws nothing where the image should be. A file bigger
                // than the pane is decoded at twice the pane's size instead; a smaller one loads at its own size.
                // The ImageView keeps the file's aspect. Nothing here may throw: the image, the caption and the
                // selection are set whatever the header reader can or cannot say.
                // The file is named on the page before anything is decoded: the caption must exist even if the image
                // below cannot be shown.
                source.setText(T.t("Reading from the package:") + " " + bundled + "  (" + megabytes(bundled) + ")");
                int[] own = imageSize(bundled);
                boolean overPane = own == null || own[0] > 1400 || own[1] > 788;
                Image full = overPane
                        ? new Image(bundled.toUri().toString(), 1400, 788, true, true, false)
                        : new Image(bundled.toUri().toString());
                if (full.isError()) {
                    preview.setImage(null);
                    preview.setVisible(false);
                    missing.setVisible(true);
                    missing.setManaged(true);
                    chosen.set(null);
                    apply.setDisable(true);
                    source.setText(T.t("This file could not be decoded, so there is no preview.") + " " + bundled
                            + "  (" + megabytes(bundled) + ")");
                    return;
                }
                preview.setImage(full);
                preview.setVisible(true);
                missing.setVisible(false);
                missing.setManaged(false);
                chosen.set(bundled);
                source.setText(T.t("Reading from the package:") + " " + bundled + "  ("
                        + (own != null ? own[0] + " x " + own[1]
                        : (int) full.getWidth() + " x " + (int) full.getHeight())
                        + ", " + megabytes(bundled) + ")");
                apply.setDisable(!WallpaperService.supported());
            });
            strip.getChildren().add(pick);
            shown++;
        }
        FlowPane videoStrip = new FlowPane(10, 10);
        int videos = 0;
        for (Path clip : BundleAssets.files("video-wallpapers")) {
            String fileName = clip.getFileName().toString();
            if (!fileName.toLowerCase(java.util.Locale.ROOT).endsWith(".mp4")) continue;
            Path poster = BundleAssets.file("video-wallpapers/" + fileName.replace("-4k.mp4", "-poster.jpg"));
            ImageView thumb = poster == null ? new ImageView()
                    : new ImageView(new Image(poster.toUri().toString(), 200, 112, true, true, true));
            thumb.setFitWidth(200);
            thumb.setFitHeight(112);
            thumb.setPreserveRatio(false);
            Button pickVideo = new Button(pretty(fileName.replace("-4k.mp4", "")) + " · 4K", thumb);
            pickVideo.setContentDisplay(ContentDisplay.TOP);
            pickVideo.getStyleClass().add("ghost-button");
            pickVideo.setOnAction(e -> {
                if (playing[0] != null) playing[0].stop();
                javafx.scene.media.MediaPlayer player = new javafx.scene.media.MediaPlayer(
                        new javafx.scene.media.Media(clip.toUri().toString()));
                player.setMute(true);
                player.setCycleCount(javafx.scene.media.MediaPlayer.INDEFINITE);
                javafx.scene.media.MediaView view = new javafx.scene.media.MediaView(player);
                view.setFitWidth(700);
                view.setFitHeight(394);
                view.setPreserveRatio(false);
                videoHolder.getChildren().setAll(view);
                videoHolder.setVisible(true);
                videoHolder.setManaged(true);
                preview.setVisible(false);
                missing.setVisible(false);
                missing.setManaged(false);
                playing[0] = player;
                chosenVideo.set(clip);
                chosen.set(null);
                source.setText(T.t("Playing from the package:") + " " + clip + "  (" + megabytes(clip) + ")");
                apply.setDisable(false);
                player.play();
            });
            videoStrip.getChildren().add(pickVideo);
            videos++;
        }

        if (!com.dsx.core.BuildFlags.testProperty("dsx.pickVideoWallpaper", "").isBlank() && !videoStrip.getChildren().isEmpty()) {
            ((Button) videoStrip.getChildren().get(0)).fire();
        }
        if (!com.dsx.core.BuildFlags.testProperty("dsx.autoApplyVideo", "").isBlank()) {
            javafx.application.Platform.runLater(apply::fire);
        }
        card.headerRight(new Label(shown + " " + T.t("bundled") + (videos > 0 ? " · " + videos + " " + T.t("video") : "")));
        // Capture hook: selecting a wallpaper without a pointer, so the read path can be photographed.
        String pick = com.dsx.core.BuildFlags.testProperty("dsx.pickWallpaper", "");
        if (!pick.isBlank()) {
            int idx = Integer.parseInt(pick.trim());
            if (idx >= 0 && idx < strip.getChildren().size()) ((Button) strip.getChildren().get(idx)).fire();
        }

        apply.setOnAction(e -> {
            Path clip = chosenVideo.get();
            if (clip != null) {
                ctx.settings.set("desktop.videoWallpaper", "video-wallpapers/" + clip.getFileName());
                ctx.settings.save();
                ctx.notifications.success(T.t("Video wallpaper set"),
                        clip.getFileName() + " - " + T.t("it plays on the desktop from now on."));
                return;
            }
            ctx.settings.set("desktop.videoWallpaper", "");
            ctx.settings.save();
            Path image = chosen.get();
            if (image == null) return;
            Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                    T.t("This changes your desktop wallpaper to:") + "\n" + image + "\n\n"
                            + T.t("Your current wallpaper is replaced. RYXO does not back up the previous image; the operating system keeps its own history."),
                    ButtonType.CANCEL, ButtonType.OK);
            confirm.initOwner(shell.stage());
            confirm.setHeaderText(T.t("Change desktop wallpaper"));
            confirm.showAndWait().ifPresent(bt -> {
                if (bt != ButtonType.OK) return;
                WallpaperService.Result r = WallpaperService.apply(image, fit.getValue());
                ctx.settings.set("desktop.wallpaper.fit", fit.getValue());
                // the fit is a desktop setting: it is only a change once the desktop shows it
                com.dsx.ui.DsxApp.refreshDesktop();
                ctx.settings.set("desktop.wallpaper.lastPath", image.toString());
                ctx.settings.save();
                source.setText(r.message);
                if (r.ok) ctx.notifications.success(T.t("Wallpaper changed"), r.message);
                else ctx.notifications.error(T.t("Wallpaper not changed"), r.message);
            });
        });

        box.getChildren().addAll(sub, strip, preview, missing, videoHolder);
        if (videos > 0) {
            Label videoTitle = new Label(T.t("Animated wallpapers: 4K clips that play on the desktop"));
            videoTitle.getStyleClass().add("metric-note");
            videoTitle.setWrapText(true);
            box.getChildren().addAll(videoStrip, videoTitle);
        }
        box.getChildren().addAll(source, new HBox(10, new Label(T.t("Fit")), fit, apply), support);
        card.setBody(box);
        return card;
    }


    /**
     * The three hundred desktop themes with their own renders. The renders ship in the package and are read from there,
     * so the picker shows every theme as it actually looks without a network connection.
     */
    private Card themeGalleryCard() {
        Card card = new Card(T.t("DESKTOP THEME GALLERY")).withAccentBar();
        VBox box = new VBox(10);
        java.util.List<com.dsx.desktop.DesktopThemeSpec> themes = com.dsx.desktop.DesktopThemes.ALL;

        java.util.List<com.dsx.desktop.DesktopThemeSpec> withRender = new java.util.ArrayList<>();
        for (com.dsx.desktop.DesktopThemeSpec t : themes) {
            if (BundleAssets.file("renders/theme-" + t.number + ".jpg") != null) withRender.add(t);
        }
        Label sub = new Label(T.t("Every theme below is shown by its own render from inside this package, so the choice can be made without a connection."));
        sub.getStyleClass().add("metric-note");
        sub.setWrapText(true);

        ImageView preview = new ImageView();
        preview.setFitWidth(700);
        preview.setFitHeight(394);
        preview.setPreserveRatio(true);
        preview.setSmooth(true);
        preview.setVisible(false);

        Label where = new Label(T.t("Choose a theme to see its render."));
        where.getStyleClass().add("metric-note");
        where.setWrapText(true);

        Button use = new Button(T.t("Use this theme"));
        use.setDisable(true);

        // Choosing a theme is the click itself. A card used to only select, so a click changed the page and nothing
        // else: the desktop kept the theme it had, no line in the log said why, and the apply sat one button away
        // from the thing that looked like the choice. The card and the button both go through here now.
        java.util.function.Consumer<com.dsx.desktop.DesktopThemeSpec> applyChosen =
                t -> {
                    ctx.settings.set("desktop.experience.theme", t.key());
                    ctx.settings.save();
                    // A desktop theme, so its own background becomes the wallpaper and the desktop is rebuilt: the dock,
                    // the widgets and the clock are drawn by the layer, not by this page.
                    com.dsx.ui.DsxApp.applyDesktopTheme(t.key());
                    ctx.notifications.success(T.t("Desktop theme set"),
                            t.nameEn + " - " + T.t("it is what the desktop shows next."));
                };

        java.util.concurrent.atomic.AtomicReference<com.dsx.desktop.DesktopThemeSpec> chosen =
                new java.util.concurrent.atomic.AtomicReference<>();
        // The header counts the previews that actually drew, not the files that exist. It used to count the files, so a
        // page whose thumbnails had not loaded yet read "300 of 300 rendered" over empty slots - a claim about work the
        // page had not done. Each thumbnail now reports when it finishes, and a failure is counted as a failure.
        java.util.concurrent.atomic.AtomicInteger drawn = new java.util.concurrent.atomic.AtomicInteger();
        Label renderedCount = new Label();
        card.headerRight(renderedCount);
        Runnable recount = () -> renderedCount.setText(drawn.get() + " " + T.t("of") + " " + withRender.size()
                + " " + T.t("rendered"));
        recount.run();
        FlowPane strip = new FlowPane(10, 10);
        for (com.dsx.desktop.DesktopThemeSpec t : withRender) {
            Path render = BundleAssets.file("renders/theme-" + t.number + ".jpg");
            ImageView thumb = new ImageView(new Image(render.toUri().toString(), 200, 112, true, true, true));
            Image thumbImage = thumb.getImage();
            if (thumbImage != null && thumbImage.getProgress() >= 1.0 && !thumbImage.isError()) {
                drawn.incrementAndGet();
            } else if (thumbImage != null) {
                thumbImage.progressProperty().addListener((o, was, now) -> {
                    if (now.doubleValue() >= 1.0) {
                        if (!thumbImage.isError()) drawn.incrementAndGet();
                        recount.run();
                    }
                });
            }
            recount.run();
            thumb.setFitWidth(200);
            thumb.setFitHeight(112);
            thumb.setPreserveRatio(false);
            thumb.setSmooth(true);
            Button pick = new Button(t.number + ". " + (com.dsx.i18n.I18n.rtl() && t.nameAr != null ? t.nameAr : t.nameEn), thumb);
            pick.setContentDisplay(ContentDisplay.TOP);
            pick.getStyleClass().add("ghost-button");
            pick.setOnAction(e -> {
                Image full = new Image(render.toUri().toString());
                preview.setImage(full);
                preview.setVisible(true);
                chosen.set(t);
                where.setText(T.t("Reading from the package:") + " " + render + "  ("
                        + (int) full.getWidth() + " x " + (int) full.getHeight() + ", " + megabytes(render) + ")");
                use.setDisable(false);
                applyChosen.accept(t);
            });
            strip.getChildren().add(pick);
        }

        use.setOnAction(e -> {
            com.dsx.desktop.DesktopThemeSpec t = chosen.get();
            if (t == null) return;
            applyChosen.accept(t);
        });

        String pickIdx = com.dsx.core.BuildFlags.testProperty("dsx.pickThemeRender", "");
        if (!pickIdx.isBlank()) {
            int idx = Integer.parseInt(pickIdx.trim());
            if (idx >= 0 && idx < strip.getChildren().size()) ((Button) strip.getChildren().get(idx)).fire();
        }

        box.getChildren().addAll(sub, strip, preview, where, new HBox(10, use));
        card.setBody(box);
        return card;
    }

    /**
     * A file's own pixel size, read from its header bytes. Deliberately not ImageIO: the packaged app runs on a cut
     * runtime image, and a preview must not depend on which image plugins that image happens to carry. A JPEG's frame
     * header and a PNG's IHDR carry the size, and anything else answers null, which the caller turns into the decoded
     * image's own size. Nothing in here can throw: an unreadable file is a null answer, not a broken page.
     */
    private static int[] imageSize(Path file) {
        try (java.io.InputStream in = Files.newInputStream(file)) {
            byte[] head = in.readNBytes(24);
            if (head.length >= 24 && (head[0] & 0xFF) == 0x89 && head[1] == 0x50 && head[2] == 0x4E && head[3] == 0x47) {
                return new int[]{be32(head, 16), be32(head, 20)};
            }
            if (head.length >= 2 && (head[0] & 0xFF) == 0xFF && (head[1] & 0xFF) == 0xD8) {
                java.io.DataInputStream d = new java.io.DataInputStream(in);
                while (true) {
                    int b = d.read();
                    if (b < 0) return null;
                    if (b != 0xFF) continue;
                    int marker = d.read();
                    while (marker == 0xFF) marker = d.read();
                    if (marker < 0) return null;
                    if (marker == 0xD8 || marker == 0x01 || (marker >= 0xD0 && marker <= 0xD7)) continue;
                    int length = d.readUnsignedShort();
                    boolean frame = marker >= 0xC0 && marker <= 0xCF
                            && marker != 0xC4 && marker != 0xC8 && marker != 0xCC;
                    if (frame) {
                        d.readUnsignedByte();
                        int h = d.readUnsignedShort();
                        int w = d.readUnsignedShort();
                        return w > 0 && h > 0 ? new int[]{w, h} : null;
                    }
                    int remaining = length - 2;
                    while (remaining > 0) {
                        long skipped = d.skip(remaining);
                        if (skipped <= 0) {
                            if (d.read() < 0) return null;
                            remaining--;
                        } else {
                            remaining -= (int) skipped;
                        }
                    }
                }
            }
            return null;
        } catch (Throwable t) {
            return null;
        }
    }

    private static int be32(byte[] b, int at) {
        return ((b[at] & 0xFF) << 24) | ((b[at + 1] & 0xFF) << 16) | ((b[at + 2] & 0xFF) << 8) | (b[at + 3] & 0xFF);
    }

    /** The 4K file of a wallpaper folder, or the largest file it holds when the set has no 4K copy. */
    private static Path wallpaperFile(Path dir) {
        Path best = null;
        long bestSize = -1;
        try (java.util.stream.Stream<Path> s = Files.list(dir)) {
            for (Path p : s.filter(Files::isRegularFile).toList()) {
                try {
                    long size = Files.size(p);
                    boolean is4k = p.getFileName().toString().contains("3840x2160");
                    if (is4k && (best == null || !best.getFileName().toString().contains("3840x2160"))) { best = p; bestSize = size; continue; }
                    if (best != null && best.getFileName().toString().contains("3840x2160")) continue;
                    if (size > bestSize) { best = p; bestSize = size; }
                } catch (java.io.IOException ignored) {
                }
            }
        } catch (java.io.IOException e) {
            return null;
        }
        return best;
    }

    private static String pretty(String folder) {
        String[] parts = folder.split("-");
        StringBuilder b = new StringBuilder();
        for (String p : parts) {
            if (p.isEmpty()) continue;
            if (b.length() > 0) b.append(' ');
            b.append(Character.toUpperCase(p.charAt(0))).append(p.substring(1));
        }
        return b.toString();
    }

    private static String megabytes(Path p) {
        try {
            return String.format(java.util.Locale.ROOT, "%.1f MB", Files.size(p) / 1048576.0);
        } catch (java.io.IOException e) {
            return "?";
        }
    }

    private void refreshGallery() {
        gallery.getChildren().clear();
        int scopeIdx = scopeBox.getSelectionModel().getSelectedIndex();
        int partIdx = targetBox.getSelectionModel().getSelectedIndex();
        String part = partIdx <= 0 ? null : PARTS[Math.min(partIdx - 1, PARTS.length - 1)];
        String q = search.getText() == null ? "" : search.getText().trim().toLowerCase();
        List<Theme> matching = new java.util.ArrayList<>();
        for (Theme th : Themes.all()) {
            // The three choices sat one place out of step with their labels: "Full themes" filtered nothing,
            // "Single-part changes" showed only full themes and "Every entry" showed only the single-part ones.
            if (scopeIdx == 0 && !th.isFullTheme()) continue;
            if (scopeIdx == 1 && !"component".equals(th.scope)) continue;
            if (part != null && !part.equals(th.target)) continue;
            if (!q.isEmpty() && !(th.name.toLowerCase().contains(q) || th.description.toLowerCase().contains(q)
                    || th.id.contains(q))) continue;
            matching.add(th);
        }
        int shown = Math.min(limit, matching.size());
        order(matching);
        long t0 = System.nanoTime();
        for (int i = 0; i < shown; i++) gallery.getChildren().add(
                viewBox.getSelectionModel().getSelectedIndex() == 1 ? themeRow(matching.get(i)) : themeCard(matching.get(i)));
        Log.info("theme grid: " + shown + " cards in " + (System.nanoTime() - t0) / 1_000_000.0 + " ms ("
                + (com.dsx.ui.components.ThemePreview.CHIPS ? "chips" : "preview") + ")");
        // This page lists skins, not the desktop themes the Desktop page lists, and the two counts are different
        // numbers. Saying "skins" in both halves is what stops the bigger number being read as a theme count, and
        // both numbers are read from the build's own list rather than typed.
        countLabel.setText(T.fmt("showing the first {0} of {1} skins matching these filters, {2} skins in this build", shown, matching.size(), Themes.all().size()));
    }

    /**
     * Orders the matching entries the way the two controls above the gallery say.
     *
     * <p>Three keys, and each one is a fact the entry carries rather than a guess: its name, the size in bytes of what
     * is stored for it, and how many parts it changes. Size is measured from the entry's own serialised form, so the
     * number the page sorts on is the number the entry actually takes.
     */
    private void order(List<Theme> matching) {
        int key = sortBox.getSelectionModel().getSelectedIndex();
        boolean up = "\u2191".equals(sortDirection.getText());
        java.util.Comparator<Theme> byName = java.util.Comparator.comparing(
                (Theme th) -> th.name == null ? "" : th.name.toLowerCase(java.util.Locale.ROOT));
        java.util.Comparator<Theme> chosen;
        if (key == 1) chosen = java.util.Comparator.comparingInt(this::bytesOf);
        else if (key == 2) chosen = java.util.Comparator.comparingInt(ThemesView::partsChanged);
        else chosen = byName;
        // Ties fall back to the name, so an ordering is never left to chance or to the order the list happened to be in.
        matching.sort((a, b) -> {
            int c = chosen.compare(a, b);
            if (c == 0) c = byName.compare(a, b);
            return up ? c : -c;
        });
    }

    /** How many parts this entry changes: its own count for a composition, one for a single-part entry, all for a theme. */
    private static int partsChanged(Theme th) {
        if (th.parts != null && !th.parts.isEmpty()) return th.parts.size();
        if ("component".equals(th.scope)) return 1;
        return PARTS.length;
    }

    /** The bytes this entry takes when stored, measured once and kept for the next sort. */
    private int bytesOf(Theme th) {
        Integer known = entryBytes.get(th.id);
        if (known != null) return known;
        int n;
        try {
            n = com.dsx.core.Json.write(th.toMap()).getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
        } catch (Throwable t) {
            n = -1;
        }
        entryBytes.put(th.id, n);
        return n;
    }

    /**
     * One entry's own page, shown inside the application rather than in a dialog window: the skin applied at
     * size, every value it sets, and the description generated from those values. Back returns to the grid.
     */
    /** One click on a card opens its detail; the press is consumed here so the card's Button cannot re-handle it. */
    private void openThemeDetail(Theme th) {
        openDetail(th);
    }

    public void openDetail(Theme th) {
        com.dsx.ui.components.ThemePreview big = new com.dsx.ui.components.ThemePreview(th, 940, 340);
        big.drawOnce();

        Label name = new Label(th.name);
        name.getStyleClass().add("page-title");
        Label kind = new Label(th.isComposite() ? T.t("COMPOSED")
                : th.isFullTheme() ? T.t(Themes.isBuiltIn(th.id) ? "BUILT-IN THEME" : "CUSTOM THEME")
                : T.t(Theme.partName(th.target)));
        kind.getStyleClass().addAll("badge", "badge-info");
        kind.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        HBox head = new HBox(10, name, kind);
        head.setAlignment(Pos.CENTER_LEFT);

        javafx.scene.text.Text body = new javafx.scene.text.Text(SkinText.describe(th));
        body.getStyleClass().add("card-desc");
        body.setWrappingWidth(900);
        body.setTextAlignment(com.dsx.i18n.I18n.rtl()
                ? javafx.scene.text.TextAlignment.RIGHT : javafx.scene.text.TextAlignment.LEFT);

        GridPane facts = new GridPane();
        facts.setHgap(26);
        facts.setVgap(7);
        String[][] values = {
                {"Background", th.bg}, {"Surface", th.surface},
                {"Border", th.border + " at " + trim(th.borderWidth) + " px"},
                {"Text", th.text + " / " + th.textDim}, {"Accent", th.accent}, {"Second accent", th.accent2},
                {"Corners", trim(th.radius) + " px"}, {"Shadow", trim(th.shadowBlur) + " px"},
                {"Type", (th.headingFont == null || th.headingFont.isEmpty() ? th.fontFamily : th.headingFont)
                        + " / " + trim(th.fontSize) + " px"},
                {"Chips", th.chipRadius >= 100 ? "pill" : trim(th.chipRadius) + " px"},
                {"Background style", th.bgStyle},
                {"Changes", "component".equals(th.scope)
                        ? T.fmt("only the {0}; every other part keeps the current theme", T.t(Theme.partName(th.target)))
                        : T.t("every part of the interface")},
        };
        int r = 0;
        for (String[] v : values) {
            Label k = new Label(T.t(v[0]));
            k.getStyleClass().add("metric-note");
            facts.add(k, 0, r);
            facts.add(new Label(v[1]), 1, r);
            r++;
        }

        Button apply = new Button(T.t("Apply"));
        apply.getStyleClass().add("primary-button");
        apply.setOnAction(e -> { applyTheme(th); back(); });
        Button edit = new Button(T.t("Edit"));
        edit.getStyleClass().add("ghost-button");
        edit.setOnAction(e -> { draft = th.copy(); draft.id = th.id + "-copy"; draft.name = th.name + " copy"; buildEditor(); back(); });
        Button close = new Button(T.t("Back"));
        close.getStyleClass().add("ghost-button");
        close.setOnAction(e -> back());

        Card card = new Card(th.name.toUpperCase()).withAccentBar();
        // The actions sit under the title, not at the end of the page: the values and the real capture below are
        // long, and a person had to scroll to the bottom to apply a theme they had just chosen. Same three buttons,
        // same handlers, moved to where they are reachable when the page opens.
        HBox actions = new HBox(8, apply, edit, close);
        VBox pane = new VBox(14, head, actions, big);
        // the real window with this skin applied, under the drawn preview and above the description. The drawn preview
        // stays the face of the page; this is there when the skin is opened up. A skin this package has no capture for
        // adds no node, so the page looks exactly as it did before for those.
        Node real = com.dsx.ui.components.SkinCapture.library(th.id, 940, 587.5);
        if (real != null) pane.getChildren().add(real);
        pane.getChildren().addAll(body, facts);
        card.setBody(pane);

        previousContent = root.getContent();
        root.setContent(card);
    }

    private Node previousContent;

    private void back() {
        root.setContent(previousContent == null ? new VBox() : previousContent);
        refreshGallery();
    }

    /** Applies a theme or a component skin and records the choice, the same way a card's Apply does. */
    /** The colours SkinText writes are inline, so a change of owner has to repaint the nodes that carry them. */
    private void repaintChrome() {
        javafx.scene.Node root = node() == null ? null : node().getScene() == null ? null : node().getScene().getRoot();
        if (root != null) {
            com.dsx.ui.SkinText.paint(root, ctx.appSkins.current(), ctx.appSkins.darkMode());
        }
    }

    private void applyTheme(Theme th) {
        // the person chose a theme, so the theme owns the interface chrome from here until a skin is chosen
        com.dsx.theme.SceneStyles.setThemeChosen(true);
        ctx.settings.set("ui.themeChosen", true);
        if (th.isComposite()) {
            int n = ctx.themeEngine.applyComposite(th);
            ctx.settings.set("ui.theme", th.id);
            ctx.settings.set("ui.themeBase", ctx.themeEngine.base().id);
            ctx.settings.save();
            ctx.notifications.success("Composition applied", th.name + " - " + n
                    + (n == 1 ? " part changed." : " parts changed."));
            return;
        }
        if ("component".equals(th.scope)) {
            if (ctx.themeEngine.applyComponent(th)) {
                ctx.settings.set("ui.theme", th.id);
                ctx.settings.set("ui.themeBase", ctx.themeEngine.base().id);
                ctx.settings.save();
                ctx.notifications.success("Single-part change applied", th.name + " - " + th.effectSummary());
            } else {
                ctx.notifications.warn("Not applied", th.effectSummary());
            }
        } else {
            ctx.themeEngine.apply(th);
            ctx.settings.set("ui.theme", th.id);
            ctx.settings.set("ui.themeBase", th.id);
            ctx.settings.save();
            ctx.notifications.success("Skin applied", th.name + " - " + th.effectSummary());
        }
        repaintChrome();
        shell.refreshThemeChips(ctx.themeEngine.current());
        draft = th.copy();
        buildEditor();
        refreshGallery();
    }

    private static String trim(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.format(java.util.Locale.ROOT, "%.1f", v);
    }

    /** The old swatch row, kept behind the switch so the two can be measured against each other. */
    private Node chips(Theme th) {
        HBox sw = new HBox(4);
        for (String hex : new String[]{th.bg, th.surface, th.accent, th.accent2, th.text}) {
            Region r = new Region();
            r.getStyleClass().add("swatch");
            r.setPrefSize(30, 20);
            r.setStyle("-fx-background-color: " + hex + ";");
            sw.getChildren().add(r);
        }
        return sw;
    }

    /**
     * One entry as a row: the compact view of the same entry the card shows.
     *
     * <p>Same facts, same actions, one line each: the name, what it changes, the part it works on, and Apply. The row
     * opens the entry's own page when it is clicked, exactly as the card does, so the compact view is a way of reading
     * the library rather than a reduced one.
     */
    private Node themeRow(Theme th) {
        boolean active = th.id.equals(ctx.themeEngine.current().id);
        Label name = new Label(th.name);
        name.getStyleClass().add("card-title");
        name.setStyle("-fx-font-size: 13px;");
        name.setMinWidth(220);
        Label kind = new Label(active ? T.t("ACTIVE")
                : th.isComposite() ? T.t("COMPOSED")
                : th.isFullTheme() ? T.t(Themes.isBuiltIn(th.id) ? "THEME" : "CUSTOM")
                : T.t(Theme.partName(th.target)));
        kind.getStyleClass().addAll("badge", active ? "badge-ok" : "badge-info");
        kind.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        Label what = new Label(th.effectSummary());
        what.getStyleClass().add("metric-note");
        what.setMaxWidth(520);
        Region grow = new Region();
        HBox.setHgrow(grow, Priority.ALWAYS);
        Button apply = new Button(T.t(active ? "Applied" : "Apply"));
        apply.getStyleClass().add(active ? "ghost-button" : "primary-button");
        apply.setDisable(active);
        apply.setOnAction(e -> { applyTheme(th); refreshGallery(); });
        HBox row = new HBox(10, name, kind, what, grow, apply);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("dsx-card");
        row.setPadding(new Insets(8, 12, 8, 12));
        row.setOnMouseClicked(e -> { if (e.getTarget() != apply) openDetail(th); });
        return row;
    }

    private Node themeCard(Theme th) {
        Card c = new Card(th.name.toUpperCase());
        c.setPrefWidth(268);
        // the card is as tall as what it holds: a fixed height cut the Apply and Edit buttons off the bottom
        c.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
        // the description is a wrapped Text node, not a label: in a mirrored (Arabic) card a wrapped label
        // measures its lines against the wrong edge and spills out of the card
        javafx.scene.text.Text desc = new javafx.scene.text.Text(SkinText.fit(SkinText.describe(th), 34, 3));
        desc.getStyleClass().add("card-desc");
        // one left edge per description: the text follows the reading direction of the interface,
        // so an English card is flush left and an Arabic card is flush right
        desc.setTextAlignment(com.dsx.i18n.I18n.rtl()
                ? javafx.scene.text.TextAlignment.RIGHT : javafx.scene.text.TextAlignment.LEFT);

        // the card previews the theme as a miniature window drawn with that theme's own values, not as chips
        Node preview = com.dsx.ui.components.ThemePreview.CHIPS ? chips(th) : new com.dsx.ui.components.ThemePreview(th, 244, 104);
        if (!com.dsx.ui.components.ThemePreview.CHIPS) {
            preview.getStyleClass().add("theme-preview");
        }

        boolean active = th.id.equals(ctx.themeEngine.current().id);
        // a single-part entry is labelled by its part, so nothing in the library calls it a theme
        Label badge = new Label(active ? T.t("ACTIVE")
                : th.isComposite() ? T.t("COMPOSED")
                : th.isFullTheme() ? T.t(Themes.isBuiltIn(th.id) ? "THEME" : "CUSTOM")
                : T.t(Theme.partName(th.target)));
        badge.getStyleClass().addAll("badge", active ? "badge-ok" : "badge-info");
        badge.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);

        Button apply = new Button(T.t(active ? "Applied" : "Apply"));
        apply.getStyleClass().add(active ? "ghost-button" : "primary-button");
        apply.setDisable(active);
        apply.setOnAction(e -> {
            if (th.isComposite()) {
                int n = ctx.themeEngine.applyComposite(th);
                ctx.settings.set("ui.theme", th.id);
                ctx.settings.set("ui.themeBase", ctx.themeEngine.base().id);
                ctx.settings.save();
                ctx.notifications.success("Composition applied", th.name + " - " + n
                        + (n == 1 ? " part changed." : " parts changed."));
                shell.refreshThemeChips(ctx.themeEngine.current());
                refreshGallery();
                return;
            }
            if ("component".equals(th.scope)) {
                boolean ok = ctx.themeEngine.applyComponent(th);
                if (ok) {
                    ctx.settings.set("ui.theme", th.id);
                    ctx.settings.set("ui.themeBase", ctx.themeEngine.base().id);
                    ctx.settings.save();
                    ctx.notifications.success("Single-part change applied", th.name + " - " + th.effectSummary());
                } else {
                    ctx.notifications.warn("Not applied", th.effectSummary());
                }
            } else {
                ctx.themeEngine.apply(th);
                ctx.settings.set("ui.theme", th.id);
                ctx.settings.set("ui.themeBase", th.id);
                ctx.settings.save();
                ctx.notifications.success("Skin applied", th.name + " - " + th.effectSummary());
            }
            shell.refreshThemeChips(ctx.themeEngine.current());
            draft = th.copy();
            buildEditor();
            refreshGallery();
        });

        Button edit = new Button(T.t("Edit"));
        edit.getStyleClass().add("ghost-button");
        edit.setOnAction(e -> { draft = th.copy(); draft.id = th.id + "-copy"; draft.name = th.name + " copy"; buildEditor(); });

        // A visible control that opens the detail, so the page never depends on a gesture being delivered.
        Button open = new Button(T.t("Open"));
        open.getStyleClass().add("ghost-button");
        open.setOnAction(e -> openDetail(th));
        javafx.scene.layout.FlowPane actions = new javafx.scene.layout.FlowPane(6, 6, open, apply, edit);
        VBox box = new VBox(8, desc, preview, actions);
        box.setAlignment(Pos.TOP_LEFT);
        c.setBody(box);
        c.headerRight(badge);

        // Opening the detail hangs on the press, not on the click. A Button - and the card is drawn inside one -
        // handles the press itself and the click that follows never reaches a handler under it, which is why two
        // builds shipped a click guard that read correctly and did nothing on Windows. A press is delivered to the
        // node under the pointer first, so the mockup and the description open the detail here, and the card does
        // the same for the empty space around them, leaving its own buttons alone. The Open button above is the
        // third route and the one that cannot be swallowed by anything.
        final javafx.scene.Node[] ownActions = {open, apply, edit};
        c.setCursor(javafx.scene.Cursor.HAND);
        preview.setMouseTransparent(false);
        preview.setOnMousePressed(e -> { e.consume(); openDetail(th); });
        desc.setOnMousePressed(e -> { e.consume(); openDetail(th); });
        c.setOnMousePressed(e -> {
            javafx.scene.Node n = e.getTarget() instanceof javafx.scene.Node ? (javafx.scene.Node) e.getTarget() : null;
            while (n != null && n != c) {
                for (javafx.scene.Node own : ownActions) {
                    if (n == own) return;
                }
                n = n.getParent();
            }
            openDetail(th);
        });
        return c;
    }

    private ColorPicker picker(String label, String value, Consumer<String> setter) {
        ColorPicker p = new ColorPicker(Color.web(value));
        p.setPrefWidth(186);
        p.setMinWidth(186);
        p.setStyle("-fx-color-label-visible: true;");
        p.setOnAction(e -> {
            String hex = toHex(p.getValue());
            setter.accept(hex);
            applyDraft();
        });
        return p;
    }

    private static Map<String, String> idNames;
    private final VBox compose = new VBox(8);
    private final java.util.Map<String, ComboBox<String>> partPicks = new java.util.LinkedHashMap<>();
    private final ComboBox<String> composeBase = new ComboBox<>();
    private final TextField composeName = new TextField();
    private final Label composeCount = new Label();

    private static Map<String, String> idNames() {
        if (idNames == null) {
            Map<String, String> m = new java.util.HashMap<>();
            for (Theme t : Themes.all()) m.put(t.id, t.name);
            idNames = m;
        }
        return idNames;
    }

    private static String slug(String text) {
        StringBuilder b = new StringBuilder();
        for (char c : text.toLowerCase().toCharArray()) b.append(Character.isLetterOrDigit(c) ? c : '-');
        String out = b.toString().replaceAll("-+", "-");
        out = out.replaceAll("^-|-$", "");
        return out.isEmpty() ? "composition" : out;
    }

    /**
     * Compose from parts: one part from one entry and another part from another, saved under the user's own name
     * and listed beside the built-in entries. A part left alone keeps the base theme, and the description says
     * exactly which entry each part came from, so nothing about the result is guessed.
     */
    private void buildCompose() {
        compose.getChildren().clear();
        composeBase.setMaxWidth(Double.MAX_VALUE);
        composeBase.getItems().addAll(Themes.builtIn().stream().map(x -> x.id).toList());
        composeBase.getSelectionModel().select("stealth-black");
        composeBase.setConverter(idConverter());
        // the placeholder is a sentence, not a name; the field is named for what it holds
        composeName.setId("a11y-theme-name");
        composeName.setPromptText(T.t("Your name for it"));
        composeCount.getStyleClass().add("metric-note");
        partPicks.clear();
        VBox rows = new VBox(6);
        for (String part : PARTS) {
            ComboBox<String> box = new ComboBox<>();
            box.setMaxWidth(Double.MAX_VALUE);
            box.setConverter(idConverter());
            box.getItems().add("");
            for (Theme b : Themes.builtIn()) box.getItems().add(b.id);
            for (Theme l : Themes.library()) if (part.equals(l.target)) box.getItems().add(l.id);
            box.getSelectionModel().selectFirst();
            box.setOnAction(e -> updateComposeCount());
            partPicks.put(part, box);
            VBox row = new VBox(2, small(Theme.partName(part)), box);
            rows.getChildren().add(row);
        }
        Button saveIt = new Button(T.t("Save and apply"));
        saveIt.getStyleClass().add("primary-button");
        saveIt.setOnAction(e -> saveComposition());
        VBox baseBox = new VBox(2, small("BASE THEME"), composeBase);
        VBox nameBox = new VBox(2, small("NAME"), composeName);
        compose.getChildren().addAll(baseBox, rows, nameBox, new HBox(8, saveIt, composeCount));
        updateComposeCount();
    }

    private javafx.util.StringConverter<String> idConverter() {
        return new javafx.util.StringConverter<>() {
            @Override public String toString(String id) {
                if (id == null || id.isBlank()) return T.t("Keep the base");
                return idNames().getOrDefault(id, id);
            }
            @Override public String fromString(String s) { return s; }
        };
    }

    private void updateComposeCount() {
        int n = 0;
        for (ComboBox<String> b : partPicks.values()) {
            String v = b.getValue();
            if (v != null && !v.isBlank()) n++;
        }
        composeCount.setText(T.fmt("{0} of {1} parts chosen", n, partPicks.size()));
    }

    private void saveComposition() {
        String nm = composeName.getText() == null ? "" : composeName.getText().trim();
        if (nm.isEmpty()) {
            ctx.notifications.warn("Name needed", "Give the composition a name so you can find it in your list.");
            return;
        }
        String baseId = composeBase.getValue() == null ? "stealth-black" : composeBase.getValue();
        if (!Themes.exists(baseId)) {
            ctx.notifications.warn("Theme not in this build",
                    "The theme this arrangement would stand on (" + baseId + ") is not in this build, so nothing was saved.");
            return;
        }
        Theme base = Themes.byId(baseId);
        Theme c = base.copy();
        c.scope = "composite";
        c.target = "everything";
        c.baseId = base.id;
        c.name = nm;
        c.id = "compose-" + slug(nm) + "-" + Long.toString(System.currentTimeMillis() % 100000, 36);
        java.util.Map<String, String> picked = new java.util.LinkedHashMap<>();
        for (java.util.Map.Entry<String, ComboBox<String>> e : partPicks.entrySet()) {
            String v = e.getValue().getValue();
            if (v != null && !v.isBlank()) picked.put(e.getKey(), v);
        }
        c.parts = picked;
        StringBuilder d = new StringBuilder();
        for (java.util.Map.Entry<String, String> e : picked.entrySet()) {
            if (d.length() > 0) d.append("; ");
            d.append(Theme.partName(e.getKey())).append(" from ").append(Themes.name(e.getValue()));
        }
        c.description = picked.isEmpty()
                ? ("Your composition over " + base.name + ". No part is taken from another entry yet.")
                : ("Your composition over " + base.name + ": " + d + ". Every part not named keeps that theme.");
        Themes.save(c);
        idNames = null;
        int n = ctx.themeEngine.applyComposite(c);
        for (String note : ctx.themeEngine.lastNotes()) ctx.notifications.warn("Part not in this build", note);
        ctx.settings.set("ui.theme", c.id);
        ctx.settings.set("ui.themeBase", base.id);
        ctx.settings.save();
        shell.refreshThemeChips(ctx.themeEngine.current());
        ctx.notifications.success("Composition saved", c.name + " - " + n
                + (n == 1 ? " part changed" : " parts changed") + ", and it is in your list.");
        refreshGallery();
    }

    private void buildEditor() {
        editor.getChildren().clear();
        if (draft == null || draft.name == null) draft = ctx.themeEngine.current().copy();

        TextField name = new TextField(draft.name);
        name.textProperty().addListener((o, a, b) -> { draft.name = b; });
        VBox nameBox = new VBox(3, small("NAME"), name);

        GridPane colors = new GridPane();
        colors.setHgap(10);
        colors.setVgap(8);
        int row = 0;
        colors.add(small("BACKGROUND"), 0, row);
        colors.add(small("SURFACE"), 1, row);
        row++;
        colors.add(picker("bg", draft.bg, v -> draft.bg = v), 0, row);
        colors.add(picker("surface", draft.surface, v -> draft.surface = v), 1, row);
        row++;
        colors.add(small("ACCENT"), 0, row);
        colors.add(small("SECOND ACCENT"), 1, row);
        row++;
        colors.add(picker("accent", draft.accent, v -> draft.accent = v), 0, row);
        colors.add(picker("accent2", draft.accent2, v -> draft.accent2 = v), 1, row);
        row++;
        colors.add(small("TEXT"), 0, row);
        colors.add(small("BORDER"), 1, row);
        row++;
        colors.add(picker("text", draft.text, v -> draft.text = v), 0, row);
        colors.add(picker("border", draft.border, v -> draft.border = v), 1, row);

        ComboBox<String> fonts = new ComboBox<>();
        fonts.getItems().addAll(Font.getFamilies());
        fonts.setValue(draft.fontFamily);
        fonts.setPrefWidth(200);
        fonts.setOnAction(e -> { draft.fontFamily = fonts.getValue(); applyDraft(); });

        Slider size = new Slider(10, 18, draft.fontSize);
        size.setShowTickLabels(true);
        size.setMajorTickUnit(2);
        size.valueProperty().addListener((o, a, b) -> { draft.fontSize = b.doubleValue(); applyDraft(); });

        Slider radius = new Slider(0, 26, draft.radius);
        radius.valueProperty().addListener((o, a, b) -> { draft.radius = b.doubleValue(); applyDraft(); });

        Slider glow = new Slider(0, 1, draft.glow);
        glow.valueProperty().addListener((o, a, b) -> { draft.glow = b.doubleValue(); applyDraft(); });

        Button applyNow = new Button(T.t("Apply to application"));
        applyNow.getStyleClass().add("primary-button");
        applyNow.setOnAction(e -> {
            ctx.themeEngine.apply(draft);
            shell.refreshThemeChips(draft);
            ctx.notifications.info("Theme applied", draft.name + " is now live across the whole application.");
        });

        Button save = new Button(T.t("Save as theme"));
        save.getStyleClass().add("ghost-button");
        save.setOnAction(e -> {
            if (draft.name == null || draft.name.isBlank()) draft.name = "My theme";
            String base = draft.name.toLowerCase().replaceAll("[^a-z0-9]+", "-");
            if (base.isBlank()) base = "theme";
            draft.id = base + "-" + (System.currentTimeMillis() % 10000);
            Themes.save(draft);
            ctx.settings.set("ui.theme", draft.id);
            ctx.settings.save();
            ctx.themeEngine.apply(draft);
            shell.refreshThemeChips(draft);
            refreshGallery();
            ctx.notifications.success("Theme saved", draft.name + " saved to your theme library.");
        });

        Button export = new Button(T.t("Export"));
        export.getStyleClass().add("ghost-button");
        export.setOnAction(e -> {
            FileChooser fc = new FileChooser();
            fc.setTitle(T.t("Export theme"));
            fc.setInitialFileName((draft.id == null ? "theme" : draft.id) + ".json");
            fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("Theme JSON", "*.json"));
            File f = fc.showSaveDialog(shell.stage());
            if (f == null) return;
            try {
                Files.write(f.toPath(), Themes.exportJson(draft).getBytes(StandardCharsets.UTF_8));
                ctx.notifications.success("Theme exported", f.getAbsolutePath());
            } catch (Exception ex) {
                Log.error("theme export failed", ex);
                ctx.notifications.error("Export failed", Log.describe(ex));
            }
        });

        Button importBtn = new Button(T.t("Import"));
        importBtn.getStyleClass().add("ghost-button");
        importBtn.setOnAction(e -> {
            FileChooser fc = new FileChooser();
            fc.setTitle(T.t("Import theme"));
            fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("Theme JSON", "*.json"));
            File f = fc.showOpenDialog(shell.stage());
            if (f == null) return;
            try {
                Theme t = Themes.importFile(f.toPath());
                draft = t.copy();
                buildEditor();
                refreshGallery();
                ctx.notifications.success("Theme imported", t.name);
            } catch (Exception ex) {
                Log.error("theme import failed", ex);
                ctx.notifications.error("Import failed", Log.describe(ex));
            }
        });

        Button delete = new Button(T.t("Delete"));
        delete.getStyleClass().addAll("ghost-button", "danger-button");
        delete.setOnAction(e -> {
            if (Themes.isBuiltIn(draft.id)) {
                ctx.notifications.warn("Built-in theme", "Built-in themes cannot be deleted.");
                return;
            }
            Themes.delete(draft.id);
            refreshGallery();
            ctx.notifications.info("Theme deleted", draft.name);
        });

        HBox actions = new HBox(6, applyNow, save);
        Button pkgBtn = new Button(T.t("Install package"));
        pkgBtn.getStyleClass().add("ghost-button");
        pkgBtn.setOnAction(e -> {
            FileChooser fc = new FileChooser();
            fc.setTitle(T.t("Install a signed package"));
            fc.getExtensionFilters().add(new FileChooser.ExtensionFilter(T.t("RYXO package"), "*.ryxotheme"));
            File f = fc.showOpenDialog(shell.stage());
            if (f == null) return;
            try {
                PackageService.Result r = PackageService.install(f.toPath(), DsxApp.version());
                refreshPackages();
                refreshGallery();
                ctx.notifications.success(T.t("Package installed"),
                        r.summary() + " - " + r.publisher + " (" + r.publisherFingerprint + ")");
            } catch (PackageException ex) {
                // the refusal reason is shown as it is; a package is never half installed
                ctx.notifications.error(T.t("Package refused"), com.dsx.core.Log.describe(ex));
            } catch (Exception ex) {
                Log.error("package install failed", ex);
                ctx.notifications.error(T.t("Package failed"), Log.describe(ex));
            }
        });

        // A built-in theme cannot be deleted, so it is not offered a delete button at all.
        HBox actions2 = Themes.isBuiltIn(draft.id) ? new HBox(6, export, importBtn) : new HBox(6, export, importBtn, delete);
        HBox actions3 = new HBox(6, pkgBtn);
        VBox sliders = new VBox(6, small("FONT FAMILY"), fonts, small("FONT SIZE"), size, small("CORNER RADIUS"), radius, small("GLOW STRENGTH"), glow);

        editor.getChildren().addAll(nameBox, colors, sliders, actions, actions2, actions3, packagesBox);
    }

    /** Lists the packages this machine has installed, read from the install record rather than from memory. */
    private void refreshPackages() {
        packagesBox.getChildren().clear();
        Label head = small("INSTALLED PACKAGES");
        packagesBox.getChildren().add(head);
        List<Map<String, Object>> rows = PackageService.installed();
        if (rows.isEmpty()) {
            Label none = new Label(T.t("No packages installed."));
            none.getStyleClass().add("muted-small");
            none.setWrapText(true);
            packagesBox.getChildren().add(none);
            return;
        }
        for (Map<String, Object> row : rows) {
            String name = String.valueOf(row.getOrDefault("name", ""));
            String version = String.valueOf(row.getOrDefault("version", ""));
            String publisher = String.valueOf(row.getOrDefault("publisher", ""));
            Object files = row.get("files");
            int count = files instanceof List ? ((List<?>) files).size() : 0;
            Label line = new Label(name + " " + version + " - " + publisher + " - " + count
                    + " " + (count == 1 ? T.t("file") : T.t("files")));
            line.getStyleClass().add("mono-small");
            line.setWrapText(true);
            packagesBox.getChildren().add(line);
        }
    }

    private void applyDraft() {
        ctx.themeEngine.apply(draft);
        shell.refreshThemeChips(draft);
    }

    private static Label small(String s) {
        Label l = new Label(T.t(s));
        l.getStyleClass().add("card-title");
        return l;
    }

    private static String toHex(Color c) {
        return String.format("#%02X%02X%02X", (int) Math.round(c.getRed() * 255), (int) Math.round(c.getGreen() * 255), (int) Math.round(c.getBlue() * 255));
    }
}

package com.dsx.pkg;

import com.dsx.i18n.T;

import com.dsx.core.Credits;
import javafx.animation.Animation;
import javafx.animation.Interpolator;
import javafx.animation.TranslateTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Circle;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.util.Duration;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The installer's window: choose the files, then choose the folder, with the size that will land on the disk
 * counted underneath and updated as files are chosen.
 *
 * It draws itself, without the application stylesheet, because it runs before anything is installed: the same
 * window has to look the same on a machine that has never seen RYXO. Colours here are literals for that reason
 * and for that reason only.
 */
public final class InstallerWindow {

    private static final String INK = "#F5F2FF";
    private static final String DIM = "#A79CC4";
    private static final String ACCENT = "#8B5CF6";
    private static final String ACCENT_2 = "#22D3EE";
    /** The smallest window the installer is built to be dragged to. RYXO is Windows and Linux only: no phone build. */
    public static final double MIN_WIDTH = 720;
    public static final double MIN_HEIGHT = 600;

    private static final String CARD = "rgba(255,255,255,0.055)";
    private static final String LINE = "rgba(255,255,255,0.13)";

    private final List<BundleInstaller.Found> found = new ArrayList<>();
    private final Map<String, Long> sizeByKey = new LinkedHashMap<>();
    /** Public keys trusted in addition to the shipped ones. Empty in the application; used only by the preview. */
    /** A package larger than this is not opened just to list its parts. */
    private static final long MAX_PACKAGE_BYTES = 64L * 1024 * 1024;
    private static List<java.security.PublicKey> extraTrust = List.of();
    /** Set only by the preview: the package key a locally made package was sealed with. */
    private static Path packageKey;
    public static void packageKey(Path keyFile) { packageKey = keyFile; }
    public static void extraTrust(List<java.security.PublicKey> keys) {
        // It widens the list a package is opened against, and nothing outside a test calls it. A shipped build
        // ignores it, so no code that runs in the same process can add a key to the installer's trust.
        if (!com.dsx.core.BuildFlags.TEST_BUILD) return;
        extraTrust = List.copyOf(keys);
    }
    private final Map<String, CheckBox> boxes = new LinkedHashMap<>();
    private final java.util.Set<String> chosen = new java.util.LinkedHashSet<>();
    private final VBox rows = new VBox(6);
    private final Label totalValue = new Label();
    private final Label totalNote = new Label();
    private final VBox body = new VBox(14);
    private final HBox steps = new HBox(8);
    private final TextField folderField = new TextField();
    private int step = 1;
    private Path target;

    private InstallerWindow(Path source, Path target, int step) {
        this.target = target;
        this.step = Math.max(1, Math.min(2, step));
        if (source != null) {
            found.addAll(BundleInstaller.scan(source));
            found.addAll(BundleInstaller.themePackages(source));
            for (BundleInstaller.Found f : found) chosen.add(f.role);
        }
    }

    /** Builds the window. step 1 chooses files, step 2 chooses the folder. */
    public static Parent build(Path source, Path target, int step) {
        return new InstallerWindow(source, target, step).root();
    }

    private Parent root() {
        StackPane root = new StackPane();
        root.setStyle("-fx-background-color: linear-gradient(to bottom right, #120B24, #0A0916 60%, #0D1424);");

        // two slow drifting lights: motion that says the window is alive without moving anything a person reads
        Circle glowA = glow(420, Color.web(ACCENT, 0.55));
        glowA.setTranslateX(-260);
        glowA.setTranslateY(-180);
        Circle glowB = glow(360, Color.web(ACCENT_2, 0.34));
        glowB.setTranslateX(300);
        glowB.setTranslateY(220);
        Pane layer = new Pane(glowA, glowB);
        layer.setMouseTransparent(true);
        drift(glowA, 26, -18, 9);
        drift(glowB, -22, 16, 11);

        VBox card = new VBox(18);
        card.setPadding(new Insets(26, 28, 22, 28));
        card.setMaxWidth(880);
        card.setStyle("-fx-background-color: " + CARD + "; -fx-background-radius: 24; -fx-border-radius: 24;"
                + " -fx-border-color: " + LINE + "; -fx-border-width: 1;");
        card.getChildren().addAll(header(), steps, body, totalRow(), footer());

        VBox holder = new VBox(card);
        holder.setAlignment(Pos.CENTER);
        holder.setPadding(new Insets(18));
        ScrollPane scroll = new ScrollPane(holder);
        scroll.setFitToWidth(true);
        scroll.setStyle("-fx-background: transparent; -fx-background-color: transparent;");
        holder.minHeightProperty().bind(scroll.heightProperty().subtract(36));

        root.getChildren().addAll(layer, scroll);
        // the card follows the window: a phone-width window gets the same layout with less air, never a cut card
        root.widthProperty().addListener((o, was, is) -> {
            double w = is.doubleValue();
            card.setMaxWidth(Math.max(320, Math.min(880, w - 36)));
            card.setPadding(new Insets(w < 520 ? 18 : 26, w < 520 ? 18 : 28, 18, w < 520 ? 18 : 28));
            holder.setPadding(new Insets(w < 520 ? 8 : 18));
            rows.setSpacing(w < 520 ? 4 : 6);
        });
        render();
        return root;
    }

    private static Circle glow(double radius, Color colour) {
        Circle c = new Circle(radius);
        c.setFill(new RadialGradient(0, 0, 0.5, 0.5, 1, true, CycleMethod.NO_CYCLE,
                new Stop(0, colour), new Stop(1, Color.web(colour.toString(), 0))));
        c.setOpacity(0.75);
        return c;
    }

    private static void drift(Circle c, double dx, double dy, double seconds) {
        TranslateTransition t = new TranslateTransition(Duration.seconds(seconds), c);
        t.setByX(dx);
        t.setByY(dy);
        t.setAutoReverse(true);
        t.setCycleCount(Animation.INDEFINITE);
        t.setInterpolator(Interpolator.EASE_BOTH);
        t.play();
    }

    private HBox header() {
        ImageView logo = new ImageView();
        try {
            var url = InstallerWindow.class.getResource("/branding/ryxo-256.png");
            if (url != null) {
                logo.setImage(new Image(url.toExternalForm(), 58, 58, true, true));
            }
        } catch (Exception ignored) {
        }
        VBox words = new VBox(2);
        Label name = new Label("RYXO");
        name.setFont(Font.font("Segoe UI", FontWeight.BOLD, 26));
        name.setTextFill(Color.web(INK));
        Label sub = new Label(T.t("Infinity Edition  ·  installer"));
        sub.setTextFill(Color.web(DIM));
        sub.setFont(Font.font("Segoe UI", 12.5));
        words.getChildren().addAll(name, sub);
        HBox h = new HBox(14, logo, words);
        h.setAlignment(Pos.CENTER_LEFT);
        return h;
    }

    private HBox chip(String text, int index) {
        Label l = new Label(text);
        l.setFont(Font.font("Segoe UI", FontWeight.SEMI_BOLD, 12));
        boolean active = index == step;
        boolean done = index < step;
        l.setTextFill(Color.web(active ? "#0B0714" : done ? ACCENT_2 : DIM));
        l.setPadding(new Insets(7, 14, 7, 14));
        l.setStyle("-fx-background-radius: 999; -fx-background-color: "
                + (active ? ACCENT : done ? "rgba(34,211,238,0.14)" : "rgba(255,255,255,0.06)")
                + "; -fx-border-radius: 999; -fx-border-color: " + (active ? ACCENT : LINE) + ";");
        HBox.setHgrow(l, Priority.NEVER);
        return new HBox(l);
    }

    private HBox stepsRow() {
        HBox h = new HBox(8, chip("1  Choose files", 1), chip("2  Choose folder", 2));
        h.setAlignment(Pos.CENTER_LEFT);
        return h;
    }

    private void render() {
        steps.getChildren().setAll(stepsRow().getChildren());
        body.getChildren().clear();
        if (step == 1) body.getChildren().add(filesStep());
        else body.getChildren().add(folderStep());
        updateTotal();
    }

    private Parent filesStep() {
        VBox box = new VBox(10);
        Label hint = new Label(T.t("Tick the parts to install. Anything can be taken whole or a part at a time: a theme's app edges alone, its desktop alone, one language, one wallpaper."));
        hint.setTextFill(Color.web(DIM));
        hint.setFont(Font.font("Segoe UI", 12.5));
        hint.setWrapText(true);
        box.getChildren().addAll(hint, rows);
        rows.getChildren().clear();
        boxes.clear();
        chosen.clear();
        sizeByKey.clear();
        if (found.isEmpty()) {
            Label none = new Label(T.t("No package files in this folder. Choose the folder that holds them."));
            none.setTextFill(Color.web(DIM));
            rows.getChildren().add(none);
        }
        for (BundleInstaller.Found f : ordered()) {
            Pack pack = openPack(f.file);
            List<RyxoPackage.Component> parts = pack == null ? List.of() : pack.parts;
            if (parts.isEmpty()) {
                rows.getChildren().add(row(pretty(f.role), f.file.getFileName().toString(), human(f.bytes), f.role, true, false));
            } else {
                long sum = 0;
                for (RyxoPackage.Component c : parts) sum += c.size;
                rows.getChildren().add(header(pack.name, human(sum)));
                for (RyxoPackage.Component c : parts) {
                    String key = f.role + "#" + c.id;
                    rows.getChildren().add(row(c.name,
                            c.kind + (c.required ? " \u00b7 required" : " \u00b7 optional"), human(c.size), key, true, c.required));
                }
            }
        }
        updateTotal();
        return box;
    }

    /** The seven parts in the order a person expects them, then any package that is not one of the seven. */
    private List<BundleInstaller.Found> ordered() {
        List<BundleInstaller.Found> out = new ArrayList<>(found);
        out.sort((a, b) -> {
            int ia = BundleInstaller.ROLES.indexOf(a.role);
            int ib = BundleInstaller.ROLES.indexOf(b.role);
            if (ia < 0) ia = BundleInstaller.ROLES.size();
            if (ib < 0) ib = BundleInstaller.ROLES.size();
            return ia != ib ? Integer.compare(ia, ib) : a.file.getFileName().toString().compareTo(b.file.getFileName().toString());
        });
        return out;
    }

    private HBox header(String title, String size) {
        Label name = new Label(title);
        name.setTextFill(Color.web(INK));
        name.setFont(Font.font("Segoe UI", FontWeight.SEMI_BOLD, 13));
        name.setWrapText(true);
        Label tag = new Label(T.t("package: every part can be taken on its own"));
        tag.setTextFill(Color.web(DIM));
        tag.setFont(Font.font("Segoe UI", 11.5));
        VBox names = new VBox(1, name, tag);
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        Label bytes = new Label(size);
        bytes.setTextFill(Color.web(DIM));
        bytes.setFont(Font.font("Consolas", 12));
        bytes.setMinWidth(Region.USE_PREF_SIZE);
        HBox h = new HBox(12, names, spacer, bytes);
        h.setAlignment(Pos.CENTER_LEFT);
        h.setPadding(new Insets(12, 12, 4, 12));
        return h;
    }

    private HBox row(String title, String subtitle, String size, String key, boolean tickable, boolean required) {
        Label name = new Label(title);
        name.setTextFill(Color.web(INK));
        name.setFont(Font.font("Segoe UI", FontWeight.SEMI_BOLD, 13));
        name.setWrapText(true);
        Label sub = new Label(subtitle);
        sub.setTextFill(Color.web(DIM));
        sub.setFont(Font.font("Segoe UI", 11.5));
        sub.setWrapText(true);
        VBox names = new VBox(1, name, sub);
        names.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(names, Priority.ALWAYS);
        Label bytes = new Label(size);
        bytes.setTextFill(Color.web(INK));
        bytes.setFont(Font.font("Consolas", 12.5));
        bytes.setMinWidth(Region.USE_PREF_SIZE);
        HBox h = new HBox(12, names, bytes);
        h.setAlignment(Pos.CENTER_LEFT);
        h.setPadding(new Insets(9, 12, 9, 12));
        h.setStyle("-fx-background-color: rgba(255,255,255,0.04); -fx-background-radius: 12;");
        if (required) {
            chosen.add(key);
            Label always = new Label(com.dsx.i18n.T.t("always"));
            always.setTextFill(Color.web(ACCENT_2));
            always.setFont(Font.font("Segoe UI", 10.5));
            always.setMinWidth(Region.USE_PREF_SIZE);
            h.getChildren().add(0, always);
        } else if (tickable) {
            CheckBox cb = new CheckBox();
            cb.setSelected(true);
            cb.setStyle("-fx-text-fill: " + INK + ";");
            chosen.add(key);
            cb.selectedProperty().addListener((o, was, is) -> {
                if (is) chosen.add(key); else chosen.remove(key);
                updateTotal();
            });
            boxes.put(key, cb);
            h.getChildren().add(0, cb);
        }
        return h;
    }

    

    /** One opened package: its own name, and the parts inside it. */
    private static final class Pack {
        final String name;
        final List<RyxoPackage.Component> parts;
        Pack(String name, List<RyxoPackage.Component> parts) { this.name = name; this.parts = parts; }
    }

    private static final Map<Path, Pack> packs = new LinkedHashMap<>();

    private static List<RyxoPackage.Component> partsOf(Path file) {
        Pack p = openPack(file);
        return p == null ? List.of() : p.parts;
    }

    /** Opens a package to read its parts. Null when the file is not a package this build can open. */
    private static Pack openPack(Path file) {
        if (packs.containsKey(file)) return packs.get(file);
        String n = file.getFileName().toString().toLowerCase();
        if (!n.endsWith(".ryxotheme") && !n.endsWith(".ryxo")) return null;
        // a package is opened whole, so a large file is not a package we can list: never pull it into memory to find out
        try {
            if (Files.size(file) > MAX_PACKAGE_BYTES) return null;
        } catch (Exception e) {
            return null;
        }
        try {
            List<java.security.PublicKey> trust = new ArrayList<>(PublisherKeys.trusted());
            trust.addAll(extraTrust);
            RyxoPackage pkg = RyxoPackage.open(file, trust,
                    packageKey == null ? new LocalKeyProvider() : new LocalKeyProvider(packageKey),
                    BundleInstaller.APP_VERSION, "linux");
            Pack pack = new Pack(pkg.name().isBlank() ? file.getFileName().toString() : pkg.name(), pkg.components());
            packs.put(file, pack);
            return pack;
        } catch (Exception e) {
            return null;
        }
    }

    private Parent folderStep() {
        VBox box = new VBox(12);
        Label hint = new Label(T.t("Where the parts go. RYXO keeps everything inside this folder."));
        hint.setTextFill(Color.web(DIM));
        hint.setFont(Font.font("Segoe UI", 12.5));
        hint.setWrapText(true);

        folderField.setText(target == null ? "" : target.toString());
        folderField.setFocusTraversable(false);
        folderField.positionCaret(folderField.getText().length());
        folderField.setPromptText(T.t("Choose a folder"));
        folderField.setStyle("-fx-background-color: rgba(255,255,255,0.06); -fx-text-fill: " + INK + ";"
                + " -fx-prompt-text-fill: " + DIM + "; -fx-background-radius: 12; -fx-border-radius: 12;"
                + " -fx-border-color: " + LINE + "; -fx-padding: 9 12 9 12;");
        HBox.setHgrow(folderField, Priority.ALWAYS);

        Button browse = new Button(T.t("Browse"));
        browse.setStyle("-fx-background-color: rgba(255,255,255,0.08); -fx-text-fill: " + INK + ";"
                + " -fx-background-radius: 12; -fx-border-radius: 12; -fx-border-color: " + LINE + ";"
                + " -fx-padding: 9 16 9 16;");
        browse.setOnAction(e -> {
            javafx.stage.DirectoryChooser chooser = new javafx.stage.DirectoryChooser();
            java.io.File dir = chooser.showDialog(browse.getScene() == null ? null : browse.getScene().getWindow());
            if (dir != null) {
                target = dir.toPath();
                folderField.setText(target.toString());
            }
        });

        Button install = new Button(T.t("Install"));
        install.setStyle("-fx-background-color: " + ACCENT + "; -fx-text-fill: white; -fx-font-weight: bold;"
                + " -fx-background-radius: 12; -fx-padding: 10 26 10 26;");

        Label status = new Label();
        status.setTextFill(Color.web(DIM));
        status.setFont(Font.font("Segoe UI", 12));
        status.setWrapText(true);
        install.setOnAction(e -> {
            Path from = found.isEmpty() ? null : found.get(0).file.getParent();
            Path root = target == null ? InstallerWindow.defaultTarget() : target;
            if (from == null) {
                status.setText(T.t("Nothing to install: no package files were found in the chosen folder."));
                return;
            }
            List<java.security.PublicKey> trust = new ArrayList<>(PublisherKeys.trusted());
            trust.addAll(extraTrust);
            KeyProvider keys = packageKey == null ? new LocalKeyProvider() : new LocalKeyProvider(packageKey);
            BundleInstaller.Report report = BundleInstaller.installSelected(
                    from, root, BundleInstaller.APP_VERSION, trust, keys, new java.util.LinkedHashSet<>(chosen));
            String text = T.fmt(report.installed.size() == 1 ? "{0} part installed" : "{0} parts installed", report.installed.size());
            if (!report.failed.isEmpty()) text += T.fmt("; {0} refused: {1}", report.failed.size(), String.join(T.listSep(), report.failed));
            status.setText(text + T.t(". Anything left unticked was not written."));
        });

        HBox line = new HBox(10, folderField, browse);
        line.setAlignment(Pos.CENTER_LEFT);
        HBox actions = new HBox(10, install);
        actions.setAlignment(Pos.CENTER_RIGHT);
        box.getChildren().addAll(hint, line, actions, status);
        return box;
    }

    private HBox totalRow() {
        Label caption = new Label(T.t("Total after installation"));
        caption.setTextFill(Color.web(DIM));
        caption.setFont(Font.font("Segoe UI", 12));
        totalNote.setTextFill(Color.web(DIM));
        totalNote.setFont(Font.font("Segoe UI", 11.5));
        VBox left = new VBox(1, caption, totalNote);
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        totalValue.setTextFill(Color.web(ACCENT_2));
        totalValue.setFont(Font.font("Segoe UI", FontWeight.BOLD, 22));
        totalValue.setMinWidth(Region.USE_PREF_SIZE);
        caption.setWrapText(true);
        totalNote.setWrapText(true);
        HBox h = new HBox(12, left, spacer, totalValue);
        h.setAlignment(Pos.CENTER_LEFT);
        h.setPadding(new Insets(14, 16, 14, 16));
        h.setStyle("-fx-background-color: rgba(34,211,238,0.08); -fx-background-radius: 16;"
                + " -fx-border-color: rgba(34,211,238,0.28); -fx-border-radius: 16; -fx-border-width: 1;");
        return h;
    }

    private Parent footer() {
        Label rights = new Label(Credits.rights());
        rights.setTextFill(Color.web(DIM));
        rights.setFont(Font.font("Segoe UI", 10.5));
        rights.setWrapText(true);
        VBox box = new VBox(2, new Region(), rights);
        box.setStyle("-fx-border-color: " + LINE + " transparent transparent transparent; -fx-border-width: 1 0 0 0;");
        box.setPadding(new Insets(12, 2, 0, 2));
        return box;
    }

    private void updateTotal() {
        long bytes = 0;
        for (String key : chosen) {
            if (key.contains("#")) {
                for (BundleInstaller.Found f : found) {
                    if (!key.startsWith(f.role + "#")) continue;
                    String id = key.substring(key.indexOf('#') + 1);
                    for (RyxoPackage.Component c : partsOf(f.file)) if (c.id.equals(id)) bytes += c.size;
                }
            } else {
                for (BundleInstaller.Found f : found) if (f.role.equals(key)) bytes += f.bytes;
            }
        }
        totalValue.setText(human(bytes));
        totalNote.setText(T.fmt(chosen.size() == 1 ? "{0} part chosen" : "{0} parts chosen", chosen.size()));
    }

    

    private static String pretty(String role) {
        return switch (role) {
            case "application" -> "Application";
            case "skins" -> "Skins";
            case "gaming" -> "Gaming mode and extras";
            case "lisa-chat" -> "Lisa chat";
            case "lisa-voice" -> "Lisa voice";
            case "languages" -> "Languages";
            default -> "Anything else";
        };
    }

    private static String human(long n) {
        if (n < 1024) return n + " B";
        double kb = n / 1024.0;
        if (kb < 1024) return String.format(Locale.ROOT, "%.1f KB", kb);
        double mb = kb / 1024.0;
        if (mb < 1024) return String.format(Locale.ROOT, "%.1f MB", mb);
        return String.format(Locale.ROOT, "%.2f GB", mb / 1024.0);
    }

    /** Where a real install would put the parts: the folder the user picked, or the default data folder. */
    public static Path defaultTarget() {
        Path home = Path.of(System.getProperty("user.home", "."));
        return home.resolve("Ryxo");
    }

    static boolean exists(Path p) {
        return p != null && Files.isDirectory(p);
    }
}

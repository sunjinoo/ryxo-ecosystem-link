package com.dsx.skins;

import com.dsx.desktop.MediaSession;
import com.dsx.metrics.Snapshot;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.scene.control.Label;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Font;
import javafx.scene.text.TextAlignment;
import javafx.util.Duration;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Draws one text skin on the desktop.
 *
 * <p>The meters are built once, when the skin is loaded, and the timer only writes values into nodes that already
 * exist - and only when the text actually changed. That is deliberate: a desktop skin sits on screen all day, and a
 * skin that rebuilt its nodes every second would keep a core warm on a weak machine for nothing.
 */
public final class SkinView extends Pane {

    private final DesktopSkin skin;
    private final Supplier<Snapshot> snapshots;
    private final Supplier<MediaSession.Now> media;
    private final Map<String, Label> labels = new HashMap<>();
    private final Map<String, Rectangle> bars = new HashMap<>();
    private final Map<String, String> lastText = new HashMap<>();
    private final Map<String, Double> lastFill = new HashMap<>();
    private final List<String> order = new ArrayList<>();
    private Timeline tick;
    private String lastTime = "";
    private final DateTimeFormatter fallbackTime = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT);

    public SkinView(DesktopSkin skin, Supplier<Snapshot> snapshots, Supplier<MediaSession.Now> media) {
        this.skin = skin;
        this.snapshots = snapshots;
        this.media = media;
        setPrefSize(skin.width, skin.height);
        setMinSize(skin.width, skin.height);
        setMaxSize(skin.width, skin.height);
        // A skin may bring its own panel: a colour and a rounded corner, so a glass or a terminal skin looks like one
        // rather than like text floating on the wallpaper.
        if (!skin.background.isBlank()) {
            setStyle("-fx-background-color: " + rgba(skin.background) + "; -fx-background-radius: 14;");
        }
        build();
        start();
    }

    /** Turns "r,g,b,a" - the way a skin file writes a colour - into a JavaFX colour. */
    private static String rgba(String value) {
        String[] parts = value.split(",");
        try {
            int r = Integer.parseInt(parts[0].trim());
            int g = Integer.parseInt(parts[1].trim());
            int b = Integer.parseInt(parts[2].trim());
            double a = parts.length > 3 ? Integer.parseInt(parts[3].trim()) / 255.0 : 1.0;
            return String.format(java.util.Locale.ROOT, "rgba(%d,%d,%d,%.2f)", r, g, b, a);
        } catch (RuntimeException e) {
            return "transparent";
        }
    }

    public DesktopSkin skin() { return skin; }

    private void build() {
        for (DesktopSkin.Meter meter : skin.meters) {
            String type = meter.type;
            if (type.equals("string") || type.equals("text")) {
                Label label = new Label("");
                label.setFont(Font.font(skin.expand(meter.option("fontface", "Segoe UI")),
                        meter.number("fontsize", 12)));
                label.setTextFill(colour(meter.option("fontcolor", "255,255,255,235")));
                label.setWrapText(false);
                label.setTextAlignment(alignment(meter.option("align", "left")));
                label.setAlignment(alignment(meter.option("align", "left")) == TextAlignment.CENTER
                        ? javafx.geometry.Pos.CENTER
                        : alignment(meter.option("align", "left")) == TextAlignment.RIGHT
                            ? javafx.geometry.Pos.CENTER_RIGHT : javafx.geometry.Pos.CENTER_LEFT);
                label.setLayoutX(meter.number("x", 0));
                label.setLayoutY(meter.number("y", 0));
                label.setPrefWidth(meter.number("w", skin.width - meter.number("x", 0)));
                label.setPrefHeight(meter.number("h", 18));
                labels.put(meter.name, label);
                order.add(meter.name);
                getChildren().add(label);
            } else if (type.equals("image")) {
                // A picture the skin draws - a background panel, a frame, a dial. It is loaded once, from the skin's own
                // folder unless the path is absolute, so an imported skin keeps its artwork beside its .ini.
                String path = skin.expand(meter.option("path", ""));
                if (!path.isBlank()) {
                    try {
                        java.io.File f = new java.io.File(path);
                        if (!f.isAbsolute() && skin.file != null && skin.file.getParent() != null) {
                            f = skin.file.getParent().resolve(path).toFile();
                        }
                        javafx.scene.image.Image img = new javafx.scene.image.Image(f.toURI().toString(), false);
                        if (!img.isError()) {
                            javafx.scene.image.ImageView view = new javafx.scene.image.ImageView(img);
                            double w = meter.number("w", img.getWidth());
                            double h = meter.number("h", img.getHeight());
                            if (w > 0 && h > 0) { view.setFitWidth(w); view.setFitHeight(h); }
                            view.setLayoutX(meter.number("x", 0));
                            view.setLayoutY(meter.number("y", 0));
                            getChildren().add(view);
                        }
                    } catch (RuntimeException ignored) {
                        // a picture that cannot be read leaves the rest of the skin drawn rather than failing the skin
                    }
                }
            } else if (type.equals("bar")) {
                double w = meter.number("w", skin.width - meter.number("x", 0));
                double h = meter.number("h", 6);
                Rectangle track = new Rectangle(w, h);
                track.setFill(Color.web("#FFFFFF", 0.16));
                track.setArcWidth(h);
                track.setArcHeight(h);
                track.setLayoutX(meter.number("x", 0));
                track.setLayoutY(meter.number("y", 0));
                Rectangle fill = new Rectangle(0, h);
                fill.setFill(colour(meter.option("barcolor", "96,165,250,255")));
                fill.setArcWidth(h);
                fill.setArcHeight(h);
                fill.setLayoutX(meter.number("x", 0));
                fill.setLayoutY(meter.number("y", 0));
                bars.put(meter.name, fill);
                order.add(meter.name);
                getChildren().addAll(track, fill);
            }
        }
    }

    private void start() {
        tick = new Timeline(new KeyFrame(Duration.millis(Math.max(250, skin.updateMs)), e -> refresh()));
        tick.setCycleCount(Timeline.INDEFINITE);
        tick.play();
        refresh();
    }

    /** Stops the timer. Called when the skin leaves the screen, so an unused skin costs nothing. */
    public void dispose() {
        if (tick != null) tick.stop();
        tick = null;
    }

    /** Reads every measure once and writes only what changed. */
    public void refresh() {
        Snapshot snap = snapshots == null ? null : snapshots.get();
        MediaSession.Now playing = media == null ? null : media.get();
        for (DesktopSkin.Meter meter : skin.meters) {
            DesktopSkin.Measure measure = skin.measureFor(meter);
            String value;
            double fraction;
            if (measure == null) {
                value = skin.expand(meter.option("text", ""));
                fraction = -1;
            } else {
                String format = skin.expand(measure.option("format", meter.option("format", "%1")));
                String raw = read(measure, snap, playing);
                value = meter.type.equals("bar") ? raw : fill(format, raw);
                fraction = number(measure, snap, playing);
            }
            if (meter.type.equals("string") || meter.type.equals("text")) {
                Label label = labels.get(meter.name);
                if (label == null) continue;
                String text = meter.option("text", "%1");
                String shown = text.contains("%1") ? text.replace("%1", value) : value;
                if (!shown.equals(lastText.get(meter.name))) {
                    label.setText(shown);
                    lastText.put(meter.name, shown);
                }
            } else if (meter.type.equals("bar")) {
                Rectangle fill = bars.get(meter.name);
                if (fill == null) continue;
                double w = meter.number("w", skin.width - meter.number("x", 0));
                double target = Math.max(0, Math.min(1, fraction)) * w;
                if (lastFill.get(meter.name) == null || Math.abs(lastFill.get(meter.name) - target) > 0.5) {
                    fill.setWidth(target);
                    lastFill.put(meter.name, target);
                }
            }
        }
    }

    /** The reading a measure asks for, as text. */
    private String read(DesktopSkin.Measure measure, Snapshot snap, MediaSession.Now playing) {
        switch (measure.type) {
            case "time": {
                String pattern = skin.expand(measure.option("format", "%H:%M"));
                String java = pattern.replace("%H", "HH").replace("%M", "mm").replace("%S", "ss")
                        .replace("%d", "dd").replace("%m", "MM").replace("%Y", "yyyy").replace("%A", "EEEE");
                try {
                    return LocalDateTime.now().format(DateTimeFormatter.ofPattern(java, Locale.getDefault()));
                } catch (RuntimeException e) {
                    return LocalDateTime.now().format(fallbackTime);
                }
            }
            case "cpu":
                // cpuLoad is already a percentage of the machine, the same number the dashboard shows, so it is
                // rounded and printed rather than multiplied again: a skin that read "3423%" was this mistake.
                return snap == null || snap.cpuLoad < 0 ? "0" : String.valueOf(Math.round(snap.cpuLoad));
            case "ram": {
                if (snap == null || snap.ramTotal <= 0) return "0";
                double used = 1.0 - ((double) snap.ramAvailable / snap.ramTotal);
                return String.valueOf(Math.round(used * 100));
            }
            case "disk": {
                if (snap == null || snap.diskTotal <= 0) return "0";
                double used = 1.0 - ((double) snap.diskUsable / snap.diskTotal);
                return String.format(Locale.ROOT, "%.0f%% %.1f/%.1f GB", used * 100,
                        (snap.diskTotal - snap.diskUsable) / 1e9, snap.diskTotal / 1e9);
            }
            case "net":
                return snap == null ? "0" : String.format(Locale.ROOT, "%.0f KB/s down", snap.netRxPerSec / 1024);
            case "media": {
                if (playing == null || !playing.available) return "--";
                String field = measure.option("field", "title").toLowerCase(Locale.ROOT);
                return switch (field) {
                    case "artist" -> playing.artist;
                    case "album" -> playing.album;
                    case "player" -> playing.player;
                    default -> playing.title;
                };
            }
            default:
                return "";
        }
    }

    /** The 0..1 value a bar fills to. */
    private double number(DesktopSkin.Measure measure, Snapshot snap, MediaSession.Now playing) {
        switch (measure.type) {
            case "cpu": return snap == null || snap.cpuLoad < 0 ? 0 : Math.min(1.0, snap.cpuLoad / 100.0);
            case "ram":
                return snap == null || snap.ramTotal <= 0 ? 0 : 1.0 - ((double) snap.ramAvailable / snap.ramTotal);
            case "disk":
                return snap == null || snap.diskTotal <= 0 ? 0 : 1.0 - ((double) snap.diskUsable / snap.diskTotal);
            default: return 0;
        }
    }

    private static String fill(String format, String raw) {
        if (format == null || format.isBlank()) return raw;
        return format.contains("%1") ? format.replace("%1", raw) : raw;
    }

    private static Color colour(String value) {
        String[] parts = value.split(",");
        try {
            if (parts.length >= 3) {
                int r = Integer.parseInt(parts[0].trim());
                int g = Integer.parseInt(parts[1].trim());
                int b = Integer.parseInt(parts[2].trim());
                double a = parts.length >= 4 ? Integer.parseInt(parts[3].trim()) / 255.0 : 1.0;
                return Color.rgb(r, g, b, a);
            }
            return Color.web(value.trim());
        } catch (RuntimeException e) {
            return Color.WHITE;
        }
    }

    private static TextAlignment alignment(String value) {
        return switch (value == null ? "left" : value.trim().toLowerCase(Locale.ROOT)) {
            case "center" -> TextAlignment.CENTER;
            case "right" -> TextAlignment.RIGHT;
            default -> TextAlignment.LEFT;
        };
    }
}

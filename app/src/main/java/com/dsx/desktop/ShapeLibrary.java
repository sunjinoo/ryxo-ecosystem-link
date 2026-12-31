package com.dsx.desktop;

import javafx.scene.Node;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Arc;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Line;
import javafx.scene.shape.Polygon;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.Shape;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.Text;

/**
 * The shapes a desktop element can be drawn in, and nothing else: no theme decides anything here, so every shape can be
 * rendered on its own and looked at.
 *
 * <p>The owner's references are the source of the vocabulary - a giant figure on the artwork, dials with ticks and
 * needles, a disc with bars radiating from it, a waveform used as the hero, brackets rather than borders, vertical rails
 * of numerals, segmented rings, an arc of small icons, a calendar grid - and the point of this class is that the set can
 * keep growing: a shape is one method that returns one node, and a new one costs a method and a name.
 */
public final class ShapeLibrary {

    /** The palette a shape is drawn in. Passed in so a shape never reaches for a theme of its own. */
    public record Ink(Color accent, Color accentAlt, Color surface, Color text, boolean light) {
    }

    /** One shape: its name, the size it wants, and the node it draws. */
    public record Piece(String id, String label, double width, double height, Node node) {

        /**
         * The box this shape can hold a reading in, in its own coordinates.
         *
         * <p>One place, not one per shape call site: a disc's rim, a ring's band and a dial's needle all eat into the
         * box the piece occupies, so a reading given the piece's width crosses them. Every shape answers here what
         * room its face actually has, and the caller lays the reading into that box or moves it to a band outside the
         * shape when it does not fit at a readable size.
         */
        public Face face() {
            // A round shape's clear middle is small. A dial's needle, a ring's own arc and a sunburst's bars all run
            // through the box the piece occupies, so a face measured as most of the piece put the reading across the
            // needle: "23% (1 cores)" was drawn straight over a dial's hand. The face is the hole, not the wheel.
            return switch (id) {
                case "tick-dial", "ring-label", "segments", "radar" -> new Face(width * 0.44, height * 0.40);
                case "sunburst-disc" -> new Face(width * 0.40, height * 0.36);
                case "wave-strip" -> new Face(width * 0.90, height * 0.30);
                case "arc-gauge" -> new Face(width * 0.70, height * 0.40);
                default -> new Face(width * 0.82, height * 0.86);
            };
        }

        /**
         * Whether this shape is only a frame for a reading rather than an instrument that shows the reading itself.
         *
         * <p>The difference decides what happens when a reading does not fit the face. An instrument keeps its shape
         * and puts the reading beside it; a plate has nothing of its own to show, so it is not drawn at all rather
         * than left standing empty.
         */
        public boolean plate() {
            return switch (id) {
                case "bevel", "notch", "brackets" -> true;
                default -> false;
            };
        }
    }

    /** The room a shape's face gives a reading, in the shape's own coordinates. */
    public record Face(double width, double height) {
    }

    private ShapeLibrary() {
    }

    /** Every shape this build carries, at the size each one wants. */
    public static java.util.List<Piece> all(Ink ink) {
        java.util.List<Piece> out = new java.util.ArrayList<>();
        out.add(new Piece("bare", "Bare figure on the artwork", 220, 74, bare(ink)));
        out.add(new Piece("type-stack", "Vertical numeral rail", 120, 210, typeStack(ink)));
        out.add(new Piece("tick-dial", "Dial with ticks and a needle", 150, 150, tickDial(ink)));
        out.add(new Piece("arc-gauge", "Arc gauge", 170, 100, arcGauge(ink)));
        out.add(new Piece("segments", "Segmented ring", 150, 150, segments(ink)));
        out.add(new Piece("sunburst-disc", "Disc with radiating bars", 160, 160, sunburst(ink)));
        out.add(new Piece("wave-strip", "Waveform as the hero", 240, 112, waveStrip(ink)));
        out.add(new Piece("brackets", "Bracket corners, no border", 200, 110, brackets(ink)));
        out.add(new Piece("bevel", "Bevelled instrument panel", 220, 104, bevel(ink)));
        out.add(new Piece("notch", "Notched panel", 220, 104, notch(ink)));
        out.add(new Piece("hex", "Hexagon badge", 190, 110, hex(ink)));
        out.add(new Piece("capsule-ticks", "Capsule with a tick scale", 240, 64, capsuleTicks(ink)));
        out.add(new Piece("icon-arc", "Arc of small icons", 200, 150, iconArc(ink)));
        out.add(new Piece("calendar-grid", "Calendar grid", 190, 150, calendarGrid(ink)));
        out.add(new Piece("ticker", "Ticker strip", 250, 54, ticker(ink)));
        out.add(new Piece("radar", "Radar sweep", 160, 160, radar(ink)));
        out.add(new Piece("bars", "Level bars", 170, 120, bars(ink)));
        out.add(new Piece("ring-label", "Ring with a label on its edge", 160, 160, ringLabel(ink)));
        return out;
    }

    /** A widget drawn in one of these shapes. Fixed size on purpose: the shape decides its own geometry. */
    public static final class Shaped extends StackPane {
        public Shaped() {
            getStyleClass().add("shaped-widget");
        }
    }

    /** One shape by its id, or null when this build does not carry it. */
    public static Piece byId(String id, Ink ink) {
        for (Piece p : all(ink)) if (p.id().equals(id)) return p;
        return null;
    }

    /** Every shape's id, in the order the library lists them. */
    public static java.util.List<String> ids() {
        java.util.List<String> out = new java.util.ArrayList<>();
        for (Piece p : all(new Ink(Color.WHITE, Color.WHITE, Color.BLACK, Color.WHITE, false))) out.add(p.id());
        return out;
    }

    /**
     * A shape with a widget's own content inside it.
     *
     * <p>The frame keeps the size it asks for and the content is centred in it, so a shaped widget is never stretched
     * into a rectangle by whatever layout holds it. The frame's own sample figures are taken out here: they exist so a
     * shape can be looked at on its own, and the real reading is what goes inside.
     */
    public static Shaped place(Piece piece, Node content) {
        Shaped holder = new Shaped();
        holder.setPrefSize(piece.width(), piece.height());
        holder.setMinSize(piece.width(), piece.height());
        holder.setMaxSize(piece.width(), piece.height());
        Node frame = piece.node();
        stripSampleText(frame);
        holder.getChildren().add(frame);
        if (content != null) {
            // The reading is given exactly the room the shape says its face has, and no more: a reading laid into a
            // face that overhangs the shape is the same fault as a reading clipped by it, just the other way round.
            // A reading inside a face stays on one line. Wrapping is not fitting: a second line runs into the dial's
            // rim or the ring's arc, and a date broken over two lines reads as two readings. A reading that needs a
            // second line belongs in a band, and the band is where it wraps.
            noWrap(content);
            // The reading is handed to the frame inside a group, which cannot resize it. A layout pane would take the
            // reading's width from a measurement made before the stylesheet exists and shorten the words to fit it;
            // inside a group the reading keeps the size its own words give it, and the frame centres that.
            if (content instanceof javafx.scene.layout.Region) {
                content = new javafx.scene.Group(content);
            }
            if (content instanceof javafx.scene.layout.Region r) {
                // The reading keeps the width it asked for: it was measured against this face before it was laid in,
                // so the two already agree. Clamping it to the face's width only squeezed the words, and the toolkit
                // answered by wrapping or shortening them - which is the one thing a reading may never do.
                r.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
                r.setMaxWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
                // The reading keeps off the shape's own line: a caption centred in a face lands on the bevel's top edge.
                r.setPadding(new javafx.geometry.Insets(4, 2, 4, 2));
                // The reading keeps its own height inside the frame. A stack pane stretches whatever it holds, and a
                // stretched reading lays its caption on the shape's top edge and its value just under it, which is how
                // the date ended up printed across the bevel's border.
                r.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
                r.setMaxHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
            }
            holder.getChildren().add(content);
            // A shape whose geometry sits low - the waveform strip - takes its reading at the top, so the reading and
            // the drawing never share the same pixels.
            holder.setAlignment(content, "wave-strip".equals(piece.id())
                    ? javafx.geometry.Pos.TOP_CENTER
                    : javafx.geometry.Pos.CENTER);
        }
        return holder;
    }

    /**
     * A shape with its reading in a band beside it rather than inside it.
     *
     * <p>Not every reading belongs in a face. A number, a percentage, a count, a clock: those fit, and they read best
     * drawn in the shape itself. A sentence does not fit any face at a size worth reading, and squeezing it in either
     * clips the words or shrinks them past reading - so it goes in a band outside the shape, the shape keeps its face
     * clear, and the whole element is measured as the two together.
     */
    public static javafx.scene.layout.Region placeOutside(Piece piece, Node content) {
        javafx.scene.layout.VBox box = new javafx.scene.layout.VBox(6);
        box.setAlignment(javafx.geometry.Pos.CENTER);
        // The band is two things stacked, and it is never allowed to be shorter than the two of them: a composition
        // that resizes it to the shape's own height lays the reading back over the shape it was moved out of.
        box.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
        box.setMaxHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
        box.getStyleClass().add("shaped-widget-outside");
        // A shape with nothing in it is not drawn at all. Every reading in a band was leaving its shape behind as an
        // empty card - or, shrunk, as a small empty mark - and an empty frame reads as something that failed to load,
        // not as a quiet surface. A shape exists to hold a reading; where the reading cannot go inside, the shape has
        // no job and the reading is set in the theme's own type.
        // A plate - a bevel, a notched panel, a set of brackets - carries nothing but the reading that sits in it, so
        // a plate whose reading has moved outside is a frame with air in it, and that is the empty card he rejected.
        // An instrument is the other case: a ring's arc, a dial's needle, a capsule's bar and a sunburst's rays show
        // the reading whether or not the words are inside them, so the instrument stays and the words sit beside it.
        if (!piece.plate()) box.getChildren().add(place(piece, null));
        if (content != null) {
            if (content instanceof javafx.scene.layout.Region r) {
                // The band is as wide as the reading's own longest line, not a fixed share of the shape: a band sized by
                // arithmetic wraps "31 December 2026" onto a second line and leaves an arrow alone on a third.
                double needed = r.prefWidth(-1);
                double band = Math.max(piece.width(), Math.min(Math.max(needed, 210), 420));
                r.setMinWidth(0);
                r.setMaxWidth(band);
                r.setPrefWidth(band);
            }
            box.getChildren().add(content);
        }
        return box;
    }

    private static void noWrap(javafx.scene.Node n) {
        if (n instanceof javafx.scene.control.Label l) l.setWrapText(false);
        if (n instanceof javafx.scene.Parent p) {
            for (javafx.scene.Node c : p.getChildrenUnmodifiable()) noWrap(c);
        }
    }

    /** Removes the figures a shape draws when it is shown on its own, leaving its geometry. */
    private static void stripSampleText(Node node) {
        if (node instanceof Text) return;
        if (node instanceof javafx.scene.Parent parent) {
            java.util.List<Node> drop = new java.util.ArrayList<>();
            for (Node child : parent.getChildrenUnmodifiable()) {
                if (child instanceof Text) drop.add(child);
                else stripSampleText(child);
            }
            if (parent instanceof javafx.scene.layout.Pane pane) pane.getChildren().removeAll(drop);
        }
    }

    private static Color a(Ink ink, double alpha) {
        return Color.color(ink.accent().getRed(), ink.accent().getGreen(), ink.accent().getBlue(), alpha);
    }

    private static Text text(String s, double size, Color colour, boolean bold) {
        Text t = new Text(s);
        t.setFont(Font.font("Segoe UI", bold ? FontWeight.BOLD : FontWeight.NORMAL, size));
        t.setFill(colour);
        return t;
    }

    /** A giant figure with a hairline under it and a tiny caps label above. No panel of any kind. */
    private static Node bare(Ink ink) {
        Text value = text("8:14", 46, ink.text(), false);
        Text label = text("CPU LOAD", 8.5, a(ink, 0.75), true);
        Region rule = new Region();
        rule.setPrefHeight(1);
        rule.setMaxHeight(1);
        rule.setStyle("-fx-background-color: " + rgba(ink.accent(), 0.65) + ";");
        javafx.scene.layout.VBox box = new javafx.scene.layout.VBox(2, label, value, rule);
        box.setAlignment(javafx.geometry.Pos.BOTTOM_LEFT);
        return box;
    }

    /** Three columns of numerals, the way the reference stacks hours, minutes and seconds vertically. */
    private static Node typeStack(Ink ink) {
        javafx.scene.layout.HBox row = new javafx.scene.layout.HBox(10);
        String[][] cols = {{"14", "15", "16"}, {"39", "40", "41"}, {"06", "07", "08"}};
        for (int c = 0; c < cols.length; c++) {
            javafx.scene.layout.VBox col = new javafx.scene.layout.VBox(2);
            for (int i = 0; i < cols[c].length; i++) {
                Text t = text(cols[c][i], i == 1 ? 30 : 20, i == 1 ? ink.text() : a(ink, 0.45), false);
                col.getChildren().add(t);
            }
            row.getChildren().add(col);
            if (c < cols.length - 1) {
                Region sep = new Region();
                sep.setPrefWidth(1);
                sep.setStyle("-fx-background-color: " + rgba(ink.accent(), 0.45) + ";");
                row.getChildren().add(sep);
            }
        }
        row.setAlignment(javafx.geometry.Pos.CENTER);
        return row;
    }

    /** A full dial: ring, tick marks, a needle and the figure in the middle. */
    private static Node tickDial(Ink ink) {
        double r = 62;
        Pane p = new Pane();
        p.setPrefSize(140, 140);
        Circle ring = new Circle(70, 70, r);
        ring.setFill(Color.color(ink.surface().getRed(), ink.surface().getGreen(), ink.surface().getBlue(), 0.85));
        ring.setStroke(a(ink, 0.55));
        ring.setStrokeWidth(1.6);
        p.getChildren().add(ring);
        for (int i = 0; i < 60; i++) {
            double ang = Math.toRadians(-210 + i * 6);
            double len = i % 5 == 0 ? 8 : 4;
            Line tick = new Line(70 + Math.cos(ang) * (r - 4), 70 + Math.sin(ang) * (r - 4),
                    70 + Math.cos(ang) * (r - 4 - len), 70 + Math.sin(ang) * (r - 4 - len));
            tick.setStroke(i % 5 == 0 ? a(ink, 0.9) : a(ink, 0.45));
            tick.setStrokeWidth(i % 5 == 0 ? 1.6 : 1);
            p.getChildren().add(tick);
        }
        Line needle = new Line(70, 70, 70 + Math.cos(Math.toRadians(-45)) * (r - 16),
                70 + Math.sin(Math.toRadians(-45)) * (r - 16));
        needle.setStroke(ink.accentAlt());
        needle.setStrokeWidth(2.4);
        needle.setStrokeLineCap(StrokeLineCap.ROUND);
        p.getChildren().add(needle);
        Text v = text("37%", 20, ink.text(), true);
        v.setLayoutX(52);
        v.setLayoutY(76);
        p.getChildren().add(v);
        return p;
    }

    /** A 140-degree arc gauge with the figure under it. */
    private static Node arcGauge(Ink ink) {
        Pane p = new Pane();
        p.setPrefSize(160, 96);
        Arc back = new Arc(80, 84, 66, 66, 20, 140);
        back.setType(ArcType.OPEN);
        back.setFill(Color.TRANSPARENT);
        back.setStroke(a(ink, 0.28));
        back.setStrokeWidth(6);
        Arc value = new Arc(80, 84, 66, 66, 20, 62);
        value.setType(ArcType.OPEN);
        value.setFill(Color.TRANSPARENT);
        value.setStroke(ink.accent());
        value.setStrokeWidth(6);
        value.setStrokeLineCap(StrokeLineCap.ROUND);
        Text v = text("44", 24, ink.text(), true);
        v.setLayoutX(68);
        v.setLayoutY(80);
        p.getChildren().addAll(back, value, v);
        return p;
    }

    /** A ring of separate segments, lit up to the value. */
    private static Node segments(Ink ink) {
        Pane p = new Pane();
        p.setPrefSize(140, 140);
        int n = 24;
        for (int i = 0; i < n; i++) {
            double ang = Math.toRadians(i * (360.0 / n) - 90);
            Arc seg = new Arc(70, 70, 56, 56, i * (360.0 / n) - 90 + 2, (360.0 / n) - 6);
            seg.setType(ArcType.OPEN);
            seg.setFill(Color.TRANSPARENT);
            seg.setStroke(i < n * 0.62 ? ink.accent() : a(ink, 0.22));
            seg.setStrokeWidth(9);
            p.getChildren().add(seg);
        }
        Text v = text("62", 22, ink.text(), true);
        v.setLayoutX(57);
        v.setLayoutY(78);
        p.getChildren().add(v);
        return p;
    }

    /** A disc with bars radiating from it, the way the reference draws a playing record. */
    private static Node sunburst(Ink ink) {
        Pane p = new Pane();
        p.setPrefSize(150, 150);
        for (int i = 0; i < 72; i++) {
            double ang = Math.toRadians(i * 5);
            double len = 8 + (i % 7) * 4;
            Line bar = new Line(75 + Math.cos(ang) * 60, 75 + Math.sin(ang) * 60,
                    75 + Math.cos(ang) * (60 + len), 75 + Math.sin(ang) * (60 + len));
            bar.setStroke(a(ink, i % 3 == 0 ? 0.85 : 0.35));
            bar.setStrokeWidth(1.6);
            p.getChildren().add(bar);
        }
        // The disc is the readable part of this shape: a reading placed in it has to fit inside it, or the text runs
        // out over the rays and neither the words nor the drawing can be read.
        Circle disc = new Circle(75, 75, 58);
        disc.setFill(Color.color(ink.surface().getRed(), ink.surface().getGreen(), ink.surface().getBlue(), 0.92));
        disc.setStroke(a(ink, 0.8));
        disc.setStrokeWidth(1.5);
        Circle hole = new Circle(75, 75, 6);
        hole.setFill(ink.accent());
        p.getChildren().addAll(disc, hole);
        return p;
    }

    /** A waveform drawn as the theme's loudest element, with no frame around it. */
    private static Node waveStrip(Ink ink) {
        Pane p = new Pane();
        p.setPrefSize(230, 100);
        // This is the one instrument drawn bare on the artwork - no disc, no track, no plate - so it is the one whose
        // own colour has to be judged against what is under it. Every other shape here brings a face and keeps the
        // theme's ink.
        p.getProperties().put("dsx.bare", Boolean.TRUE);
        java.util.Random rnd = new java.util.Random(7);
        double x = 4;
        // The waveform keeps to the lower band of the strip. A reading placed in this shape sits above it, so the text
        // of the media widget is never drawn across its own bars.
        while (x < 226) {
            double h = 4 + rnd.nextInt(20);
            Rectangle bar = new Rectangle(x, 98 - h, 2.4, h);
            bar.setFill(a(ink, 0.35 + rnd.nextDouble() * 0.6));
            p.getChildren().add(bar);
            x += 4.6;
        }
        return p;
    }

    /** Corner brackets instead of a border: a HUD frame with nothing between them. */
    private static Node brackets(Ink ink) {
        Pane p = new Pane();
        p.setPrefSize(190, 100);
        double w = 186, h = 96, c = 16;
        double[][] corners = {{2, 2, 1, 1}, {w, 2, -1, 1}, {2, h, 1, -1}, {w, h, -1, -1}};
        for (double[] k : corners) {
            Line horizontal = new Line(k[0], k[1], k[0] + c * k[2], k[1]);
            Line vertical = new Line(k[0], k[1], k[0], k[1] + c * k[3]);
            for (Line l : new Line[]{horizontal, vertical}) {
                l.setStroke(a(ink, 0.9));
                l.setStrokeWidth(1.8);
                p.getChildren().add(l);
            }
        }
        Text label = text("GPU", 8.5, a(ink, 0.8), true);
        label.setLayoutX(10);
        label.setLayoutY(20);
        Text value = text("61%", 24, ink.text(), false);
        value.setLayoutX(10);
        value.setLayoutY(52);
        p.getChildren().addAll(label, value);
        return p;
    }

    /** A panel with its leading corners cut, the instrument bezel of the references. */
    private static Node bevel(Ink ink) {
        double w = 216, h = 100, c = 20;
        Polygon poly = new Polygon(0, 0, w - c, 0, w, c, w, h, c, h, 0, h - c);
        poly.setFill(Color.color(ink.surface().getRed(), ink.surface().getGreen(), ink.surface().getBlue(), 0.88));
        poly.setStroke(a(ink, 0.8));
        poly.setStrokeWidth(1.2);
        StackPane holder = new StackPane(poly);
        holder.setPrefSize(w, h);
        holder.setMaxSize(w, h);
        Text v = text("TEMP 54°", 15, ink.text(), true);
        holder.getChildren().add(v);
        return holder;
    }

    /** A panel whose top edge is notched, like a label tab. */
    private static Node notch(Ink ink) {
        double w = 216, h = 100, n = 54;
        Polygon poly = new Polygon(0, 14, (w - n) / 2, 14, (w - n) / 2 + 12, 0, (w + n) / 2 - 12, 0, (w + n) / 2, 14,
                w, 14, w, h, 0, h);
        poly.setFill(Color.color(ink.surface().getRed(), ink.surface().getGreen(), ink.surface().getBlue(), 0.9));
        poly.setStroke(a(ink, 0.7));
        poly.setStrokeWidth(1.1);
        StackPane holder = new StackPane(poly);
        holder.setPrefSize(w, h);
        holder.setMaxSize(w, h);
        holder.getChildren().add(text("NET  3.3 KB/s", 14, ink.text(), false));
        return holder;
    }

    /** A hexagon badge with a glow edge. */
    private static Node hex(Ink ink) {
        double w = 184, h = 104;
        Polygon poly = new Polygon(w * 0.18, 0, w * 0.82, 0, w, h * 0.5, w * 0.82, h, w * 0.18, h, 0, h * 0.5);
        poly.setFill(Color.color(ink.surface().getRed(), ink.surface().getGreen(), ink.surface().getBlue(), 0.9));
        poly.setStroke(a(ink, 0.95));
        poly.setStrokeWidth(2);
        poly.setEffect(new javafx.scene.effect.DropShadow(14, a(ink, 0.55)));
        StackPane holder = new StackPane(poly);
        holder.setPrefSize(w, h);
        holder.setMaxSize(w, h);
        holder.getChildren().add(text("RAM 48%", 15, ink.text(), true));
        return holder;
    }

    /** A capsule with a tick scale under it: a level read along a ruler rather than a bar in a box. */
    private static Node capsuleTicks(Ink ink) {
        Pane p = new Pane();
        p.setPrefSize(232, 60);
        Rectangle capsule = new Rectangle(4, 8, 224, 26);
        capsule.setArcWidth(26);
        capsule.setArcHeight(26);
        capsule.setFill(Color.color(ink.surface().getRed(), ink.surface().getGreen(), ink.surface().getBlue(), 0.85));
        capsule.setStroke(a(ink, 0.6));
        p.getChildren().add(capsule);
        Rectangle fill = new Rectangle(6, 10, 224 * 0.44, 22);
        fill.setArcWidth(22);
        fill.setArcHeight(22);
        fill.setFill(a(ink, 0.55));
        p.getChildren().add(fill);
        for (int i = 0; i <= 20; i++) {
            double x = 6 + i * (220.0 / 20);
            Line tick = new Line(x, 40, x, i % 5 == 0 ? 50 : 45);
            tick.setStroke(a(ink, i % 5 == 0 ? 0.85 : 0.4));
            p.getChildren().add(tick);
        }
        Text v = text("44%", 13, ink.text(), true);
        v.setLayoutX(12);
        v.setLayoutY(27);
        p.getChildren().add(v);
        return p;
    }

    /** A small arc of icon-sized bubbles, the dock language of one of the references. */
    private static Node iconArc(Ink ink) {
        Pane p = new Pane();
        p.setPrefSize(190, 140);
        int n = 7;
        for (int i = 0; i < n; i++) {
            double ang = Math.toRadians(150 + i * (120.0 / (n - 1)));
            double cx = 95 + Math.cos(ang) * 72;
            double cy = 120 + Math.sin(ang) * 72;
            Circle bubble = new Circle(cx, cy, 11);
            bubble.setFill(Color.color(ink.surface().getRed(), ink.surface().getGreen(), ink.surface().getBlue(), 0.85));
            bubble.setStroke(a(ink, 0.75));
            bubble.setStrokeWidth(1.2);
            p.getChildren().add(bubble);
        }
        return p;
    }

    /** A month grid, numbers only, no frame. */
    private static Node calendarGrid(Ink ink) {
        javafx.scene.layout.GridPane grid = new javafx.scene.layout.GridPane();
        grid.setHgap(9);
        grid.setVgap(5);
        for (int i = 0; i < 7; i++) {
            Text head = text(String.valueOf("SMTWTFS".charAt(i)), 8.5, a(ink, 0.6), true);
            grid.add(head, i, 0);
        }
        int day = 1;
        for (int r = 1; r <= 5 && day <= 31; r++) {
            for (int c = 0; c < 7 && day <= 31; c++) {
                Text t = text(String.valueOf(day), 9.5, day == 17 ? ink.accentAlt() : a(ink, 0.85), day == 17);
                grid.add(t, c, r);
                day++;
            }
        }
        return grid;
    }

    /** A one-line ticker strip with a hairline above and below: text as the element. */
    private static Node ticker(Ink ink) {
        Text t = text("NOW PLAYING · BACK IN BLACK · ACDC", 10.5, a(ink, 0.9), true);
        Region top = new Region();
        top.setPrefHeight(1);
        top.setMaxHeight(1);
        top.setStyle("-fx-background-color: " + rgba(ink.accent(), 0.6) + ";");
        Region bottom = new Region();
        bottom.setPrefHeight(1);
        bottom.setMaxHeight(1);
        bottom.setStyle("-fx-background-color: " + rgba(ink.accent(), 0.35) + ";");
        javafx.scene.layout.VBox box = new javafx.scene.layout.VBox(6, top, t, bottom);
        return box;
    }

    /** A radar: rings, spokes and a sweep. */
    private static Node radar(Ink ink) {
        Pane p = new Pane();
        p.setPrefSize(150, 150);
        for (int r : new int[]{22, 40, 58}) {
            Circle ring = new Circle(75, 75, r);
            ring.setFill(Color.TRANSPARENT);
            ring.setStroke(a(ink, 0.35));
            p.getChildren().add(ring);
        }
        for (int i = 0; i < 12; i++) {
            double ang = Math.toRadians(i * 30);
            Line spoke = new Line(75, 75, 75 + Math.cos(ang) * 58, 75 + Math.sin(ang) * 58);
            spoke.setStroke(a(ink, 0.18));
            p.getChildren().add(spoke);
        }
        Arc sweep = new Arc(75, 75, 58, 58, -30, 40);
        sweep.setType(ArcType.ROUND);
        sweep.setFill(a(ink, 0.22));
        p.getChildren().add(sweep);
        return p;
    }

    /** Vertical level bars, like a mixer. */
    private static Node bars(Ink ink) {
        Pane p = new Pane();
        p.setPrefSize(160, 116);
        double[] levels = {0.8, 0.55, 0.9, 0.35, 0.65, 0.45};
        for (int i = 0; i < levels.length; i++) {
            double x = 8 + i * 25;
            Rectangle track = new Rectangle(x, 6, 14, 100);
            track.setArcWidth(6);
            track.setArcHeight(6);
            track.setFill(a(ink, 0.12));
            Rectangle fill = new Rectangle(x, 6 + 100 * (1 - levels[i]), 14, 100 * levels[i]);
            fill.setArcWidth(6);
            fill.setArcHeight(6);
            fill.setFill(a(ink, 0.85));
            p.getChildren().addAll(track, fill);
        }
        return p;
    }

    /** A ring with a label sitting on its edge, so the ring is the frame and the label belongs to it. */
    private static Node ringLabel(Ink ink) {
        Pane p = new Pane();
        p.setPrefSize(150, 150);
        Circle ring = new Circle(75, 75, 54);
        ring.setFill(Color.color(ink.surface().getRed(), ink.surface().getGreen(), ink.surface().getBlue(), 0.75));
        ring.setStroke(a(ink, 0.8));
        ring.setStrokeWidth(2);
        p.getChildren().add(ring);
        Arc value = new Arc(75, 75, 54, 54, 90, -140);
        value.setType(ArcType.OPEN);
        value.setFill(Color.TRANSPARENT);
        value.setStroke(ink.accentAlt());
        value.setStrokeWidth(5);
        p.getChildren().add(value);
        Text v = text("61", 22, ink.text(), true);
        v.setLayoutX(60);
        v.setLayoutY(82);
        p.getChildren().add(v);
        Rectangle tab = new Rectangle(52, 128, 46, 16);
        tab.setArcWidth(8);
        tab.setArcHeight(8);
        tab.setFill(Color.color(ink.accent().getRed(), ink.accent().getGreen(), ink.accent().getBlue(), 0.9));
        Text tabText = text("GPU", 8.5, Color.web("#0b0c10"), true);
        tabText.setLayoutX(64);
        tabText.setLayoutY(140);
        p.getChildren().addAll(tab, tabText);
        return p;
    }

    private static String rgba(Color c, double alpha) {
        return String.format(java.util.Locale.ROOT, "rgba(%d,%d,%d,%.2f)",
                Math.round(c.getRed() * 255), Math.round(c.getGreen() * 255), Math.round(c.getBlue() * 255), alpha);
    }
}

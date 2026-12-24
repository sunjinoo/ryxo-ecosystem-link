package com.dsx.ui;

import javafx.scene.control.Label;
import javafx.scene.text.Font;
import javafx.scene.text.Text;

/**
 * A value on a tile is never ellipsised: a truncated number is a wrong number.
 *
 * <p>The tiles are drawn five across, so each one is about a hundred and forty pixels wide, and the value sits in it at
 * 26 px with no wrapping. English fitted - "53 fps" - and Arabic did not: the same number reads "54 إطار/ث", which is
 * wider than the tile, so the card drew "54..." and the person could not see what the number was. That is not an Arabic
 * problem, it is a width problem: German and Portuguese produce longer values than English too, and nobody had looked.
 *
 * <p>So the value is measured against the room it actually has and the type steps down until it fits, within a floor
 * that is still readable. If even the floor does not fit, the value wraps onto a second line rather than losing its end.
 */
public final class ValueFit {

    /** The sizes a value may be drawn at, largest first. The floor is the smallest that is still readable at arm's length. */
    private static final int[] SIZES = {26, 24, 22, 20, 18};

    private ValueFit() { }

    /**
     * One size for the whole row of tiles, in the language on screen, chosen from the longest value any card in the row
     * can ever draw rather than from the number showing at that moment.
     *
     * <p>Per-value sizing made an uneven row - in Arabic four cards at 26 and the frame rate at 22 - and, worse, a row
     * that rippled: "9 \u0625\u0637\u0627\u0631/\u062b" fits at 26 and "54 \u0625\u0637\u0627\u0631/\u062b" does not, so the card changed size as the
     * frame rate crossed into two digits while a person was reading it. A layout that moves while it is being read is
     * worse than one that is a little smaller than the design.
     *
     * <p>The worst cases are the shapes, not the live numbers: three digits with the unit, a hundred per cent, and the
     * words a card uses when it has no reading. English keeps 26 because nothing there is long enough to force a step
     * down, so the language whose design was approved does not change at all.
     */
    public static int rowSize() {
        return rowSizeFor(TILE_ROOM);
    }

    /** The same rule at a room the page has measured for itself, which is what the page uses. */
    public static int rowSizeFor(double room) {
        String[] worst = {
                com.dsx.i18n.T.fmt("{0} %", "100"),
                com.dsx.i18n.T.fmt("{0} fps", "000"),
                com.dsx.i18n.T.t("no data")
        };
        int size = SIZES[0];
        for (String w : worst) {
            int fits = sizeFor(w, room);
            if (fits < size) size = fits;
        }
        return size;
    }

    /** Fits this label's value whenever the text or the room it has changes. */
    public static void attach(Label value) {
        value.textProperty().addListener((o, a, b) -> refit(value));
        value.widthProperty().addListener((o, a, b) -> refit(value));
        refit(value);
    }

    /**
     * The size a value would be drawn at in this room, so a check can ask the same question the page asks without
     * building a window. 26 down to 18, and the floor when nothing larger fits.
     */
    public static int sizeFor(String text, double room) {
        for (int size : SIZES) {
            if (widthAt(text, null, size) <= room + 0.5) return size;
        }
        return SIZES[SIZES.length - 1];
    }

    /** How wide a value is at one size, in the interface font. */
    public static double widthAt(String text, int size) {
        return widthAt(text, null, size);
    }

    /**
     * The room a tile's value has, measured from the page as it is drawn: five tiles across a 1024-wide window, less the
     * card's own padding. English "53 fps" is 81 px at 26 and fitted; Arabic "54 \u0625\u0637\u0627\u0631/\u062b" is 123 px at 26 and was
     * clipped. Any room between those two reproduces both, so the number sits between them rather than at the edge.
     */
    public static final double TILE_ROOM = 110;

    /** The size the value is drawn at now, for a check that wants to report what it saw. */
    public static int sizeOf(Label value) {
        return (int) Math.round(value.getFont().getSize());
    }

    /** True when the text fits the room at the size it is drawn at, which is what the check asserts. */
    public static boolean fits(Label value) {
        double room = room(value);
        return room <= 0 || width(value.getText(), value) <= room + 0.5;
    }

    private static void refit(Label value) {
        String s = value.getText();
        if (s == null || s.isEmpty()) return;
        double room = room(value);
        if (room <= 0) return;
        for (int size : SIZES) {
            if (widthAt(s, value, size) <= room + 0.5) {
                apply(value, size);
                value.setWrapText(false);
                return;
            }
        }
        // The floor does not fit either: two lines beat a lost digit, and the card grows a little rather than lying.
        apply(value, SIZES[SIZES.length - 1]);
        value.setWrapText(true);
    }

    private static void apply(Label value, int size) {
        if (Math.round(value.getFont().getSize()) == size && !value.getStyle().isEmpty()) return;
        value.setStyle("-fx-font-size: " + size + "px;");
    }

    private static double room(Label value) {
        double w = value.getWidth();
        if (w > 0) return w;
        double pref = value.prefWidth(-1);
        return pref > 0 ? pref : 0;
    }

    private static double width(String s, Label value) {
        return widthAt(s, value, (int) Math.round(value.getFont().getSize()));
    }

    private static double widthAt(String s, Label value, int size) {
        Text t = new Text(s == null ? "" : s);
        String family = value == null ? Font.getDefault().getFamily() : value.getFont().getFamily();
        t.setFont(Font.font(family, size));
        return t.getLayoutBounds().getWidth();
    }
}

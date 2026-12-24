package com.dsx.tools;

import com.dsx.i18n.I18n;
import com.dsx.i18n.T;
import com.dsx.ui.ValueFit;

import java.util.ArrayList;
import java.util.List;

/**
 * Every value a card can draw fits the card, in every language.
 *
 * <p>"53 fps" fitted the frame-rate tile and "54 \u0625\u0637\u0627\u0631/\u062b" did not: the Arabic value is wider than the
 * tile and the card drew "54..." with the end of it cut off. That is not an Arabic fault, it is a width fault - German
 * and Portuguese values are longer than English ones too - so this asks the question of all six languages at the room a
 * tile actually gives a value, and it asks it of the sizes the page uses.
 *
 * <p>It carries a positive control: the unfitted 26 px text must be too wide for the room in at least one language, so
 * the check is known to be able to fail rather than assumed to pass.
 */
public final class ValueFitTest {

    public static void main(String[] args) {
        List<String> failures = new ArrayList<>();
        String[] langs = {"en", "ar", "de", "es", "fr", "pt-BR", "zh-CN"};
        double room = ValueFit.TILE_ROOM;
        boolean controlFired = false;

        for (String lang : langs) {
            I18n.set(lang);
            List<String> values = new ArrayList<>();
            values.add(T.fmt("{0} fps", "54"));
            values.add(T.fmt("{0} %", "17"));
            values.add(T.t("no data"));
            for (String v : values) {
                int size = ValueFit.sizeFor(v, room);
                double w = ValueFit.widthAt(v, size);
                boolean fitsNow = w <= room + 0.5;
                // At the floor the page wraps the value onto two lines rather than losing its end, so a value whose
                // words each fit is honest too - "aucune donnee" is one of those, and so is a long "no data".
                boolean wrapsWhole = false;
                if (!fitsNow && v.contains(" ")) {
                    wrapsWhole = true;
                    for (String word : v.split(" ")) {
                        if (ValueFit.widthAt(word, size) > room + 0.5) wrapsWhole = false;
                    }
                }
                if (!fitsNow && !wrapsWhole) {
                    failures.add(lang + " [" + v + "] does not fit even at " + size + " px and cannot wrap: "
                            + Math.round(w) + " > " + (int) room);
                } else if (fitsNow) {
                    System.out.println("ok    " + lang + "  [" + v + "] at " + size + " px = " + Math.round(w) + " of " + (int) room);
                } else {
                    System.out.println("ok    " + lang + "  [" + v + "] wraps at " + size + " px, every word inside " + (int) room);
                }
                if (ValueFit.widthAt(v, 26) > room + 0.5) controlFired = true;
            }
        }

        if (!controlFired) {
            failures.add("the control did not fire: no value in any language is too wide at 26 px, so this check proves nothing");
        } else {
            System.out.println("ok    the control fired: at least one language's value is wider than the tile at 26 px");
        }

        // The row rule: one size for every card, chosen from the worst value shape, and English must not move from 26.
        for (String lang : langs) {
            I18n.set(lang);
            int row = ValueFit.rowSize();
            String[] worst = {T.fmt("{0} %", "100"), T.fmt("{0} fps", "000"), T.t("no data")};
            for (String w : worst) {
                if (ValueFit.widthAt(w, row) <= ValueFit.TILE_ROOM + 0.5) continue;
                // A value that cannot fit even at the row size is wrapped whole rather than ellipsised, which is what
                // the page does; French "aucune donnee" is the one that needs it today.
                boolean wrapsWhole = w.contains(" ");
                for (String word : w.split(" ")) {
                    if (ValueFit.widthAt(word, row) > ValueFit.TILE_ROOM + 0.5) wrapsWhole = false;
                }
                if (!wrapsWhole) failures.add(lang + " row size " + row + " does not fit [" + w + "] and cannot wrap");
                else System.out.println("row   " + lang + "  [" + w + "] wraps at " + row + " px, every word inside the tile");
            }
            System.out.println("row   " + lang + "  every card at " + row + " px");
            if ("en".equals(lang) && row != 26) {
                failures.add("English dropped to " + row + " px, and the design he approved must not change");
            }
        }

        I18n.set("en");
        if (!failures.isEmpty()) {
            for (String f : failures) System.out.println("FAIL  " + f);
            System.out.println("VALUE FIT: " + failures.size() + " failure(s)");
            System.exit(1);
        }
        System.out.println("VALUE FIT: every card value fits its tile in all six languages");
        System.exit(0);
    }
}

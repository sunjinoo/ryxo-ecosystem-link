package com.dsx.tools;

import com.dsx.i18n.I18n;
import com.dsx.widgets.Widget;
import com.dsx.widgets.WidgetKind;
import com.dsx.widgets.WidgetMenu;
import com.dsx.widgets.WidgetStudio;

import java.util.ArrayList;
import java.util.List;

/**
 * The Widget Studio and the widget menu answer in sentences, and every one of those sentences has to be translatable.
 *
 * <p>They used to be built by pasting English fragments together - {@code "Placed " + placed + " of " + total} - and the
 * page printed the result verbatim, so in an Arabic session every answer came back in English while the labels around
 * it were translated. The defect is not that the words were English; it is that the sentence was never a translatable
 * unit, because a translator working from the table had no string to translate.
 *
 * <p>So the test asks the same questions twice, once in English and once in Arabic, and requires each Arabic answer to
 * differ from the English one and to contain Arabic letters. A sentence that is still English fails here even though it
 * reads perfectly well, which is the point: nothing else in the suite would notice.
 */
public final class WidgetWordingTest {

    private static int failures = 0;

    private static void check(String what, boolean ok, String detail) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what + (ok || detail == null ? "" : "  [" + detail + "]"));
        if (!ok) failures++;
    }

    private static final class Store implements WidgetStudio.Store {
        final List<Widget> list = new ArrayList<>();
        @Override public List<Widget> widgets() { return list; }
        @Override public void save() { }
    }

    private static final class Fixed implements WidgetStudio.Screen {
        final double w, h;
        Fixed(double w, double h) { this.w = w; this.h = h; }
        @Override public double x() { return 0; }
        @Override public double y() { return 0; }
        @Override public double width() { return w; }
        @Override public double height() { return h; }
    }

    /** Every answer the studio and the menu give, in the order they are asked. */
    private static List<String> answers() {
        List<String> out = new ArrayList<>();
        Store store = new Store();
        WidgetStudio studio = new WidgetStudio(store, new Fixed(1920, 1080));
        out.add(studio.add(null));                                  // nothing chosen
        out.add(studio.add(WidgetKind.VISUALIZER));                  // a kind this build cannot draw
        out.add(studio.add(WidgetKind.CLOCK));                       // added
        Widget clock = store.list.get(store.list.size() - 1);
        out.add(studio.add(WidgetKind.CLOCK));
        out.add(studio.resize(clock, 50, 50));                       // clamped, and says so
        out.add(studio.resize(clock, 300, 180));                     // accepted as asked
        out.add(studio.duplicate(clock));
        out.add(studio.setVisible(clock, false));
        out.add(studio.setVisible(clock, true));
        out.add(studio.applySize(WidgetKind.CLOCK, 300, 180));
        out.add(studio.applySize(WidgetKind.CLOCK, 300, 180));
        out.add(studio.tidy());
        out.add(studio.summary());
        out.add(WidgetMenu.setPinned(clock, true));
        out.add(WidgetMenu.setPinned(clock, false));
        out.add(WidgetMenu.setPassThrough(clock, true, false, "the platform refused"));   // refused, says why
        out.add(WidgetMenu.setPassThrough(clock, true, true, ""));                        // applied
        out.add(WidgetMenu.close(clock));
        out.add(studio.remove(clock));
        out.add(studio.remove(clock));                               // already gone
        out.add(WidgetMenu.close(null));                             // nothing chosen
        out.add(studio.resize(null, 1, 1));
        out.add(studio.duplicate(null));
        out.add(studio.setVisible(null, true));
        out.add(studio.remove(null));
        out.add(studio.applySize(null, 1, 1));
        return out;
    }

    private static boolean hasArabic(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '\u0600' && c <= '\u06FF') return true;
        }
        return false;
    }

    public static void main(String[] args) {
        String before = I18n.code();

        I18n.set("en");
        List<String> english = answers();

        I18n.set("ar");
        List<String> arabic = answers();

        I18n.set(before);

        check("the two runs asked the same number of questions", english.size() == arabic.size(),
                english.size() + " and " + arabic.size());
        int inEnglish = 0;
        for (int i = 0; i < Math.min(english.size(), arabic.size()); i++) {
            String en = english.get(i), ar = arabic.get(i);
            boolean translated = !en.equals(ar) && hasArabic(ar);
            if (!translated) inEnglish++;
            check("answer " + (i + 1) + " is translated in an Arabic session: " + ar, translated,
                    "the same sentence came back in English: " + en);
        }
        check("no answer falls back to English", inEnglish == 0, inEnglish + " of " + english.size() + " did");

        // And the readout the desktop overlay draws: its own "not available" is a sentence too.
        I18n.set("en");
        String overlayEn = com.dsx.i18n.T.t("not available");
        I18n.set("ar");
        String overlayAr = com.dsx.i18n.T.t("not available");
        I18n.set(before);
        check("the monitor readout says 'not available' in the session's language",
                !overlayEn.equals(overlayAr) && hasArabic(overlayAr), overlayAr);

        System.out.println();
        if (failures > 0) {
            System.out.println("WIDGET WORDING: " + failures + " check(s) failed");
            System.exit(1);
        }
        System.out.println("WIDGET WORDING: every answer the studio and the menu give is a translatable unit");
    }
}

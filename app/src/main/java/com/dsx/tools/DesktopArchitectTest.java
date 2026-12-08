package com.dsx.tools;

import com.dsx.desktop.DesktopArchitect;
import com.dsx.desktop.DesktopArchitect.Answers;
import com.dsx.desktop.DesktopArchitect.Density;
import com.dsx.desktop.DesktopArchitect.Palette;
import com.dsx.desktop.DesktopArchitect.Plan;
import com.dsx.desktop.DesktopArchitect.Purpose;

/** Headless checks for the rule-based desktop architect. */
public final class DesktopArchitectTest {

    private static int checks = 0;
    private static int failures = 0;

    private static void check(String what, boolean ok) {
        checks++;
        if (!ok) { failures++; System.out.println("FAIL " + what); }
    }

    private static void eq(String what, Object expected, Object actual) {
        checks++;
        boolean ok = expected == null ? actual == null : expected.equals(actual);
        if (!ok) { failures++; System.out.println("FAIL " + what + " expected=" + expected + " actual=" + actual); }
    }

    public static void main(String[] args) {
        Plan gaming = DesktopArchitect.design(new Answers(Purpose.GAMING, Density.BALANCED, Palette.COOL, false));
        eq("gaming theme", "12", gaming.themeKey);
        check("gaming widgets include a frame counter", gaming.widgets.contains("fps"));
        check("every plan explains itself", gaming.reasons.size() >= 3);
        check("the summary names the theme", gaming.summary.contains("Theme 12"));

        Plan studio = DesktopArchitect.design(new Answers(Purpose.STUDIO, Density.CALM, Palette.WARM, true));
        eq("studio theme", "290", studio.themeKey);
        eq("calm layout", "focus", studio.layout);
        check("studio widgets watch cpu", studio.widgets.contains("cpu"));
        check("calm keeps the network widget off", !studio.widgets.contains("network"));
        check("night use is acknowledged", studio.reasons.stream().anyMatch(r -> r.contains("Night use")));

        Plan work = DesktopArchitect.design(new Answers(Purpose.WORK, Density.BUSY, Palette.NEUTRAL, false));
        eq("work theme", "02", work.themeKey);
        eq("busy layout", "grid", work.layout);
        check("busy adds storage", work.widgets.contains("storage"));
        check("busy adds network", work.widgets.contains("network"));

        Plan media = DesktopArchitect.design(new Answers(Purpose.MEDIA, Density.BALANCED, Palette.WARM, false));
        check("media shows what is playing", media.widgets.contains("now-playing"));

        Plan a1 = DesktopArchitect.design(new Answers(Purpose.GAMING, Density.BUSY, Palette.COOL, false));
        Plan a2 = DesktopArchitect.design(new Answers(Purpose.GAMING, Density.BUSY, Palette.COOL, false));
        eq("same answers give the same theme", a1.themeKey, a2.themeKey);
        eq("same answers give the same layout", a1.layout, a2.layout);
        eq("same answers give the same widgets", a1.widgets, a2.widgets);

        Plan nulls = DesktopArchitect.design(null);
        eq("no answers falls back to a work desktop", "02", nulls.themeKey);

        check("the statement says it is rules", DesktopArchitect.statement().contains("rules, not a model"));
        check("the statement promises the same desktop", DesktopArchitect.statement().contains("same answers"));
        check("every purpose names a theme", !DesktopArchitect.design(new Answers(Purpose.MEDIA, Density.CALM, Palette.WARM, false)).themeKey.isEmpty());

        System.out.println(failures == 0
                ? "ALL PASS (" + checks + " checks)"
                : failures + " FAILURES of " + checks + " checks");
        if (failures != 0) System.exit(1);
    }
}

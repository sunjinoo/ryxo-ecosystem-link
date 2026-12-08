package com.dsx.tools;

import com.dsx.desktop.DesktopThemeSpec;
import com.dsx.desktop.DesktopThemes;

/** One line per theme: number, name, category, palette, widget count, clock style. For picking captures. */
public final class ThemeDump {
    public static void main(String[] args) {
        for (DesktopThemeSpec t : DesktopThemes.ALL) {
            System.out.println(t.key() + "\t" + t.nameEn + "\t" + t.category + "\t" + t.background + "\t" + t.accent
                    + "\t" + t.text + "\t" + t.widgets.size() + "\t" + t.clock + "\t" + t.uiLanguage + "\t" + t.widgets + "\t" + t.layout);
        }
    }
}

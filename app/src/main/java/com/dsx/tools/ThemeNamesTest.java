package com.dsx.tools;

import com.dsx.desktop.DesktopThemeSpec;
import com.dsx.desktop.DesktopThemes;

import java.util.HashMap;
import java.util.Map;

/** The theme picker is a list a person scrolls: two themes with the same name in it look like a bug. */
public final class ThemeNamesTest {
    public static void main(String[] a) {
        int failures = 0;
        Map<String, Integer> en = new HashMap<>();
        Map<String, Integer> ar = new HashMap<>();
        Map<String, Integer> keys = new HashMap<>();
        for (DesktopThemeSpec s : DesktopThemes.ALL) {
            for (Object[] f : new Object[][] {{en, s.nameEn}, {ar, s.nameAr}, {keys, s.key()}}) {
                @SuppressWarnings("unchecked") Map<String, Integer> m = (Map<String, Integer>) f[0];
                String name = ((String) f[1]).trim().toLowerCase();
                Integer other = m.put(name, s.number);
                if (other != null) {
                    System.out.println("FAIL  themes " + other + " and " + s.number + " share '" + f[1] + "'");
                    failures++;
                }
            }
        }
        System.out.println((failures == 0 ? "PASS  " : "FAIL  ") + "all " + DesktopThemes.ALL.size()
                + " themes have a distinct English name, Arabic name and key");
        System.out.println(failures == 0 ? "ThemeNamesTest: all checks passed" : "ThemeNamesTest: " + failures + " FAILED");
        if (failures > 0) System.exit(1);
    }
}

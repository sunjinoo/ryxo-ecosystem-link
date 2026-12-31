package com.dsx.tools;

import com.dsx.desktop.WeatherService;
import com.dsx.i18n.I18n;

/**
 * Headless proof that the weather condition is interface text: the same code reads in English in an English
 * interface and in Arabic in an Arabic one. The publisher found "14C overcast" sitting inside an Arabic desktop.
 */
public final class WeatherLocalisationTest {

    private static int failures = 0;

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        if (!ok) failures++;
    }

    public static void main(String[] args) {
        String before = I18n.code();
        try {
            I18n.set("en");
            check("an English interface says overcast", "overcast".equals(WeatherService.conditions(3)));
            check("an English interface says rain", "rain".equals(WeatherService.conditions(63)));
            I18n.set("ar");
            String overcast = WeatherService.conditions(3);
            check("an Arabic interface localises overcast: " + overcast, !overcast.contains("overcast") && !overcast.isBlank());
            check("the Arabic word is Arabic script", overcast.codePoints().anyMatch(c -> c >= 0x0600 && c <= 0x06FF));
            String rain = WeatherService.conditions(63);
            check("an Arabic interface localises rain: " + rain, rain.codePoints().anyMatch(c -> c >= 0x0600 && c <= 0x06FF));
            String unknown = WeatherService.conditions(999);
            check("an unmapped code says so in Arabic rather than falling back to English: " + unknown,
                    unknown.codePoints().anyMatch(c -> c >= 0x0600 && c <= 0x06FF));
            String drawn = WeatherService.describe(6, "partly cloudy");
            check("a reading fetched in English is drawn in the language in force: " + drawn,
                    drawn.startsWith("6") && drawn.codePoints().anyMatch(c -> c >= 0x0600 && c <= 0x06FF));
            boolean allLocalised = true;
            for (double code : new double[]{0, 1, 2, 3, 45, 51, 61, 71, 80, 85, 95}) {
                String word = WeatherService.conditions(code);
                if (word.chars().anyMatch(Character::isLetter) && word.chars().noneMatch(c -> c >= 0x0600 && c <= 0x06FF)) {
                    allLocalised = false;
                    System.out.println("      code " + code + " stayed English: " + word);
                }
            }
            check("every condition code the provider documents is localised", allLocalised);
        } finally {
            I18n.set(before);
        }
        System.out.println(failures == 0 ? "WeatherLocalisationTest: all checks passed"
                : "WeatherLocalisationTest: " + failures + " failed");
        if (failures > 0) System.exit(1);
    }
}

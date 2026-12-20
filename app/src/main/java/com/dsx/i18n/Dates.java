package com.dsx.i18n;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * A date in the interface's language, which is a format rather than a sentence.
 *
 * <p>"Sun 20 December" is not a string to translate: the day name, the month name and the order of the three parts are
 * all language facts, and Arabic and Chinese do not put them where English does. Each language therefore carries its
 * own pattern and its own locale, and the numbers come out in that language's own digits where it has them.
 */
public final class Dates {

    private Dates() {
    }

    private static String language = null;
    private static DateTimeFormatter shortDate = DateTimeFormatter.ofPattern("EEE d MMMM", Locale.ENGLISH);

    /** The short date: day name, day, month - in the order this language writes them. */
    public static synchronized String shortDate(LocalDate date) {
        String code = I18n.code();
        if (!code.equals(language)) {
            language = code;
            shortDate = DateTimeFormatter.ofPattern(pattern(code), locale(code));
        }
        return date.format(shortDate);
    }

    private static String pattern(String code) {
        switch (code) {
            case "ar": return "EEEE d MMMM";
            case "de": return "EEE d. MMMM";
            case "es": return "EEE d 'de' MMMM";
            case "fr": return "EEE d MMMM";
            case "pt-BR": return "EEE d 'de' MMMM";
            case "zh-CN": return "M月d日 EEE";
            default: return "EEE d MMMM";
        }
    }

    private static Locale locale(String code) {
        switch (code) {
            case "ar": return Locale.forLanguageTag("ar-EG");
            case "de": return Locale.GERMAN;
            case "es": return Locale.forLanguageTag("es-ES");
            case "fr": return Locale.FRENCH;
            case "pt-BR": return Locale.forLanguageTag("pt-BR");
            case "zh-CN": return Locale.SIMPLIFIED_CHINESE;
            default: return Locale.ENGLISH;
        }
    }
}

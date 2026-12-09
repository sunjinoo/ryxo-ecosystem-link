package com.ryxo.ai.ui;

import com.ryxo.ai.core.I18n;
import com.ryxo.ai.net.Search;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The sentence above the rows: what was found, how many, who answered, and what the prices run from.
 *
 * <p>Every figure in it comes from the rows that actually came back. A price is only mentioned when a row carries one,
 * and the sentence says how many rows it covers, so a range over two of ten rows never reads as the price of all ten.
 * When nothing came back there is one plain sentence, not an empty list.
 */
public final class SearchSummary {

    /** A money amount as a shop writes it: a number and the currency word that follows or precedes it. */
    private static final Pattern AMOUNT = Pattern.compile(
            "(?:(EGP|USD|EUR|GBP|SAR|AED|\\$|€|£|ج\\.م|جنيه)\\s*([0-9][0-9,\\.]*))"
                    + "|(?:([0-9][0-9,\\.]*)\\s*(EGP|USD|EUR|GBP|SAR|AED|ج\\.م|جنيه))");

    private SearchSummary() { }

    /**
     * The sentence as separate runs, one per line on screen.
     *
     * <p>One label carrying "10 نتيجة، من Amazon Egypt. الأسعار من ..." is reordered by the text engine as a single
     * paragraph: the Latin site name and the digits land in the wrong places and the sentence reads as nonsense. Each
     * run is its own node, so the Arabic runs keep their order and the Latin run keeps its own.
     */
    public static List<String> parts(List<Search.Result> rows, List<String> sites) {
        List<String> out = new ArrayList<String>();
        if (rows == null || rows.isEmpty()) {
            out.add(I18n.t("search.summary.none"));
            return out;
        }
        out.add(I18n.t("search.summary.count", "n", String.valueOf(rows.size())));
        if (sites != null && !sites.isEmpty()) out.add(String.join(", ", sites));
        String rest = tail(rows);
        if (!rest.isEmpty()) out.add(rest);
        return out;
    }

    /** The part of the sentence after the count and the names: what the prices were, or that there were none. */
    private static String tail(List<Search.Result> rows) {
        Map<String, List<Double>> byCurrency = new LinkedHashMap<String, List<Double>>();
        for (Search.Result r : rows) {
            String[] found = amount(r.title + " " + (r.snippet == null ? "" : r.snippet));
            if (found == null) continue;
            List<Double> list = byCurrency.get(found[0]);
            if (list == null) { list = new ArrayList<Double>(); byCurrency.put(found[0], list); }
            list.add(Double.valueOf(found[1]));
        }
        if (byCurrency.isEmpty()) return I18n.t("search.summary.noPrices");
        if (byCurrency.size() > 1) {
            int covered = 0;
            for (List<Double> l : byCurrency.values()) covered += l.size();
            return I18n.t("search.summary.mixed", "k", String.valueOf(covered),
                    "n", String.valueOf(rows.size()));
        }
        String currency = byCurrency.keySet().iterator().next();
        List<Double> values = byCurrency.get(currency);
        double low = values.get(0), high = values.get(0);
        for (double v : values) { low = Math.min(low, v); high = Math.max(high, v); }
        String range = low == high ? money(currency, low)
                : I18n.t("search.summary.range", "low", money(currency, low), "high", money(currency, high));
        return I18n.t("search.summary.prices", "range", range,
                "k", String.valueOf(values.size()), "n", String.valueOf(rows.size()));
    }

    /** The same sentence as one string, for a log line or a test; the window shows {@link #parts} instead. */
    public static String text(List<Search.Result> rows, List<String> sites) {
        return String.join(" ", parts(rows, sites));
    }

    private static String money(String currency, double value) {
        String amount = value == Math.rint(value) ? String.valueOf((long) value)
                : String.format(Locale.ROOT, "%.2f", value);
        return "EGP".equals(currency) ? amount + " EGP" : currency + " " + amount;
    }

    /** The currency and the amount, when the text carries one. */
    static String[] amount(String text) {
        if (text == null) return null;
        Matcher m = AMOUNT.matcher(text);
        while (m.find()) {
            String currency = m.group(1) != null ? m.group(1) : m.group(4);
            String number = m.group(2) != null ? m.group(2) : m.group(3);
            if (currency == null || number == null) continue;
            String clean = number.replace(",", "");
            if (clean.endsWith(".")) clean = clean.substring(0, clean.length() - 1);
            try {
                double v = Double.parseDouble(clean);
                if (v <= 0) continue;
                return new String[]{currency, String.valueOf(v)};
            } catch (NumberFormatException ignored) {
                // A number that is not a number is not a price.
            }
        }
        return null;
    }
}

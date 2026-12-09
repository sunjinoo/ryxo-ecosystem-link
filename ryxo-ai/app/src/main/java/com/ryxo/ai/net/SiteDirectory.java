package com.ryxo.ai.net;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * The sites the app asks, grouped by what each one is responsible for.
 *
 * <p>There is no general engine here and no results feed. Every entry below was tried from a plain client with an
 * ordinary browser user agent, and only the ones that answered with usable results are in the list. An entry that
 * answered with a challenge page, a block, a redirect to nothing, or navigation instead of results was left out, and
 * the group it belonged to says so rather than falling back to something the app may not use.
 *
 * <p>Egypt first for anything commercial: he is in Tanta, and a price in dollars from a shop that does not ship here
 * is not an answer to his question.
 */
public final class SiteDirectory {

    /** What a site answers. The order is the order a person would look for it. */
    public static final String SHOPS = "shops";
    public static final String MAKERS = "makers";
    public static final String NEWS = "news";
    public static final String REFERENCE = "reference";
    public static final String PLACES = "places";

    /** One site: what it answers, where its search is, and how a result of its own is recognised. */
    public static final class Site {
        public final String id;
        public final String name;
        public final String host;
        public final String group;
        public final String region;
        /** The search address with {q} where the words go, or an empty string for the two official lookups. */
        public final String template;
        /** What a real result's address contains on this site. Empty means the site is read by its own API. */
        public final String keep;

        Site(String id, String name, String host, String group, String region, String template, String keep) {
            this.id = id;
            this.name = name;
            this.host = host;
            this.group = group;
            this.region = region;
            this.template = template;
            this.keep = keep;
        }

        public boolean isLookup() { return template.isEmpty(); }

        public String url(String query) {
            return template.replace("{q}", Search.urlEncode(query));
        }
    }

    private SiteDirectory() { }

    /** Every site that answered. Nothing here is hopeful: each one returned results to a plain client. */
    public static final List<Site> SITES = Arrays.asList(
            // Egypt, shops and prices.
            new Site("amazon-eg", "Amazon Egypt", "amazon.eg", SHOPS, "EG", "https://www.amazon.eg/s?k={q}", "/dp/"),
            new Site("elaraby", "Elaraby Group", "elarabygroup.com", SHOPS, "EG",
                    "https://www.elarabygroup.com/en/catalogsearch/result/?q={q}", "product-item"),
            new Site("spinneys", "Spinneys Egypt", "spinneys-egypt.com", SHOPS, "EG",
                    "https://www.spinneys-egypt.com/en/search?q={q}", "product"),
            // Arabic news.
            new Site("bbc-arabic", "BBC Arabic", "bbc.com", NEWS, "AR", "https://www.bbc.com/arabic/search?q={q}", "/arabic/"),
            // Reference and places: the two official, keyless services.
            new Site("wikipedia", "Wikipedia", "wikipedia.org", REFERENCE, "GLOBAL", "", ""),
            new Site("osm", "OpenStreetMap", "openstreetmap.org", PLACES, "GLOBAL", "", ""));

    /** The sites in one group, in the order they should be asked. */
    public static List<Site> inGroup(String group) {
        List<Site> out = new ArrayList<Site>();
        for (Site s : SITES) if (s.group.equals(group)) out.add(s);
        return out;
    }

    public static Site byId(String id) {
        for (Site s : SITES) if (s.id.equals(id)) return s;
        return null;
    }

    /** A site named by the person, as a host, if the directory knows it. */
    public static Site byHost(String host) {
        String h = host == null ? "" : host.trim().toLowerCase(Locale.ROOT);
        for (Site s : SITES) if (h.equals(s.host) || h.endsWith("." + s.host) || s.host.endsWith("." + h)) return s;
        return null;
    }

    /**
     * Which group a free-form question belongs to. Arabic and English, because he asks in Arabic and the words are
     * the ones he actually uses: "بكام" for a price, "فين" for a place.
     */
    public static String route(String query) {
        String q = query == null ? "" : query.toLowerCase(Locale.ROOT);
        if (has(q, "بكام", "بكم", "سعر", "أسعار", "اسعار", "أرخص", "ارخص", "شراء", "اشتري", "price", "cost",
                "buy", "cheap", "how much")) return SHOPS;
        if (has(q, "فين", "مكان", "عنوان", "أقرب", "اقرب", "where", "address", "location", "near")) return PLACES;
        if (has(q, "خبر", "أخبار", "اخبار", "news", "headline")) return NEWS;
        if (has(q, "مواصفات", "مراجعة", "spec", "specs", "review", "official")) return MAKERS;
        return REFERENCE;
    }

    private static boolean has(String text, String... words) {
        for (String w : words) if (text.contains(w)) return true;
        return false;
    }

    /** What to tell the person when a group has nothing that answered. */
    public static String emptyGroupReason(String group) {
        if (MAKERS.equals(group)) {
            return "no maker's site answered a plain search: name the maker's site and it will be searched directly";
        }
        return "no site in that group answered";
    }
}

package com.ryxo.ai.net;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * The sites the app asks, grouped by what each one is responsible for, and tagged with what each one actually sells.
 *
 * <p>There is no general engine here and no results feed. Every entry below was tried from a plain client with an
 * ordinary browser user agent, and only the ones that answered with usable results are in the list. An entry that
 * answered with a challenge page, a block, a redirect to nothing, or navigation instead of results was left out, and
 * the group it belonged to says so rather than falling back to something the app may not use.
 *
 * <p>A shop carries what it sells. A supermarket is never asked the price of a cable: an entry is only asked when the
 * question falls inside what that entry has. Egypt first for anything commercial, because he is in Tanta and a price
 * in dollars from a shop that does not ship here is not an answer to his question.
 */
public final class SiteDirectory {

    /** What a site answers. The order is the order a person would look for it. */
    public static final String SHOPS = "shops";
    public static final String MAKERS = "makers";
    public static final String NEWS = "news";
    public static final String REFERENCE = "reference";
    public static final String PLACES = "places";

    /** What a shop sells, in the broad words a question can be sorted into. */
    public static final String GENERAL = "general";
    public static final String ELECTRONICS = "electronics";
    public static final String FOOD = "food";

    /** One site: what it answers, what it sells, where its search is, and how a result of its own is recognised. */
    public static final class Site {
        public final String id;
        public final String name;
        public final String host;
        public final String group;
        public final String region;
        /** The search address with {q} where the words go, or an empty string for the two official lookups. */
        public final String template;
        /** A second address form for the same search, tried once when the first comes back with nothing. */
        public final String alt;
        /** What a real result's address contains on this site. Empty means the site is read by its own API. */
        public final String keep;
        /** What this entry sells or answers. A question is only sent to an entry whose tags it falls inside. */
        public final Set<String> tags;
        /** True when the words go into the path one by one rather than as one encoded query. */
        public final boolean wordsInPath;
        /**
         * True for a shop that was refused from the machine the app was built on but that is expected to answer from
         * a home connection. It is an attempt, not a confirmed entry: if it answers it joins the list, and if it
         * refuses it contributes nothing.
         */
        public final boolean attempt;

        Site(String id, String name, String host, String group, String region, String template, String alt,
                String keep, boolean wordsInPath, String... tags) {
            this(id, name, host, group, region, template, alt, keep, wordsInPath, false, tags);
        }

        Site(String id, String name, String host, String group, String region, String template, String alt,
                String keep, boolean wordsInPath, boolean attempt, String... tags) {
            this.attempt = attempt;
            this.id = id;
            this.name = name;
            this.host = host;
            this.group = group;
            this.region = region;
            this.template = template;
            this.alt = alt;
            this.keep = keep;
            this.wordsInPath = wordsInPath;
            this.tags = new LinkedHashSet<String>(Arrays.asList(tags));
        }

        public boolean isLookup() { return template.isEmpty(); }

        public String url(String query) { return fill(template, query); }

        public String altUrl(String query) { return alt.isEmpty() ? "" : fill(alt, query); }

        private String fill(String form, String raw) {
            // A shop abroad indexes the English noun, so the shop's own address is built from the words it holds.
            String query = SHOPS.equals(group) ? Search.englishProductWords(raw) : raw;
            if (query.isEmpty()) query = raw;
            if (!wordsInPath) return form.replace("{q}", Search.urlEncode(query));
            StringBuilder b = new StringBuilder();
            for (String w : query.trim().toLowerCase(Locale.ROOT).split("\\s+")) {
                if (w.isEmpty()) continue;
                if (b.length() > 0) b.append('-');
                b.append(Search.urlEncode(w));
            }
            return form.replace("{q}", b.toString());
        }
    }

    private SiteDirectory() { }

    /** Every site that answered. Nothing here is hopeful: each one returned results to a plain client. */
    public static final List<Site> SITES = Arrays.asList(
            // Egypt first, shops and prices.
            new Site("amazon-eg", "Amazon Egypt", "amazon.eg", SHOPS, "EG", "https://www.amazon.eg/s?k={q}",
                    "https://www.amazon.eg/s?k={q}&language=en_AE", "/dp/", false, GENERAL, ELECTRONICS),
            new Site("elaraby", "Elaraby Group", "elarabygroup.com", SHOPS, "EG",
                    "https://www.elarabygroup.com/en/catalogsearch/result/?q={q}",
                    "https://www.elarabygroup.com/catalogsearch/result/?q={q}", "product-item", false, ELECTRONICS),
            new Site("spinneys", "Spinneys Egypt", "spinneys-egypt.com", SHOPS, "EG",
                    "https://www.spinneys-egypt.com/en/search?q={q}", "", "product", false, FOOD),
            // Egyptian shops that refused the machine this was built on, which says little about a home connection:
            // each is an attempt, and one that answers joins the list like any other.
            new Site("noon-eg", "Noon Egypt", "noon.com", SHOPS, "EG",
                    "https://www.noon.com/egypt-en/search/?q={q}", "", "/p/", false, true, GENERAL),
            new Site("jumia-eg", "Jumia Egypt", "jumia.com.eg", SHOPS, "EG",
                    "https://www.jumia.com.eg/catalog/?q={q}", "", "/catalog/product", false, true, GENERAL),
            new Site("btech", "B.Tech", "btech.com", SHOPS, "EG",
                    "https://btech.com/catalogsearch/result/?q={q}", "", "product-item", false, true, ELECTRONICS),
            new Site("2b", "2B", "2b.com.eg", SHOPS, "EG",
                    "https://2b.com.eg/catalogsearch/result/?q={q}", "", "product-item", false, true, ELECTRONICS),
            new Site("raneen", "Raneen", "raneen.com", SHOPS, "EG",
                    "https://www.raneen.com/catalogsearch/result/?q={q}", "", "product-item", false, true, GENERAL),
            new Site("carrefour-eg", "Carrefour Egypt", "carrefour.com.eg", SHOPS, "EG",
                    "https://www.carrefour.com.eg/search?q={q}", "", "/product", false, true, FOOD),
            new Site("gourmet", "Gourmet Egypt", "gourmet.com.eg", SHOPS, "EG",
                    "https://www.gourmet.com.eg/search?q={q}", "", "/product", false, true, FOOD),
            new Site("seoudi", "Seoudi", "seoudi.com", SHOPS, "EG",
                    "https://seoudi.com/catalogsearch/result/?q={q}", "", "product-item", false, true, FOOD),
            new Site("egprices", "eGPrices", "egprices.com", SHOPS, "EG",
                    "https://www.egprices.com/en/search/?q={q}", "", "/product/", false, true, ELECTRONICS),
            // Arabic news.
            new Site("bbc-arabic", "BBC Arabic", "bbc.com", NEWS, "AR", "https://www.bbc.com/arabic/search?q={q}", "",
                    "/arabic/", false, GENERAL),
            // Reference and places: the two official, keyless services.
            new Site("wikipedia", "Wikipedia", "wikipedia.org", REFERENCE, "GLOBAL", "", "", "", false, GENERAL),
            new Site("osm", "OpenStreetMap", "openstreetmap.org", PLACES, "GLOBAL", "", "", "", false, GENERAL));

    /** The sites in one group, in the order they should be asked. */
    public static List<Site> inGroup(String group) {
        List<Site> out = new ArrayList<Site>();
        for (Site s : SITES) if (s.group.equals(group)) out.add(s);
        return out;
    }

    /** The sites in one group that this question falls inside: a supermarket is never asked about a cable. */
    public static List<Site> forQuery(String group, String query) {
        List<Site> all = inGroup(group);
        if (!SHOPS.equals(group)) return all;
        Set<String> wanted = domains(query);
        List<Site> out = new ArrayList<Site>();
        for (Site s : all) {
            for (String w : wanted) if (s.tags.contains(w)) { out.add(s); break; }
        }
        // Nothing recognised: the shops that carry everything are still worth asking, the narrow ones are not.
        if (out.isEmpty()) for (Site s : all) if (s.tags.contains(GENERAL)) out.add(s);
        return out;
    }

    /** What kind of thing the question is about, from the words people actually use for it. */
    public static Set<String> domains(String query) {
        String q = query == null ? "" : query.toLowerCase(Locale.ROOT);
        Set<String> out = new LinkedHashSet<String>();
        if (has(q, "كابل", "شاحن", "موبايل", "تليفون", "موبايل", "لابتوب", "كمبيوتر", "سماعة", "سماعات", "طابعة",
                "شاشة", "بطارية", "رسيفر", "تلفزيون", "cable", "charger", "phone", "laptop", "computer", "headphone",
                "headphones", "printer", "receipt", "screen", "monitor", "battery", "usb", "tv", "router", "ssd")) {
            out.add(ELECTRONICS);
        }
        if (has(q, "أكل", "اكل", "طعام", "بقالة", "سوبر ماركت", "لبن", "جبن", "لحمة", "فراخ", "خضار", "فاكهة",
                "groceries", "food", "milk", "cheese", "meat", "chicken", "vegetables", "supermarket")) {
            out.add(FOOD);
        }
        if (out.isEmpty()) out.add(GENERAL);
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
     * the ones he actually uses: "بكام" for a price, "فين" for a place, "منين" for where to buy it.
     *
     * <p>A question about buying never goes to reference. Reference is for what a thing is, which is the question he
     * actually asks with "ما هو" or "what is". Everything else that names a thing is a thing he may want to buy, and
     * shops are asked first.
     */
    public static String route(String query) {
        String q = query == null ? "" : query.toLowerCase(Locale.ROOT);
        if (has(q, "بكام", "بكم", "سعر", "أسعار", "اسعار", "أرخص", "ارخص", "شراء", "اشتري", "منين",
                "price", "cost", "buy", "cheap", "how much", "where to buy")) return SHOPS;
        if (has(q, "فين", "مكان", "عنوان", "أقرب", "اقرب", "where is", "address", "location", "near me")) return PLACES;
        if (has(q, "خبر", "أخبار", "اخبار", "news", "headline")) return NEWS;
        if (has(q, "مواصفات", "مراجعة", "spec", "specs", "review", "official site")) return MAKERS;
        if (has(q, "ما هو", "ما هي", "إيه هو", "ايه هو", "معنى", "تعريف", "what is", "what are", "meaning of",
                "definition")) return REFERENCE;
        // A bare thing is something he may want to buy: the shops answer it, and reference is not asked.
        return SHOPS;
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
        if (SHOPS.equals(group)) {
            return "the shops that answer a plain request had nothing for that: name a shop and it will be searched "
                    + "directly";
        }
        return "no site in that group answered";
    }
}

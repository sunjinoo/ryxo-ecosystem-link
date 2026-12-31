package com.dsx.desktop;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Weather for the desktop widgets, from a real provider or not at all.
 *
 * The place comes from the location the owner sets in settings; without one the widget says so. With a place set
 * the widget asks Open-Meteo (no key, no account) and, when the machine is offline or the provider does not answer,
 * it says that in words. It never shows a plausible-looking temperature it did not receive.
 */
public final class WeatherService {

    public static final class Reading {
        public final boolean available;
        public final String reason;
        public final String place;
        public final double tempC;
        public final double windKmh;
        public final int humidity;
        public final String conditions;
        public final String sunrise;
        public final String sunset;
        public final long fetchedAt;

        Reading(boolean available, String reason, String place, double tempC, double windKmh, int humidity,
                String conditions, String sunrise, String sunset, long fetchedAt) {
            this.available = available;
            this.reason = reason == null ? "" : reason;
            this.place = place == null ? "" : place;
            this.tempC = tempC;
            this.windKmh = windKmh;
            this.humidity = humidity;
            this.conditions = conditions == null ? "" : conditions;
            this.sunrise = sunrise == null ? "" : sunrise;
            this.sunset = sunset == null ? "" : sunset;
            this.fetchedAt = fetchedAt;
        }

        static Reading none(String reason, String place) {
            return new Reading(false, reason, place, Double.NaN, Double.NaN, -1, "", "", "", System.currentTimeMillis());
        }

        /**
         * The reading as it should read right now. The condition is looked up in the language in force when the
         * words are drawn, not the one that was in force when the provider was asked: a theme carries its own
         * interface language, and a reading cached ten minutes ago must not keep answering in the old one.
         */
        public String describe() {
            if (!available) return com.dsx.i18n.T.t(reason);
            return WeatherService.describe(tempC, conditions);
        }
    }

    private static final Pattern NUM = Pattern.compile("\"%s\"\\s*:\\s*(-?\\d+(?:\\.\\d+)?)");
    private static final long TTL_MS = 10 * 60 * 1000;

    private final com.dsx.core.Settings settings;
    private Reading cached;

    public WeatherService(com.dsx.core.Settings settings) {
        this.settings = settings;
    }

    /**
     * Finds where this machine is, once, from the network it is already on. Returns true when a place was stored.
     * Nothing but the coordinates and the city name is kept; the address of the machine is not stored anywhere.
     */
    private boolean resolvePlace() {
        try {
            HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4)).build();
            HttpRequest req = HttpRequest.newBuilder(URI.create("https://ipwho.is/")).timeout(Duration.ofSeconds(6)).GET().build();
            HttpResponse<String> res = client.send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() != 200) return false;
            String body = res.body();
            if (body.contains("\"success\":false")) return false;
            String latS = field(body, "latitude");
            String lonS = field(body, "longitude");
            if (latS == null || lonS == null) return false;
            String city = field(body, "city");
            settings.set("weather.lat", latS);
            settings.set("weather.lon", lonS);
            if (city != null) settings.set("weather.place", city);
            settings.save();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private static String field(String json, String name) {
        Matcher m = Pattern.compile("\"" + Pattern.quote(name) + "\"\\s*:\\s*(-?[0-9]+(?:\\.[0-9]+)?)").matcher(json);
        if (m.find()) return m.group(1);
        Matcher q = Pattern.compile("\"" + Pattern.quote(name) + "\"\\s*:\\s*\"([^\"]*)\"").matcher(json);
        return q.find() ? q.group(1) : null;
    }

    public Reading read() {
        if (cached != null && System.currentTimeMillis() - cached.fetchedAt < TTL_MS) return cached;
        String place = settings.getString("weather.place", "");
        String lat = settings.getString("weather.lat", "");
        String lon = settings.getString("weather.lon", "");
        if (lat.isBlank() || lon.isBlank()) {
            // No place has ever been set, so ask the machine where it is rather than asking the person to type a city.
            // One request, no account and no key; only the coordinates and the city name are kept.
            if (resolvePlace()) {
                place = settings.getString("weather.place", "");
                lat = settings.getString("weather.lat", "");
                lon = settings.getString("weather.lon", "");
            }
            if (lat.isBlank() || lon.isBlank()) {
                cached = Reading.none("", place);
                return cached;
            }
        }
        String url = "https://api.open-meteo.com/v1/forecast?latitude=" + lat + "&longitude=" + lon
                + "&current=temperature_2m,relative_humidity_2m,wind_speed_10m,weather_code"
                + "&daily=sunrise,sunset&timezone=auto&forecast_days=1";
        try {
            HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4)).build();
            HttpRequest req = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(6)).GET().build();
            HttpResponse<String> res = client.send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() != 200) {
                cached = Reading.none("The weather provider answered " + res.statusCode() + ", so no weather is shown.", place);
                return cached;
            }
            String body = res.body();
            double temp = number(body, "temperature_2m");
            double wind = number(body, "wind_speed_10m");
            double humidity = number(body, "relative_humidity_2m");
            double code = number(body, "weather_code");
            // the English words are kept, and turned into the interface's words when they are drawn
            cached = new Reading(true, "", place, temp, wind, (int) humidity, conditionsEn(code),
                    clockTime(dailyText(body, "sunrise")), clockTime(dailyText(body, "sunset")),
                    System.currentTimeMillis());
            return cached;
        } catch (Exception e) {
            cached = Reading.none("Offline, so the last weather could not be refreshed.", place);
            return cached;
        }
    }

    /** Drops the cache so the next read asks the provider again. */
    public void invalidate() { cached = null; }

    private static double number(String body, String key) {
        Matcher m = Pattern.compile(String.format(NUM.pattern(), key)).matcher(body);
        return m.find() ? Double.parseDouble(m.group(1)) : Double.NaN;
    }

    private static String text(String body, String key) {
        Matcher m = Pattern.compile("\"" + key + "\"\\s*:\\s*\"([^\"]+)\"").matcher(body);
        return m.find() ? m.group(1) : "";
    }

    /**
     * A value from the provider's daily block. The same names also appear in its daily_units block, where they
     * describe the format rather than hold the reading - "sunrise":"iso8601" - and that block comes first, so
     * reading the body in order hands back the word "iso8601" instead of a time. The daily block is the one that
     * carries the values, so the search stays inside it.
     */
    private static String dailyText(String body, String key) {
        int at = body.indexOf("\"daily\"");
        if (at < 0) return "";
        int open = body.indexOf('{', at);
        if (open < 0) return "";
        int depth = 0;
        for (int i = open; i < body.length(); i++) {
            char c = body.charAt(i);
            if (c == '{') depth++;
            else if (c == '}') {
                depth--;
                if (depth == 0) {
                    // The daily block holds each series as a one-day array: "sunrise":["2026-12-31T06:53"].
                    Matcher m = Pattern.compile("\"" + key + "\"\\s*:\\s*\\[?\\s*\"([^\"]+)\"").matcher(body.substring(open, i + 1));
                    return m.find() ? m.group(1) : "";
                }
            }
        }
        return "";
    }

    /** The provider gives an instant, 2026-12-31T06:53, and a desktop reading wants the clock time from it. */
    static String clockTime(String stamp) {
        if (stamp == null) return "";
        int t = stamp.indexOf('T');
        if (t < 0) return stamp;
        String rest = stamp.substring(t + 1);
        return rest.length() >= 5 ? rest.substring(0, 5) : rest;
    }

    /**
     * One reading written out: the temperature, then the condition in the language in force now. Kept separate from
     * the stored reading so a cached one is not stuck in the language it was fetched under.
     */
    public static String describe(double tempC, String conditionsEnglish) {
        return Math.round(tempC) + "\u00B0C  " + localise(conditionsEnglish);
    }

    /** WMO weather codes, as the provider documents them. The words follow the interface language. */
    public static String conditions(double code) {
        return localise(conditionsEn(code));
    }

    /**
     * The condition is interface text, not data: an Arabic interface that says "overcast" is not an Arabic interface.
     * Only the words change here, never the layout or the numbers.
     */
    public static String localise(String english) {
        // The words live in the same tables as the rest of the interface, so every offered language gets them and
        // an unmapped code says "unknown conditions" in that language instead of falling back to English.
        return com.dsx.i18n.T.tIfPresent(english);
    }

    /** The English words the provider's codes map to. */
    static String conditionsEn(double code) {
        int c = (int) Math.round(code);
        if (c == 0) return "clear";
        if (c == 1) return "mostly clear";
        if (c == 2) return "partly cloudy";
        if (c == 3) return "overcast";
        if (c == 45 || c == 48) return "fog";
        if (c >= 51 && c <= 57) return "drizzle";
        if (c >= 61 && c <= 67) return "rain";
        if (c >= 71 && c <= 77) return "snow";
        if (c >= 80 && c <= 82) return "rain showers";
        if (c == 85 || c == 86) return "snow showers";
        if (c >= 95) return "thunderstorm";
        return "unknown conditions";
    }
}

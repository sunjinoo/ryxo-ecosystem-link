package com.dsx.core;

import java.util.*;

/** Minimal dependency-free JSON reader/writer. Objects become LinkedHashMap, arrays ArrayList, numbers Double. */
public final class Json {
    private final String s;
    private int i;

    private boolean strict;

    private Json(String s) { this.s = s; }

    private Json(String s, boolean strict) { this.s = s; this.strict = strict; }

    public static Object parse(String text) { Json p = new Json(text == null ? "" : text); p.ws(); return p.value(); }

    /**
     * Parses a file the user chose, where a half-written or hand-edited file must be refused rather than read as
     * whatever could be understood before the damage. The lenient parser above stays as it is for stored settings.
     */
    public static Object parseStrict(String text) {
        if (text == null || text.trim().isEmpty()) throw new IllegalArgumentException("the file is empty");
        Json p = new Json(text, true);
        p.ws();
        Object v = p.value();
        p.ws();
        if (p.i < p.s.length()) throw new IllegalArgumentException("the file holds more than one value");
        if (v == null) throw new IllegalArgumentException("the file holds no JSON value");
        return v;
    }

    @SuppressWarnings("unchecked")
    public static Map<String, Object> parseObjectStrict(String text) {
        Object o = parseStrict(text);
        if (!(o instanceof Map)) {
            throw new IllegalArgumentException("the file holds "
                    + (o instanceof List ? "a list" : "a single value") + " where an object belongs");
        }
        return (Map<String, Object>) o;
    }

    @SuppressWarnings("unchecked")
    public static List<Object> parseArrayStrict(String text) {
        Object o = parseStrict(text);
        if (!(o instanceof List)) {
            throw new IllegalArgumentException("the file holds "
                    + (o instanceof Map ? "an object" : "a single value") + " where a list belongs");
        }
        return (List<Object>) o;
    }

    @SuppressWarnings("unchecked")
    public static Map<String, Object> parseObject(String text) {
        Object o = parse(text);
        return o instanceof Map ? (Map<String, Object>) o : new LinkedHashMap<>();
    }

    @SuppressWarnings("unchecked")
    public static List<Object> parseArray(String text) {
        Object o = parse(text);
        return o instanceof List ? (List<Object>) o : new ArrayList<>();
    }

    private void ws() { while (i < s.length() && Character.isWhitespace(s.charAt(i))) i++; }

    private Object value() {
        ws();
        if (i >= s.length()) return null;
        char c = s.charAt(i);
        if (c == '{') return obj();
        if (c == '[') return arr();
        if (c == '"') return str();
        if (c == 't') { literal("true"); return Boolean.TRUE; }
        if (c == 'f') { literal("false"); return Boolean.FALSE; }
        if (c == 'n') { literal("null"); return null; }
        return num();
    }

    private void literal(String word) {
        if (strict && !s.startsWith(word, i)) {
            throw new IllegalArgumentException("the file is not valid JSON at position " + i);
        }
        i += word.length();
    }

    private Map<String, Object> obj() {
        Map<String, Object> m = new LinkedHashMap<>();
        i++; ws();
        if (i < s.length() && s.charAt(i) == '}') { i++; return m; }
        while (i < s.length()) {
            ws();
            String k = str();
            ws();
            if (i < s.length() && s.charAt(i) == ':') i++;
            m.put(k, value());
            ws();
            if (i < s.length() && s.charAt(i) == ',') { i++; continue; }
            if (i < s.length() && s.charAt(i) == '}') { i++; return m; }
            break;
        }
        if (strict) throw new IllegalArgumentException("the file ends inside an object");
        return m;
    }

    private List<Object> arr() {
        List<Object> l = new ArrayList<>();
        i++; ws();
        if (i < s.length() && s.charAt(i) == ']') { i++; return l; }
        while (i < s.length()) {
            l.add(value());
            ws();
            if (i < s.length() && s.charAt(i) == ',') { i++; continue; }
            if (i < s.length() && s.charAt(i) == ']') { i++; return l; }
            break;
        }
        if (strict) throw new IllegalArgumentException("the file ends inside a list");
        return l;
    }

    private String str() {
        StringBuilder b = new StringBuilder();
        ws();
        if (i < s.length() && s.charAt(i) == '"') i++;
        else if (strict) throw new IllegalArgumentException("the file is not valid JSON at position " + i);
        boolean closed = false;
        while (i < s.length()) {
            char c = s.charAt(i++);
            if (c == '"') { closed = true; break; }
            if (c == '\\') {
                char e = s.charAt(i++);
                switch (e) {
                    case 'n': b.append('\n'); break;
                    case 't': b.append('\t'); break;
                    case 'r': b.append('\r'); break;
                    case 'b': b.append('\b'); break;
                    case 'f': b.append('\f'); break;
                    case 'u': b.append((char) Integer.parseInt(s.substring(i, i + 4), 16)); i += 4; break;
                    default: b.append(e);
                }
            } else b.append(c);
        }
        if (strict && !closed) throw new IllegalArgumentException("the file ends inside a quoted value");
        return b.toString();
    }

    private Object num() {
        int st = i;
        while (i < s.length() && "+-0123456789.eE".indexOf(s.charAt(i)) >= 0) i++;
        if (st == i) {
            if (strict) throw new IllegalArgumentException("the file is not valid JSON at position " + i);
            i++;
            return null;
        }
        try { return Double.valueOf(s.substring(st, i)); } catch (Exception e) { return null; }
    }

    public static String write(Object o) { StringBuilder b = new StringBuilder(); write(o, b, 0); return b.toString(); }

    private static void indent(StringBuilder b, int n) { for (int k = 0; k < n; k++) b.append("  "); }

    @SuppressWarnings("unchecked")
    private static void write(Object o, StringBuilder b, int lvl) {
        if (o == null) { b.append("null"); return; }
        if (o instanceof Map) {
            Map<String, Object> m = (Map<String, Object>) o;
            if (m.isEmpty()) { b.append("{}"); return; }
            b.append("{\n");
            int n = 0;
            for (Map.Entry<String, Object> e : m.entrySet()) {
                indent(b, lvl + 1);
                b.append(quote(e.getKey())).append(": ");
                write(e.getValue(), b, lvl + 1);
                if (++n < m.size()) b.append(',');
                b.append('\n');
            }
            indent(b, lvl); b.append('}');
            return;
        }
        if (o instanceof List) {
            List<Object> l = (List<Object>) o;
            if (l.isEmpty()) { b.append("[]"); return; }
            b.append("[\n");
            for (int k = 0; k < l.size(); k++) {
                indent(b, lvl + 1);
                write(l.get(k), b, lvl + 1);
                if (k < l.size() - 1) b.append(',');
                b.append('\n');
            }
            indent(b, lvl); b.append(']');
            return;
        }
        if (o instanceof Number) {
            double d = ((Number) o).doubleValue();
            if (d == Math.rint(d) && !Double.isInfinite(d) && Math.abs(d) < 1e15) b.append((long) d);
            else b.append(d);
            return;
        }
        if (o instanceof Boolean) { b.append(o.toString()); return; }
        b.append(quote(o.toString()));
    }

    public static String quote(String v) {
        StringBuilder b = new StringBuilder("\"");
        for (int k = 0; k < v.length(); k++) {
            char c = v.charAt(k);
            switch (c) {
                case '"': b.append("\\\""); break;
                case '\\': b.append("\\\\"); break;
                case '\n': b.append("\\n"); break;
                case '\r': b.append("\\r"); break;
                case '\t': b.append("\\t"); break;
                default:
                    if (c < 0x20) b.append(String.format("\\u%04x", (int) c));
                    else b.append(c);
            }
        }
        return b.append('"').toString();
    }

    // ---- typed helpers ----
    @SuppressWarnings("unchecked")
    public static Map<String, Object> obj(Map<String, Object> m, String k) {
        Object v = m == null ? null : m.get(k);
        return v instanceof Map ? (Map<String, Object>) v : new LinkedHashMap<>();
    }

    @SuppressWarnings("unchecked")
    public static List<Object> list(Map<String, Object> m, String k) {
        Object v = m == null ? null : m.get(k);
        return v instanceof List ? (List<Object>) v : new ArrayList<>();
    }

    public static String str(Map<String, Object> m, String k, String def) {
        Object v = m == null ? null : m.get(k);
        return v instanceof String ? (String) v : def;
    }

    public static double dbl(Map<String, Object> m, String k, double def) {
        Object v = m == null ? null : m.get(k);
        if (v instanceof Number) return ((Number) v).doubleValue();
        if (v instanceof String) { try { return Double.parseDouble((String) v); } catch (Exception ignored) { } }
        return def;
    }

    public static int i(Map<String, Object> m, String k, int def) { return (int) Math.round(dbl(m, k, def)); }

    public static boolean bool(Map<String, Object> m, String k, boolean def) {
        Object v = m == null ? null : m.get(k);
        if (v instanceof Boolean) return (Boolean) v;
        if (v instanceof String) return Boolean.parseBoolean((String) v);
        return def;
    }
}

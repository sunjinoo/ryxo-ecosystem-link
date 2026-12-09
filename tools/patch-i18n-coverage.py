import re

p = 'app/src/main/java/com/dsx/i18n/I18n.java'
s = open(p, encoding='utf-8').read()

old_cov = '''    public static String coverage() {
        int total = LANGS.get("en").strings.size();
        int done = 0;
        for (String k : LANGS.get("en").strings.keySet()) {
            String v = active().strings.get(k);
            if (v != null && !v.isBlank()) done++;
        }
        return done + "/" + total + " interface strings translated";
    }'''
new_cov = '''    public static String coverage() {
        int total = LANGS.get("en").strings.size();
        int done = 0;
        for (String k : LANGS.get("en").strings.keySet()) {
            String v = active().strings.get(k);
            if (v != null && !v.isBlank()) done++;
        }
        int table = T.size();
        String gap = missing().isEmpty() ? "" : ", " + missing().size() + " still fall back to English";
        return done + "/" + total + " interface keys and " + table + " content strings in " + active().name + gap;
    }

    /**
     * Keys the active language cannot answer, in the order they were asked for. A language ships complete or
     * it does not ship, so this list is a defect report rather than something the interface relies on.
     */
    private static final java.util.LinkedHashSet<String> missingKeys = new java.util.LinkedHashSet<>();

    public static List<String> missing() { return new java.util.ArrayList<>(missingKeys); }

    public static void noteMissing(String key) {
        if (!"en".equals(current)) missingKeys.add(key);
    }'''
if old_cov in s:
    s = s.replace(old_cov, new_cov)
else:
    print('coverage body not found')

old_set = '''    public static void set(String code) {
        if (!LANGS.containsKey(code)) code = "en";'''
new_set = '''    public static void set(String code) {
        if (!LANGS.containsKey(code)) {
            Log.warn("saved language '" + code + "' is not available in this build; using English");
            fallbackNote = "The saved language (" + code + ") is not in this build, so English is in use.";
            code = "en";
        } else if (!code.equals(current)) {
            fallbackNote = null;
        }'''
if old_set in s:
    s = s.replace(old_set, new_set)
else:
    print('set() head not found')

old_field = '    private static String current = "en";'
new_field = '''    private static String current = "en";
    /** Set when a saved value could not be restored, so the interface can say so instead of resetting silently. */
    private static String fallbackNote;
    public static String fallbackNote() { return fallbackNote; }'''
if old_field in s and 'fallbackNote' not in s:
    s = s.replace(old_field, new_field)

open(p, 'w', encoding='utf-8').write(s)

p = 'app/src/main/java/com/dsx/i18n/T.java'
s = open(p, encoding='utf-8').read()
if 'public static int size()' not in s:
    s = s.replace('    private T() { }',
                  '    private T() { }\n\n    /** How many content strings the table holds, for the honest coverage line in Settings. */\n    public static int size() { ensure(); return table.size(); }')
    open(p, 'w', encoding='utf-8').write(s)
print('done')

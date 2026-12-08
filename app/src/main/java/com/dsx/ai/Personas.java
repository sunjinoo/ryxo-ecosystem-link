package com.dsx.ai;

import com.dsx.core.Json;
import com.dsx.core.Log;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The assistant's personas, their wake words and the languages it can speak, kept in a file rather than in the
 * code. Three personas and two languages are written on first run as a starting point; the file is the truth, so
 * more personas and more languages can be added without rebuilding the application.
 */
public final class Personas {

    public static final class Persona {
        public String id = "";
        public String name = "";
        public String wakeWord = "";
        public String voiceGender = "";
        public String voiceProfile = "";
        public String language = "";
        public String description = "";

        public Map<String, Object> toMap() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", id); m.put("name", name); m.put("wakeWord", wakeWord);
            m.put("voiceGender", voiceGender); m.put("voiceProfile", voiceProfile);
            m.put("language", language); m.put("description", description);
            return m;
        }

        @SuppressWarnings("unchecked")
        static Persona fromMap(Map<String, Object> m) {
            Persona p = new Persona();
            p.id = Json.str(m, "id", "");
            p.name = Json.str(m, "name", "");
            p.wakeWord = Json.str(m, "wakeWord", p.name);
            p.voiceGender = Json.str(m, "voiceGender", "");
            p.voiceProfile = Json.str(m, "voiceProfile", "");
            p.language = Json.str(m, "language", "");
            p.description = Json.str(m, "description", "");
            return p;
        }

        public String line() {
            return name + " - wake word \"" + wakeWord + "\", " + voiceGender + " voice, " + language;
        }
    }

    public static final class Language {
        public final String id;
        public final String name;
        public final String nativeName;
        Language(String id, String name, String nativeName) {
            this.id = id; this.name = name; this.nativeName = nativeName;
        }
        public String line() { return name + " (" + nativeName + ")"; }
    }

    private final Path file;

    public Personas(Path file) {
        this.file = file;
    }

    public Path file() { return file; }

    /** Creates the file with the starting personas and languages if it is not there yet. */
    public void ensureDefaults() {
        if (Files.exists(file)) return;
        Map<String, Object> root = new LinkedHashMap<>();
        List<Object> personas = new ArrayList<>();
        personas.add(persona("admin", "Admin", "Admin", "neutral", "default", "ar-EG",
                "The third persona: neutral voice, answers as the system itself."));
        personas.add(persona("lisa", "Lisa", "Lisa", "female", "lisa-natural", "ar-EG",
                "The female persona."));
        personas.add(persona("alex", "Alex", "Alex", "male", "alex-calm", "ar-EG",
                "The male persona."));
        root.put("personas", personas);
        List<Object> langs = new ArrayList<>();
        langs.add(lang("ar-EG", "Egyptian Arabic", "العامية المصرية"));
        langs.add(lang("en", "English", "English"));
        root.put("languages", langs);
        root.put("activePersona", "lisa");
        root.put("activeLanguage", "ar-EG");
        write(root);
        Log.info("personas file created at " + file);
    }

    private static Map<String, Object> persona(String id, String name, String wake, String gender, String profile,
                                               String language, String description) {
        Persona p = new Persona();
        p.id = id; p.name = name; p.wakeWord = wake; p.voiceGender = gender;
        p.voiceProfile = profile; p.language = language; p.description = description;
        return p.toMap();
    }

    private static Map<String, Object> lang(String id, String name, String nativeName) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id); m.put("name", name); m.put("nativeName", nativeName);
        return m;
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> raw() {
        try {
            if (!Files.exists(file)) return new LinkedHashMap<>();
            Object parsed = Json.parse(Files.readString(file, StandardCharsets.UTF_8));
            if (parsed instanceof Map) return (Map<String, Object>) parsed;
        } catch (Exception e) {
            Log.warn("personas could not be read: " + Log.describe(e));
        }
        return new LinkedHashMap<>();
    }

    private void write(Map<String, Object> root) {
        try {
            if (file.getParent() != null) Files.createDirectories(file.getParent());
            Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
            Files.writeString(tmp, Json.write(root), StandardCharsets.UTF_8);
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception e) {
            Log.error("personas could not be written", e);
        }
    }

    @SuppressWarnings("unchecked")
    public List<Persona> list() {
        List<Persona> out = new ArrayList<>();
        Object v = raw().get("personas");
        if (v instanceof List) for (Object o : (List<Object>) v) if (o instanceof Map) out.add(Persona.fromMap((Map<String, Object>) o));
        return out;
    }

    @SuppressWarnings("unchecked")
    public List<Language> languages() {
        List<Language> out = new ArrayList<>();
        Object v = raw().get("languages");
        if (v instanceof List) {
            for (Object o : (List<Object>) v) {
                if (o instanceof Map) {
                    Map<String, Object> m = (Map<String, Object>) o;
                    out.add(new Language(Json.str(m, "id", ""), Json.str(m, "name", ""), Json.str(m, "nativeName", "")));
                }
            }
        }
        return out;
    }

    public String activePersonaId() { return Json.str(raw(), "activePersona", list().isEmpty() ? "" : list().get(0).id); }

    public Persona active() {
        String id = activePersonaId();
        for (Persona p : list()) if (p.id.equals(id)) return p;
        List<Persona> all = list();
        return all.isEmpty() ? null : all.get(0);
    }

    public void setActivePersona(String id) {
        Map<String, Object> root = raw();
        root.put("activePersona", id);
        write(root);
    }

    public String activeLanguageId() { return Json.str(raw(), "activeLanguage", languages().isEmpty() ? "" : languages().get(0).id); }

    public void setActiveLanguage(String id) {
        Map<String, Object> root = raw();
        root.put("activeLanguage", id);
        write(root);
    }

    /** Adds a persona. Nothing is limited to the three that ship. */
    public Persona add(String name, String wakeWord, String gender, String voiceProfile, String language) {
        String id = name == null || name.isBlank() ? "persona-" + System.currentTimeMillis()
                : name.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9]+", "-");
        Persona p = new Persona();
        p.id = id;
        p.name = name == null ? "" : name.trim();
        p.wakeWord = wakeWord == null || wakeWord.isBlank() ? p.name : wakeWord.trim();
        p.voiceGender = gender;
        p.voiceProfile = voiceProfile;
        p.language = language;
        p.description = "";
        Map<String, Object> root = raw();
        @SuppressWarnings("unchecked")
        List<Object> existing = root.get("personas") instanceof List ? (List<Object>) root.get("personas") : new ArrayList<>();
        existing.add(p.toMap());
        root.put("personas", existing);
        write(root);
        return p;
    }

    /** Adds a language. The list is data, so a new language needs no rebuild. */
    public void addLanguage(String id, String name, String nativeName) {
        Map<String, Object> root = raw();
        @SuppressWarnings("unchecked")
        List<Object> existing = root.get("languages") instanceof List ? (List<Object>) root.get("languages") : new ArrayList<>();
        existing.add(lang(id, name, nativeName));
        root.put("languages", existing);
        write(root);
    }

    public boolean remove(String id) {
        Map<String, Object> root = raw();
        @SuppressWarnings("unchecked")
        List<Object> existing = root.get("personas") instanceof List ? (List<Object>) root.get("personas") : new ArrayList<>();
        for (int i = 0; i < existing.size(); i++) {
            if (existing.get(i) instanceof Map && id.equals(Json.str((Map<String, Object>) existing.get(i), "id", ""))) {
                existing.remove(i);
                root.put("personas", existing);
                write(root);
                return true;
            }
        }
        return false;
    }
}

package com.ryxo.ai.docs;

import com.ryxo.ai.core.Json;
import com.ryxo.ai.core.Util;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** One note: a title, sections with headings, and tags. Saved as JSON, one file per note. */
public final class Note {

    /** A heading and what is under it. A note with one empty section is still a note. */
    public static final class Section {
        public String heading;
        public String body;

        public Section(String heading, String body) {
            this.heading = heading == null ? "" : heading;
            this.body = body == null ? "" : body;
        }
    }

    public String id;
    public String title;
    public String created;
    public String updated;
    public final List<Section> sections = new ArrayList<Section>();
    public final List<String> tags = new ArrayList<String>();

    public Note(String id, String title) {
        this.id = id;
        this.title = title == null ? "" : title.trim();
        this.created = Util.nowIso();
        this.updated = this.created;
        this.sections.add(new Section("", ""));
    }

    public Note touch() {
        this.updated = Util.nowIso();
        return this;
    }

    /** Everything a search looks at: the title, the headings, the text and the tags. */
    public String haystack() {
        StringBuilder b = new StringBuilder(title).append(' ');
        for (Section s : sections) b.append(s.heading).append(' ').append(s.body).append(' ');
        for (String t : tags) b.append(t).append(' ');
        return b.toString().toLowerCase(java.util.Locale.ROOT);
    }

    /** The note as a markdown file: a title, then each heading and its text, then the tags. */
    public String asMarkdown() {
        StringBuilder b = new StringBuilder("# ").append(title.isEmpty() ? "Note" : title).append("\n\n");
        for (Section s : sections) {
            if (!s.heading.trim().isEmpty()) b.append("## ").append(s.heading.trim()).append("\n\n");
            if (!s.body.trim().isEmpty()) b.append(s.body.trim()).append("\n\n");
        }
        if (!tags.isEmpty()) {
            b.append("tags: ");
            for (int i = 0; i < tags.size(); i++) b.append(i == 0 ? "" : ", ").append(tags.get(i));
            b.append("\n");
        }
        return b.toString();
    }

    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        m.put("id", id);
        m.put("title", title);
        m.put("created", created);
        m.put("updated", updated);
        List<Object> secs = new ArrayList<Object>();
        for (Section s : sections) {
            Map<String, Object> one = new LinkedHashMap<String, Object>();
            one.put("heading", s.heading);
            one.put("body", s.body);
            secs.add(one);
        }
        m.put("sections", secs);
        m.put("tags", new ArrayList<Object>(tags));
        return m;
    }

    public static Note fromMap(Map<String, Object> m) {
        Note n = new Note(Json.str(m.get("id"), Util.shortId()), Json.str(m.get("title"), ""));
        n.created = Json.str(m.get("created"), n.created);
        n.updated = Json.str(m.get("updated"), n.updated);
        n.sections.clear();
        Object secs = m.get("sections");
        if (secs instanceof List<?> list) {
            for (Object o : list) {
                if (o instanceof Map<?, ?> mm) {
                    n.sections.add(new Section(Json.str(mm.get("heading"), ""), Json.str(mm.get("body"), "")));
                }
            }
        }
        if (n.sections.isEmpty()) n.sections.add(new Section("", ""));
        Object tags = m.get("tags");
        if (tags instanceof List<?> list) {
            for (Object o : list) if (o != null) n.tags.add(String.valueOf(o));
        }
        return n;
    }
}

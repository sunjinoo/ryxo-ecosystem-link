package com.dsx.core;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/** In-app notification centre. Every entry is something the app actually did or observed. */
public final class Notifications {
    public enum Kind { INFO, SUCCESS, WARN, ERROR }

    public static final class Note {
        public final LocalDateTime at;
        public final Kind kind;
        public final String title;
        public final String text;
        public boolean read;
        public Note(Kind kind, String title, String text) {
            this.at = LocalDateTime.now(); this.kind = kind; this.title = title; this.text = text;
        }
    }

    private final LinkedList<Note> notes = new LinkedList<>();
    private final List<Consumer<Note>> listeners = new CopyOnWriteArrayList<>();

    public void add(Kind kind, String title, String text) {
        // Toasts are written where the action happens; translating here keeps that call site readable and leaves
        // sentences the app builds at runtime (a file name, a count) exactly as they were written.
        title = com.dsx.i18n.T.tIfPresent(title);
        text = com.dsx.i18n.T.tIfPresent(text);
        // The theme's sound pack, when the user turned sound on. Nothing plays otherwise, and nothing touches the
        // Windows sound scheme: this is the application's own audio for its own events.
        com.dsx.theme.SoundPacks.play(kind == Kind.ERROR || kind == Kind.WARN ? "error" : "notification");
        Note n = new Note(kind, title, text);
        synchronized (notes) {
            notes.addFirst(n);
            while (notes.size() > 100) notes.removeLast();
        }
        Log.info("notification: " + title + " - " + text);
        for (Consumer<Note> c : listeners) {
            try { c.accept(n); } catch (Exception ignored) { }
        }
    }

    public void info(String title, String text) { add(Kind.INFO, title, text); }
    public void success(String title, String text) { add(Kind.SUCCESS, title, text); }
    public void warn(String title, String text) { add(Kind.WARN, title, text); }
    public void error(String title, String text) { add(Kind.ERROR, title, text); }

    public List<Note> recent(int n) {
        synchronized (notes) {
            List<Note> out = new ArrayList<>();
            for (int i = 0; i < Math.min(n, notes.size()); i++) out.add(notes.get(i));
            return out;
        }
    }

    public int unread() {
        synchronized (notes) {
            int c = 0;
            for (Note n : notes) if (!n.read) c++;
            return c;
        }
    }

    public void markAllRead() {
        synchronized (notes) { for (Note n : notes) n.read = true; }
    }

    public void onNote(Consumer<Note> c) { listeners.add(c); }
}

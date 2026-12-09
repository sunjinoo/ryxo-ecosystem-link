package com.ryxo.ai.chat;

/**
 * A conversation written out as plain text, so it can be kept outside the application.
 *
 * <p>The export is the conversation as it was said: title, date, and every message with who said it and when. Nothing
 * is summarised, nothing is reworded, and no memory, source or model instruction is added - those are the app's
 * working state, not the conversation.
 */
public final class ConversationExport {

    private ConversationExport() { }

    public static String asText(Conversation c) {
        if (c == null) return "";
        StringBuilder b = new StringBuilder();
        String title = c.displayTitle();
        b.append(title).append("\n");
        b.append("RYXO AI\n");
        b.append(c.created).append("\n");
        if (!c.folder.trim().isEmpty()) b.append("folder: ").append(c.folder.trim()).append("\n");
        b.append("\n");
        for (Message m : c.messages) {
            b.append(who(m.role)).append(" (").append(m.ts).append(")\n");
            b.append(m.text == null ? "" : m.text).append("\n\n");
        }
        if (c.summary != null && !c.summary.isEmpty()) {
            Object s = c.summary.get("text");
            if (s != null && !String.valueOf(s).trim().isEmpty()) {
                b.append("---\n").append("summary\n").append(String.valueOf(s).trim()).append("\n");
            }
        }
        return b.toString();
    }

    /** The name the file gets: the title with what a file name cannot carry taken out. */
    public static String fileName(Conversation c) {
        String t = c == null ? "" : c.displayTitle().trim();
        if (t.isEmpty()) t = "conversation";
        t = t.replaceAll("[\\\\/:*?\"<>|\\r\\n\\t]", "-").trim();
        if (t.length() > 80) t = t.substring(0, 80).trim();
        return t + ".txt";
    }

    private static String who(String role) {
        if (role == null) return "";
        return switch (role) {
            case "user" -> "you";
            case "assistant" -> "Lisa";
            default -> role;
        };
    }
}

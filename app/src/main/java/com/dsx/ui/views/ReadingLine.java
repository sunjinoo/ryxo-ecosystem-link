package com.dsx.ui.views;

import com.dsx.i18n.T;
import com.dsx.sensors.Reading;

/**
 * The one place a reading becomes the line a person reads: "Frame rate: 60", or "Frame rate: not available - &lt;why&gt;".
 *
 * <p>The reason is a cause from the table and it goes through the table. It used to be printed raw, so an Arabic page
 * carried an English cause inside an Arabic line - and a check that formatted its own copy of the line passed while
 * the page printed something else. Both call sites and the check go through here now.
 */
public final class ReadingLine {

    private ReadingLine() {
    }

    /**
     * The reason a reading is missing, in the reader's language, or the words to use when there is no reading at all.
     *
     * <p>Every place that shows a reason goes through this - the tile's note, the monitor's lines, the frame-rate line.
     * They used to take {@code r.reason} directly, which is the untranslated English source, so an Arabic page carried
     * English sentences from nine call sites while the one line this class owned was already correct.
     */
    public static String note(Reading r, String whenAbsent) {
        return r == null ? whenAbsent : T.t(r.reason);
    }

    /**
     * The reason, and under it what the person can do about it when the reading carries a way out.
     *
     * <p>Same place and same style as the note it extends: one label, two lines. A refusal with no way out is a dead
     * end, and the way out belongs under the reason rather than inside it, where it made the card eight lines tall.
     */
    public static String noteWithWayOut(Reading r, String whenAbsent) {
        String line = note(r, whenAbsent);
        if (r == null || r.wayOut.isEmpty()) return line;
        return line + "\n" + T.t(r.wayOut);
    }

    /**
     * The line that says where a measured value came from, in the reader's language.
     *
     * <p>The source used to be printed raw, so a provider could put its own column name on the page - and in Arabic it
     * stayed English, because a literal that never goes through the table is invisible to a census that reads page
     * strings. The source is a key now, and this is the one place that turns it into words.
     */
    public static String sourceLine(Reading r) {
        if (r == null || r.source.isEmpty()) return "";
        return T.fmt("read from {0}", T.t(r.source));
    }

    /** The reason alone, translated, for a line that already has its own sentence around it. */
    public static String why(Reading r) {
        return r == null ? "" : T.t(r.reason);
    }

    public static String format(String label, Reading r) {
        if (r == null) return T.fmt("{0}: not available - no source for it in this build", label);
        return r.measured ? T.fmt("{0}: {1}", label, r.display())
                : T.fmt("{0}: not available - {1}", label, T.t(r.reason));
    }
}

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

    public static String format(String label, Reading r) {
        if (r == null) return T.fmt("{0}: not available - no source for it in this build", label);
        return r.measured ? T.fmt("{0}: {1}", label, r.display())
                : T.fmt("{0}: not available - {1}", label, T.t(r.reason));
    }
}

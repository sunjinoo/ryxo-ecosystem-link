package com.dsx.tools;

import com.dsx.integration.AiLink;
import com.dsx.integration.BuildRecord;

/**
 * One pair, from the command line: the same AiLink code the Integration Manager uses, so a headless run proves the
 * shipped client rather than a copy of it. Prints the answer as the contract defines it, plus the audit id, so the
 * desktop's line and the AI app's audit line can be read side by side.
 *
 * Usage: IntegrationProbe <edition> [recordFile]
 */
public final class IntegrationProbe {

    public static void main(String[] args) {
        String edition = args.length > 0 ? args[0] : "infinity";
        String record = null;
        String recordNote = "no record";
        if (args.length > 1 && !args[1].isBlank()) {
            BuildRecord r = BuildRecord.forEdition(edition, java.nio.file.Paths.get(args[1]));
            if (r == null) {
                recordNote = "no record file";
            } else if (!r.verified) {
                recordNote = "record not sent: " + r.problem;
            } else {
                record = r.toSend();
                recordNote = "record sent, key " + r.fingerprintSha256.substring(0, 16);
            }
        }
        System.out.println("desktop=" + edition + " " + recordNote);
        try {
            AiLink.Answer a = AiLink.pair(edition, record, "control", "pr0be001");
            System.out.println("state=" + a.state + " reason=" + a.reason + " ai=" + a.edition
                    + " control=" + a.control + " voice=" + a.voice + " audit=" + a.audit);
            System.out.println("says=" + a.sentence());
        } catch (Throwable e) {
            System.out.println("state=none error=" + e.getClass().getSimpleName() + ": " + e.getMessage());
        }
    }
}

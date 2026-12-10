package com.dsx.tools;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * R-03: the design document has to say which part of its own specification the shipped build implements.
 *
 * <p>Sections 5 and 6 describe an HTTP hello/accept with a pinned peer key and a signed identity on both sides. What
 * ships is a loopback line protocol with no pinning, so a reader who takes the document as a description of the product
 * would believe the peer is authenticated when it is not. The document now says so in its own section, and this check
 * keeps that section honest: it must name the line protocol as what exists, name the missing pinning as missing, and
 * not quietly drop the limitation.
 */
public final class IntegrationDesignTest {

    private static int failures = 0;

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        if (!ok) failures++;
    }

    public static void main(String[] args) throws Exception {
        Path doc = Path.of("docs/INTEGRATION-MANAGER-DESIGN.md");
        if (!Files.isRegularFile(doc)) {
            check("R-03 the design document is here", false);
            System.exit(1);
        }
        String text = Files.readString(doc, StandardCharsets.UTF_8).toLowerCase(java.util.Locale.ROOT);
        check("R-03 the document says the shipped channel is a line protocol on loopback, not the HTTP handshake",
                text.contains("line protocol on loopback"));
        check("R-03 and says plainly that there is no second trusting path",
                text.contains("no second trusting path"));
        check("R-03 and does not claim the peer is pinned today",
                text.contains("unenforced on this side"));
        check("R-03 and says what a local impersonator can and cannot do",
                text.contains("gains no power of its own") && text.contains("lie about the peer's state"));
        check("R-03 and names the exchange that would close it",
                text.contains("/integration/v1/hello") && text.contains("/integration/v1/accept"));
        System.out.println(failures == 0 ? "INTEGRATION DESIGN: all checks passed"
                : "INTEGRATION DESIGN: " + failures + " check(s) failed");
        if (failures > 0) System.exit(1);
    }
}

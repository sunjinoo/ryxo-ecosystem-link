package com.dsx.tools;

import com.dsx.core.Json;
import com.dsx.integration.EcosystemLink;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * R-12: a pair answers with the apps it names, and it is re-made when the peer it names is no longer there.
 * R-13: a record is never visible half-written.
 */
public final class EcosystemSyncTest {

    private static int failures = 0;

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        if (!ok) failures++;
    }

    public static void main(String[] args) throws Exception {
        Path home = Files.createTempDirectory("eco-sync");
        System.setProperty("dsx.home", home.toString());
        byte[] code = new byte[32];
        new java.security.SecureRandom().nextBytes(code);
        System.setProperty("dsx.ecosystemCode", Base64.getEncoder().encodeToString(code));

        // Two peers in the shared folder, so a pair has one to name and one to fall back to.
        EcosystemLink.writeTo(EcosystemLink.entry("ryxo-ai"), "ryxo-ai", "infinity");
        EcosystemLink.writeTo(EcosystemLink.entry("other-ai"), "other-ai", "max");
        EcosystemLink.Pair made = EcosystemLink.sync("ryxo-desktop", "infinity", "2.0.0");
        check("R-12 a pair is made when a peer is there", made.linked);
        EcosystemLink.Pair read = EcosystemLink.readPair();
        check("R-12 reading the pair back answers with the apps it names, not an empty list: "
                + java.util.Arrays.toString(read == null ? new String[0] : read.apps),
                read != null && read.apps.length == 2);
        check("R-12 and it names this app and a peer",
                read != null && read.apps.length == 2
                        && read.apps[0].startsWith("ryxo-desktop") && read.apps[1].contains("ai"));

        // The peer the record names goes away while another stays. The record must not keep naming it.
        String named = read != null && read.apps.length > 1 ? read.apps[1] : "ryxo-ai infinity";
        Files.deleteIfExists(EcosystemLink.entry(named.split(" ")[0]));
        EcosystemLink.Pair after = EcosystemLink.sync("ryxo-desktop", "infinity", "2.0.0");
        System.out.println("after the named peer went away: linked=" + after.linked
                + " apps=" + java.util.Arrays.toString(after.apps));
        check("R-12 a pair whose named peer is gone is re-made to name the peer that is still there",
                after.linked && after.apps.length == 2 && !java.util.Arrays.toString(after.apps).contains(named));

        // R-13: a reader must never see a half-written record.
        Path entry = EcosystemLink.entry("ryxo-desktop");
        AtomicBoolean stop = new AtomicBoolean(false);
        AtomicInteger bad = new AtomicInteger();
        AtomicInteger reads = new AtomicInteger();
        Thread reader = new Thread(() -> {
            while (!stop.get()) {
                try {
                    String text = Files.readString(entry);
                    reads.incrementAndGet();
                    if (!text.trim().endsWith("}") || !(Json.parse(text) instanceof java.util.Map)) bad.incrementAndGet();
                } catch (java.nio.file.NoSuchFileException gone) {
                    // a rename on this filesystem can unlink the old name for an instant; that is not a torn record
                } catch (Exception torn) {
                    bad.incrementAndGet();
                }
            }
        }, "eco-reader");
        reader.setDaemon(true);
        reader.start();
        for (int i = 0; i < 400; i++) EcosystemLink.writeTo(entry, "ryxo-desktop", "infinity");
        stop.set(true);
        reader.join(5000);
        System.out.println("reader saw " + reads.get() + " records, " + bad.get() + " of them torn");
        check("R-13 no reader ever saw a torn record (" + bad.get() + " of " + reads.get() + ")", bad.get() == 0);
        try (java.util.stream.Stream<Path> left = Files.list(entry.getParent())) {
            long temps = left.filter(p -> p.getFileName().toString().endsWith(".tmp")).count();
            check("R-13 and no temporary file is left behind", temps == 0);
        }

        System.out.println(failures == 0 ? "ECOSYSTEM SYNC: all checks passed"
                : "ECOSYSTEM SYNC: " + failures + " check(s) failed");
        if (failures > 0) System.exit(1);
    }
}

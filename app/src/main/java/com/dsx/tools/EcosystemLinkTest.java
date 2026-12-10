package com.dsx.tools;

import com.dsx.integration.EcosystemLink;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;

/** Two apps link when they carry the same code, and an app without it sees nothing. */
public final class EcosystemLinkTest {

    private static int failed;

    public static void main(String[] args) throws Exception {
        Path home = Files.createTempDirectory("link-home");
        System.setProperty("dsx.home", home.toString());
        byte[] codeA = new byte[32];
        byte[] codeB = new byte[32];
        new java.security.SecureRandom().nextBytes(codeA);
        new java.security.SecureRandom().nextBytes(codeB);
        System.setProperty("dsx.ecosystemCode", Base64.getEncoder().encodeToString(codeA));

        Path written = EcosystemLink.write("desktop", "infinity");
        check("a build with the code writes its file", written != null && Files.isRegularFile(written));
        check("the file is one line of JSON", Files.readAllLines(written).size() == 1);
        String line = Files.readString(written);
        check("the code is not readable in the file", !line.contains(Base64.getEncoder().encodeToString(codeA)));

        EcosystemLink.Peer same = EcosystemLink.read(written);
        check("a peer with the same code is linked", same.linked && same.app.equals("desktop"));
        check("and says which edition it is", same.edition.equals("infinity"));

        System.setProperty("dsx.ecosystemCode", Base64.getEncoder().encodeToString(codeB));
        EcosystemLink.Peer other = EcosystemLink.read(written);
        check("a peer with a different code sees nothing", !other.linked);
        check("and the reason is the codes, not a crash", other.problem.equals("the codes do not match"));

        System.setProperty("dsx.ecosystemCode", Base64.getEncoder().encodeToString(codeA));
        Path tampered = home.resolve("tampered.link");
        String bad = line.replaceFirst("\"ct\":\"(.).", "\"ct\":\"Z");
        Files.writeString(tampered, bad);
        check("a tampered file is not a peer", !EcosystemLink.read(tampered).linked);

        check("a missing file is not a peer, and not an error",
                !EcosystemLink.read(home.resolve("nothing.link")).linked);

        // The pair that matters: another app's entry, opened here. The key comes from the writer's name in the file,
        // never from the reader's own, so Desktop can open AI's entry and AI can open Desktop's.
        Path aiEntry = home.resolve("ai-link/ecosystem.link");
        Path deskMax = home.resolve("desk-max/ecosystem.link");
        EcosystemLink.writeTo(aiEntry, "ai", "infinity");
        EcosystemLink.writeTo(deskMax, "desktop", "max");
        EcosystemLink.Peer fromAi = EcosystemLink.read(aiEntry);
        check("an entry written by the AI app opens here", fromAi.linked && fromAi.app.equals("ai"));
        EcosystemLink.Peer fromMax = EcosystemLink.read(deskMax);
        check("a Desktop Max entry opens under the same code", fromMax.linked && fromMax.edition.equals("max"));
        check("the edition is not part of the gate", EcosystemLink.read(written).linked && fromMax.linked);

        System.setProperty("dsx.ecosystemCode", Base64.getEncoder().encodeToString(codeB));
        check("with a different code, AI's entry answers that the codes do not match",
                !EcosystemLink.read(aiEntry).linked && EcosystemLink.read(aiEntry).problem.equals("the codes do not match"));
        check("and so does the Max entry",
                !EcosystemLink.read(deskMax).linked && EcosystemLink.read(deskMax).problem.equals("the codes do not match"));
        System.setProperty("dsx.ecosystemCode", Base64.getEncoder().encodeToString(codeA));

        // The shared directory: two apps with the same code become one pair, and the pair ends when the peer goes.
        Path shared = home.resolve("share/ryxo-ecosystem");
        System.setProperty("dsx.sharedDir", shared.toString());
        System.setProperty("dsx.ecosystemCode", Base64.getEncoder().encodeToString(codeA));
        EcosystemLink.Pair alone = EcosystemLink.sync("desktop", "infinity", "1.0.0");
        check("one app on its own is not a pair", !alone.linked && Files.notExists(EcosystemLink.pairFile()));
        EcosystemLink.writeTo(EcosystemLink.entry("ai"), "ai", "infinity");
        EcosystemLink.Pair paired = EcosystemLink.sync("desktop", "infinity", "1.0.0");
        check("a peer entry turns it into a pair", paired.linked && paired.id.length() == 32);
        check("the pair record is on disk and opens", Files.isRegularFile(EcosystemLink.pairFile())
                && EcosystemLink.readPair() != null && EcosystemLink.readPair().linked);
        String firstId = EcosystemLink.readPair().id;
        EcosystemLink.Pair again = EcosystemLink.sync("ai", "infinity", "1.0.0");
        check("both apps read the same pair id", again.linked && again.id.equals(firstId));
        check("the shared folder for pair-owned files exists", Files.isDirectory(EcosystemLink.sharedFiles()));

        Files.delete(EcosystemLink.entry("ai"));
        EcosystemLink.Pair gone = EcosystemLink.sync("desktop", "infinity", "1.0.0");
        // R-10 cross-version: the record is no longer deleted when it stops describing the current peers. Erasing it
        // was how "this build cannot read it" turned into "this pairing is gone", and an older build does the same
        // thing in turn, so the file stays and the answer says what is missing.
        check("when the peer is gone the answer is not linked, and the record is kept rather than erased",
                !gone.linked && Files.exists(EcosystemLink.pairFile()));

        EcosystemLink.writeTo(EcosystemLink.entry("ai"), "ai", "infinity");
        EcosystemLink.sync("desktop", "infinity", "1.0.0");
        System.setProperty("dsx.ecosystemCode", Base64.getEncoder().encodeToString(codeB));
        EcosystemLink.Pair rotated = EcosystemLink.readPair();
        check("after a code rotation the old pair record does not open",
                rotated != null && !rotated.linked && rotated.problem.contains("another code"));
        check("and the next start does not erase a record it cannot open",
                !EcosystemLink.sync("desktop", "infinity", "1.0.0").linked
                        && Files.exists(EcosystemLink.pairFile()));
        System.setProperty("dsx.ecosystemCode", Base64.getEncoder().encodeToString(codeA));
        System.clearProperty("dsx.sharedDir");

        System.clearProperty("dsx.ecosystemCode");
        check("a build with no code writes no file", EcosystemLink.write("desktop", "max") == null);
        check("and a build with no code sees no peer", !EcosystemLink.read(written).linked
                && EcosystemLink.read(written).problem.equals("this build carries no code"));

        System.out.println(failed == 0 ? "EcosystemLinkTest: all checks passed" : "EcosystemLinkTest: " + failed + " FAILED");
        if (failed > 0) System.exit(1);
    }

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        if (!ok) failed++;
    }
}

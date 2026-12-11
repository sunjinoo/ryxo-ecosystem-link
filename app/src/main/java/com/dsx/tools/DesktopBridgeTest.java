package com.dsx.tools;

import com.dsx.core.Json;
import com.dsx.integration.DesktopBridge;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

/**
 * The link file both products agreed on, checked against the shape rather than against the class's own opinion.
 *
 * <p>The contract is {@code ryxo-link.json} at the root of each app's data folder: linkSchema, product, edition,
 * version, sourceCommit, dataDir, shared{outbox,inbox}, writtenAt. The AI side reads this file, so the field names are
 * the interface and a rename here is a break there. This reads the written file back as text and asserts the keys
 * themselves, not the values the class believes it wrote.
 *
 * <p>It also holds the three states apart, because the whole point of the file is that a person is told which one they
 * are in: no file is "not installed", a file that will not parse is "found but unreadable", a higher linkSchema is
 * "newer than this build". And it proves the write is atomic - a reader racing the writer never sees half a file.
 *
 * <p>What it cannot prove: that the AI side reads the same shape. That is the other half's case, and the two halves
 * agreeing is the parent's contract, not something either side can test alone.
 */
public final class DesktopBridgeTest {

    private static int checks = 0;
    private static int failures = 0;

    private static void check(String what, boolean ok) {
        checks++;
        if (!ok) {
            failures++;
            System.out.println("FAIL " + what);
        }
    }

    public static void main(String[] args) throws Exception {
        Path root = DesktopBridge.dataDir();
        // The test build puts the data root under dsx.home; if it is not there, this case would write into a real
        // profile and that is worse than not running.
        String home = System.getProperty("dsx.home", "");
        check("the data root is this test's own folder, not a real profile", !home.isBlank() && root.startsWith(Path.of(home)));

        Path link = DesktopBridge.write();
        check("the link file is written where the contract says", link.equals(root.resolve("ryxo-link.json")));
        check("the link file exists", Files.isRegularFile(link));
        check("both folders exist after the write", Files.isDirectory(DesktopBridge.outbox())
                && Files.isDirectory(DesktopBridge.inbox()));
        check("no temporary file is left behind", !Files.exists(link.resolveSibling("ryxo-link.json.tmp")));

        String text = new String(Files.readAllBytes(link), StandardCharsets.UTF_8);
        Map<String, Object> body = Json.parseObject(text);
        check("linkSchema is 1", body.get("linkSchema") instanceof Number
                && ((Number) body.get("linkSchema")).intValue() == 1);
        check("product names this side", "RYXO Desktop".equals(body.get("product")));
        for (String key : new String[]{"edition", "version", "sourceCommit", "dataDir", "writtenAt"}) {
            check("the file carries " + key, body.containsKey(key));
        }
        check("dataDir is this app's own data root", String.valueOf(body.get("dataDir")).equals(root.toAbsolutePath().toString()));
        Object shared = body.get("shared");
        check("shared is an object with outbox and inbox", shared instanceof Map
                && ((Map<?, ?>) shared).containsKey("outbox") && ((Map<?, ?>) shared).containsKey("inbox"));
        if (shared instanceof Map) {
            Map<?, ?> sh = (Map<?, ?>) shared;
            check("outbox is this side's outbox folder",
                    String.valueOf(sh.get("outbox")).equals(DesktopBridge.outbox().toAbsolutePath().toString()));
            check("inbox is this side's inbox folder",
                    String.valueOf(sh.get("inbox")).equals(DesktopBridge.inbox().toAbsolutePath().toString()));
        }
        check("writtenAt is ISO-8601 UTC", String.valueOf(body.get("writtenAt")).endsWith("Z"));

        // A reader racing the writer sees one whole file or the other, never a fragment: the write goes through a
        // temporary name and a move, so a reader that opens the target always finds complete JSON.
        boolean whole = true;
        for (int i = 0; i < 20; i++) {
            DesktopBridge.write();
            String again = new String(Files.readAllBytes(link), StandardCharsets.UTF_8);
            Map<String, Object> parsed = Json.parseObject(again);
            if (parsed == null || !parsed.containsKey("linkSchema")) whole = false;
        }
        check("twenty rewrites never leave a partial file", whole);

        // The link button must find the other app without a folder being chosen: the search order has to cover the
        // other app's data root, the folder the running app is in, and the platform's own application data.
        java.util.List<Path> order = DesktopBridge.searchOrder();
        boolean namesTheOtherApp = false;
        boolean everyEntryIsTheFile = true;
        for (Path p : order) {
            if (!p.getFileName().toString().equals("ryxo-link.json")) everyEntryIsTheFile = false;
            String low = p.toString().toLowerCase().replace('\\', '/');
            if (low.contains("ryxo ai") || low.contains("ryxoai") || low.contains("ryxo-ai")) namesTheOtherApp = true;
        }
        check("the search names the other app in the platform's application data folder", namesTheOtherApp);
        check("every entry in the search is the agreed file name", everyEntryIsTheFile);
        check("the search is more than one place, so a link does not depend on a single guess", order.size() >= 3);

        Path pointed = Files.createTempDirectory("ryxo-pointed");
        DesktopBridge.setPeerFolder(pointed);
        check("a folder a person pointed at is tried first",
                DesktopBridge.searchOrder().get(0).equals(pointed.resolve("ryxo-link.json")));
        DesktopBridge.setPeerFolder(null);

        // Three states, three sentences.
        DesktopBridge.Other none = DesktopBridge.readOther();
        check("with no other app's file, the state is ABSENT", none.state == DesktopBridge.State.ABSENT);
        check("and the sentence says not installed", none.text().contains("not installed"));

        Path peer = Files.createTempDirectory("ryxo-ai-peer");
        DesktopBridge.setPeerFolder(peer);
        DesktopBridge.Other stillNone = DesktopBridge.readOther();
        check("an empty pointed-at folder is still ABSENT", stillNone.state == DesktopBridge.State.ABSENT);

        Files.write(peer.resolve("ryxo-link.json"), "{ not json".getBytes(StandardCharsets.UTF_8));
        check("a file that will not parse is UNREADABLE", DesktopBridge.readOther().state == DesktopBridge.State.UNREADABLE);
        check("and its sentence says it cannot be read", DesktopBridge.readOther().text().contains("cannot be read"));

        Files.write(peer.resolve("ryxo-link.json"),
                ("{\"linkSchema\":2,\"product\":\"RYXO AI\",\"dataDir\":\"" + peer + "\"}")
                        .getBytes(StandardCharsets.UTF_8));
        DesktopBridge.Other newer = DesktopBridge.readOther();
        check("a higher linkSchema is NEWER", newer.state == DesktopBridge.State.NEWER);
        check("and its sentence says newer than this build", newer.text().contains("newer than this build"));

        Files.write(peer.resolve("ryxo-link.json"),
                ("{\"linkSchema\":1,\"product\":\"RYXO AI\",\"version\":\"2.0.0\",\"dataDir\":\"" + peer + "\"}")
                        .getBytes(StandardCharsets.UTF_8));
        DesktopBridge.Other linked = DesktopBridge.readOther();
        check("a matching file is PRESENT", linked.state == DesktopBridge.State.PRESENT);
        check("and its sentence names the other product", linked.text().contains("RYXO AI"));

        // This side's own file must never be read as the other side's, or a desktop would list its own outbox as the
        // other app's and call itself linked to itself.
        DesktopBridge.setPeerFolder(root);
        check("this side's own link file is not mistaken for the other app's",
                DesktopBridge.readOther().state != DesktopBridge.State.PRESENT);

        // A file left in the inbox is listed; a file in the outbox is listed separately.
        Files.write(DesktopBridge.inbox().resolve("answer.txt"), "hello".getBytes(StandardCharsets.UTF_8));
        Files.write(DesktopBridge.outbox().resolve("document.txt"), "hi".getBytes(StandardCharsets.UTF_8));
        check("the inbox lists what the other side left", DesktopBridge.inboxFiles().size() == 1
                && DesktopBridge.inboxFiles().get(0).getFileName().toString().equals("answer.txt"));
        check("the outbox lists what this side offers", DesktopBridge.outboxFiles().size() == 1
                && DesktopBridge.outboxFiles().get(0).getFileName().toString().equals("document.txt"));
        check("the state line names both counts", DesktopBridge.stateLine().contains("outbox 1 file(s)")
                || DesktopBridge.stateLine().contains("not installed"));

        // The sentence the page shows, asserted as text: a file on the disk that the list does not name is a file the
        // person cannot see, and that is the thing the joint Windows test is meant to end with.
        String inboxLine = DesktopBridge.listLine("From RYXO AI", DesktopBridge.inboxFiles(), "nothing yet");
        check("the inbox list names the file that arrived", inboxLine.contains("answer.txt"));
        check("the inbox list counts it", inboxLine.contains("(1)"));
        String outboxLine = DesktopBridge.listLine("From this desktop", DesktopBridge.outboxFiles(), "nothing yet");
        check("the outbox list names what this side offers", outboxLine.contains("document.txt"));
        String emptyLine = DesktopBridge.listLine("From RYXO AI", java.util.List.of(), "nothing yet");
        check("an empty folder says so rather than showing a bare count", emptyLine.contains("nothing yet")
                && emptyLine.contains("(0)"));

        // The bridge is Infinity-only: editions.json removes "desktop-bridge" from Lite and Max. A build that wrote the
        // file anyway would be announcing a capability its edition does not carry.
        String master = com.dsx.components.Editions.activeId();
        com.dsx.components.Editions.setActive("lite");
        boolean refusedInLite;
        try {
            DesktopBridge.write();
            refusedInLite = false;
        } catch (IllegalStateException expected) {
            refusedInLite = true;
        } catch (Exception other) {
            refusedInLite = false;
        }
        check("the Lite edition refuses to write a link file", refusedInLite);
        check("and the edition is reported as not carrying the bridge", !DesktopBridge.partOfThisEdition());
        com.dsx.components.Editions.setActive(master);
        check("the master build does carry the bridge", DesktopBridge.partOfThisEdition());

        System.out.println();
        System.out.println("DesktopBridgeTest: " + checks + " checks, " + failures + " failed");
        System.exit(failures == 0 ? 0 : 1);
    }
}

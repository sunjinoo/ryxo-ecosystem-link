package com.dsx.tools;

import com.dsx.theme.CursorPacks;
import javafx.application.Platform;
import javafx.scene.Cursor;
import javafx.scene.ImageCursor;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.layout.StackPane;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Checks that a cursor pack is real: the packs are found, a pack carries every role, applying it changes the nodes that
 * asked for a standard cursor, and taking it off puts the exact cursor back. Runs with a display; exits non-zero on any
 * failure so a build gate can use it.
 *
 * <p>Run: DISPLAY=:N java -Ddsx.bundleAssets=<repo>/assets -cp ... com.dsx.tools.CursorPackTest
 */
public final class CursorPackTest {

    private static final AtomicInteger FAILED = new AtomicInteger();

    private CursorPackTest() {
    }

    public static void main(String[] args) throws Exception {
        CountDownLatch done = new CountDownLatch(1);
        Platform.startup(() -> {
            try {
                run();
            } catch (Throwable t) {
                fail("threw " + t);
            } finally {
                done.countDown();
            }
        });
        if (!done.await(30, TimeUnit.SECONDS)) fail("timed out");
        Platform.exit();
        System.out.println(FAILED.get() == 0 ? "cursor-pack-check: 0 failed" : "cursor-pack-check: " + FAILED.get() + " failed");
        System.exit(FAILED.get() == 0 ? 0 : 1);
    }

    private static void run() {
        List<String> packs = CursorPacks.packs();
        check("packs are found", packs.size() >= 4, "found " + packs);
        for (String pack : packs) {
            check("pack " + pack + " carries every role", CursorPacks.complete(pack), "");
        }
        if (packs.isEmpty()) return;
        String pack = packs.get(0);

        StackPane root = new StackPane();
        Button plain = new Button("plain");
        Button hand = new Button("hand");
        hand.setCursor(Cursor.HAND);
        Button text = new Button("text");
        text.setCursor(Cursor.TEXT);
        root.getChildren().addAll(plain, hand, text);
        Scene scene = new Scene(root, 200, 120);

        int changed = CursorPacks.apply(scene, pack);
        check("applying changed nodes", changed >= 2, "changed " + changed);
        check("root carries an image cursor", scene.getRoot().getCursor() instanceof ImageCursor,
                "root cursor " + scene.getRoot().getCursor());
        check("hand node carries an image cursor", hand.getCursor() instanceof ImageCursor,
                "hand cursor " + hand.getCursor());

        CursorPacks.apply(scene, "");
        check("hand node restored to HAND", hand.getCursor() == Cursor.HAND, "hand cursor " + hand.getCursor());
        check("text node restored to TEXT", text.getCursor() == Cursor.TEXT, "text cursor " + text.getCursor());
        check("root restored to the default", scene.getRoot().getCursor() == null,
                "root cursor " + scene.getRoot().getCursor());
    }

    private static void check(String what, boolean ok, String detail) {
        if (ok) {
            System.out.println("PASS  " + what);
        } else {
            fail(what + (detail.isBlank() ? "" : " (" + detail + ")"));
        }
    }

    private static void fail(String what) {
        FAILED.incrementAndGet();
        System.out.println("FAIL  " + what);
    }
}

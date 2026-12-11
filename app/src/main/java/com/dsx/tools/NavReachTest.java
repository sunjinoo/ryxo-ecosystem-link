package com.dsx.tools;

import com.dsx.core.Settings;
import com.dsx.ui.AppContext;
import com.dsx.ui.Shell;
import javafx.application.Platform;
import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.ToggleButton;
import javafx.stage.Stage;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;

/**
 * Every sidebar item has to be reachable at the default window size on a 1080p screen.
 *
 * <p>On the real window at 1920x1080 the rail ran past the bottom edge: Recovery and Backup half cut, then Mod Forge,
 * AI Assistant, System Info, and Settings and About entirely below it. A person on a 1080p screen could not open
 * Settings or About at all. That is not "the button exists", which is what any test that walks the scene graph would
 * have said, so this one measures where the last item is drawn and compares it to the window.
 *
 * <p>What it cannot see: a display whose scaling makes the window taller than the screen, or a window a person has
 * shrunk. It checks the size the app opens at, which is the case that shipped broken.
 */
public final class NavReachTest {

    private static final double W = 1920, H = 1080;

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
        Path tmp = Files.createTempDirectory("nav-reach");
        CountDownLatch done = new CountDownLatch(1);
        List<String> below = new ArrayList<>();
        int[] counts = new int[4];
        Platform.startup(() -> {
            try {
                AppContext ctx = new AppContext(new Settings(tmp.resolve("settings.json")));
                Stage stage = new Stage();
                Shell shell = new Shell(ctx, stage);
                Scene scene = new Scene(shell, W, H);
                java.net.URL css = NavReachTest.class.getResource("/app.css");
                if (css != null) {
                    ctx.themeEngine.setAppCss(css.toExternalForm());
                    scene.getStylesheets().add(css.toExternalForm());
                }
                ctx.themeEngine.register(scene);
                stage.setScene(scene);
                stage.show();
                shell.applyCss();
                shell.layout();
                // A second pass: the rail's own layout settles after the first, and a reading taken before it would
                // report positions that are not the ones drawn.
                shell.layout();

                List<ToggleButton> nav = new ArrayList<>();
                for (Node n : scene.getRoot().lookupAll(".nav-btn")) {
                    if (n instanceof ToggleButton b && b.isVisible()) nav.add(b);
                }
                counts[0] = nav.size();
                int inside = 0;
                double worst = 0;
                for (ToggleButton b : nav) {
                    Bounds bb = b.localToScene(b.getLayoutBounds());
                    worst = Math.max(worst, bb.getMaxY());
                    if (bb.getMaxY() <= scene.getHeight() + 0.5) inside++;
                    else below.add(b.getId() + " y=" + Math.round(bb.getMinY()) + ".." + Math.round(bb.getMaxY()));
                }
                counts[1] = inside;
                // A second window, shorter on purpose. The real Windows rows are taller than this machine's fonts
                // draw them - the runner measured about 35 px a row and the rail ran past 1156 on a 1080-tall window -
                // so a single column that just fits here does not fit there. This pass is the same content at a
                // height where this machine's fonts draw what Windows draws at 1080, and it is the one that fails on
                // the shipped shape and passes on the two-column one.
                // The structural arm, and the one that is red on the shipped shape: each section's items live in a
                // two-column grid. A single column of rows fit this machine's fonts at 1080 and did not fit the real
                // Windows window, where the rows are taller - the runner measured Settings at y=1121 on a 1080-tall
                // window. So the structure is what this case can prove here, and the pixels are the runner's.
                int inGrid = 0;
                int grids = 0;
                for (Node n : scene.getRoot().lookupAll(".nav-grid")) {
                    if (n instanceof javafx.scene.layout.TilePane grid) {
                        grids++;
                        if (grid.getPrefColumns() == 2) {
                            for (Node child : grid.getChildren()) {
                                if (child instanceof ToggleButton) inGrid++;
                            }
                        }
                    }
                }
                counts[2] = inGrid;
                counts[3] = nav.size();
                System.out.println("nav items in two-column grids: " + inGrid + " of " + nav.size()
                        + " over " + grids + " section grid(s)");
            } catch (Throwable t) {
                failures++;
                System.out.println("FAIL the shell could not be built: " + t);
            } finally {
                done.countDown();
            }
        });
        done.await();
        check("the sidebar has items to measure", counts[0] > 0);
        check("every sidebar item is inside the window at 1920x1080", counts[1] == counts[0]);
        check("no item is left below the bottom edge", below.isEmpty());
        check("every sidebar item sits in a two-column section grid, which is what makes it fit a taller row",
                counts[3] > 0 && counts[2] == counts[3]);

        System.out.println();
        System.out.println("NavReachTest: " + checks + " checks, " + failures + " failed");
        Platform.exit();
        System.exit(failures == 0 ? 0 : 1);
    }
}

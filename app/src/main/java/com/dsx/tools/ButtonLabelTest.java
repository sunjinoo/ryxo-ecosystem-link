package com.dsx.tools;

import com.dsx.core.Settings;
import com.dsx.ui.AppContext;
import com.dsx.ui.Shell;
import com.dsx.ui.View;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.ButtonBase;
import javafx.stage.Stage;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;

/**
 * Headless sweep for a button that has lost its label.
 *
 * <p>A button answers a box that gives it less than its preferred width by eliding its own text, and "A..." is a
 * button nobody can use. So every registered page is built at a narrow width and every button is measured against its
 * own preferred width; anything short is reported by page and label. Measurement, not a reading of the source, which
 * is why it finds the ones nobody thought to look at.
 *
 * <p>Needs a display; the suite runs it under a virtual one.
 */
public final class ButtonLabelTest {

    private static final double NARROW_W = 900, NARROW_H = 700;

    public static void main(String[] args) throws Exception {
        Path tmp = Files.createTempDirectory("button-labels");
        List<String> short_ = new ArrayList<>();
        List<String> scaled_ = new ArrayList<>();
        CountDownLatch done = new CountDownLatch(1);
        Platform.startup(() -> {
            try {
                AppContext ctx = new AppContext(new Settings(tmp.resolve("settings.json")));
                Stage stage = new Stage();
                // The shell is the window: measuring the pages inside it is the only way to see every one of them,
                // because a page's root is put into the shell's own scene when it is shown and cannot be re-rooted
                // anywhere else. A page left outside this is a hole in the sweep, not a page with nothing wrong.
                Shell shell = new Shell(ctx, stage);
                Scene scene = new Scene(shell, NARROW_W, NARROW_H);
                java.net.URL css = ButtonLabelTest.class.getResource("/app.css");
                if (css != null) {
                    ctx.themeEngine.setAppCss(css.toExternalForm());
                    scene.getStylesheets().add(css.toExternalForm());
                }
                ctx.themeEngine.register(scene);
                stage.setScene(scene);
                stage.show();
                int pages = 0, buttons = 0;
                for (String id : shell.pageIds()) {
                    try {
                        shell.show(id);
                        shell.applyCss();
                        shell.layout();
                        pages++;
                        for (Node n : all(shell)) {
                            if (!(n instanceof ButtonBase b)) continue;
                            String text = b.getText();
                            if (text == null || text.isBlank() || !b.isVisible()) continue;
                            buttons++;
                            double want = b.prefWidth(-1);
                            // A control inside a scaled preview of a surface is drawn smaller with everything around
                            // it; its label is scaled, not elided. Counting it would be a false positive, so it is
                            // reported separately and never as a pass.
                            if (scaled(b)) { scaled_.add(id + ": \"" + text + "\""); continue; }
                            if (b.getWidth() > 0 && b.getWidth() + 0.5 < want) {
                                short_.add(id + ": \"" + text + "\" drawn " + Math.round(b.getWidth())
                                        + " px wide, needs " + Math.round(want));
                            }
                        }
                    } catch (Throwable t) {
                        short_.add(id + ": the page could not be shown: " + t);
                    }
                }
                System.out.println("pages measured: " + pages + " of " + shell.pageIds().size()
                        + ", buttons measured: " + buttons);
                for (String s : short_) System.out.println("SHORT " + s);
                if (!scaled_.isEmpty()) System.out.println("SCALED (not counted): " + scaled_.size() + " control(s), e.g. "
                        + scaled_.get(0));
                System.out.println(short_.isEmpty() ? "ALL PASS" : short_.size() + " FAILED");
            } catch (Throwable t) {
                t.printStackTrace();
            }
            done.countDown();
        });
        done.await(180, java.util.concurrent.TimeUnit.SECONDS);
        Platform.exit();
        System.exit(short_.isEmpty() ? 0 : 1);
    }

    /** True when the node or an ancestor is drawn at a scale other than 1. */
    private static boolean scaled(Node n) {
        for (Node c = n; c != null; c = c.getParent()) {
            if (Math.abs(c.getScaleX() - 1) > 0.001 || Math.abs(c.getScaleY() - 1) > 0.001) return true;
        }
        return false;
    }

    private static List<Node> all(Node root) {
        List<Node> out = new ArrayList<>();
        walk(root, out);
        return out;
    }

    private static void walk(Node n, List<Node> out) {
        out.add(n);
        if (n instanceof Parent p) for (Node c : p.getChildrenUnmodifiable()) walk(c, out);
    }
}

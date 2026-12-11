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
        CountDownLatch done = new CountDownLatch(1);
        Platform.startup(() -> {
            try {
                AppContext ctx = new AppContext(new Settings(tmp.resolve("settings.json")));
                Stage stage = new Stage();
                Shell shell = new Shell(ctx, stage);
                int pages = 0, buttons = 0;
                for (View v : shell.pages()) {
                    try {
                        v.onShow();
                        Parent root = (Parent) v.node();
                        Scene scene = new Scene(root, NARROW_W, NARROW_H);
                        java.net.URL css = ButtonLabelTest.class.getResource("/app.css");
                        if (css != null) {
                            ctx.themeEngine.setAppCss(css.toExternalForm());
                            scene.getStylesheets().add(css.toExternalForm());
                        }
                        ctx.themeEngine.register(scene);
                        stage.setScene(scene);
                        root.applyCss();
                        root.layout();
                        pages++;
                        for (Node n : all(root)) {
                            if (!(n instanceof ButtonBase b)) continue;
                            String text = b.getText();
                            if (text == null || text.isBlank()) continue;
                            buttons++;
                            double want = b.prefWidth(-1);
                            if (b.getWidth() > 0 && b.getWidth() + 0.5 < want) {
                                short_.add(v.id() + ": \"" + text + "\" drawn " + Math.round(b.getWidth())
                                        + " px wide, needs " + Math.round(want));
                            }
                        }
                    } catch (Throwable t) {
                        short_.add(v.id() + ": the page could not be built: " + t);
                    }
                }
                System.out.println("pages built: " + pages + ", buttons measured: " + buttons);
                for (String s : short_) System.out.println("SHORT " + s);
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

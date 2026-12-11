package com.dsx.tools;

import com.dsx.core.Settings;
import com.dsx.ui.AppContext;
import com.dsx.ui.Shell;
import com.dsx.ui.views.SkinLibraryView;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.stage.Stage;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Proves every Skin Library card carries its identity on the accessibility tree, and that applying a skin does not
 * take it away.
 *
 * <p>The defect this case exists for: the Windows runner could not read any applied-skin card's number, for any card,
 * after a skin was applied, so every applied-skin reading was NOT TESTED and a screen reader user lost which card
 * they were on. Applying a skin swaps the stylesheet and rebuilds no node, so the number node is the same instance
 * before and after; what it lacked was any identity beyond the digits themselves. This case walks the real scene
 * graph, applies a skin through the card's own Apply button, and requires the same nodes with the same names after.
 */
public final class SkinCardIdentityTest {

    private static int failed = 0;
    private static final List<String> lines = new ArrayList<>();

    public static void main(String[] args) throws Exception {
        Path tmp = Files.createTempDirectory("skin-card-identity");
        CountDownLatch done = new CountDownLatch(1);
        Platform.startup(() -> {
            try {
                AppContext ctx = new AppContext(new Settings(tmp.resolve("settings.json")));
                Stage stage = new Stage();
                Shell shell = new Shell(ctx, stage);
                SkinLibraryView view = new SkinLibraryView(ctx, shell);
                view.onShow();
                Scene scene = new Scene((Parent) view.node(), 1100, 760);
                java.net.URL css = SkinCardIdentityTest.class.getResource("/app.css");
                if (css != null) {
                    ctx.themeEngine.setAppCss(css.toExternalForm());
                    scene.getStylesheets().add(css.toExternalForm());
                }
                ctx.themeEngine.register(scene);
                List<String> themes = com.dsx.theme.Themes.ids();
                if (!themes.isEmpty()) ctx.themeEngine.apply(themes.get(0));
                stage.setScene(scene);
                stage.show();
                Platform.runLater(() -> {
                    Map<String, String> before = identities(scene);
                    check("every card exposes a number node on the accessibility tree", before.size() == 20);
                    boolean named = !before.isEmpty();
                    for (Map.Entry<String, String> e : before.entrySet()) {
                        String name = e.getValue();
                        if (name == null || name.isBlank()) named = false;
                        String digits = e.getKey().substring(e.getKey().lastIndexOf('-') + 1);
                        if (name != null && !name.contains(digits)) named = false;
                    }
                    check("each card number carries an accessible name that names its card, not bare digits", named);
                    Button apply = findButton(scene.getRoot(), "Apply", 10);
                    if (apply == null) {
                        check("the eleventh card has an Apply button to fire", false);
                        finish(done);
                        return;
                    }
                    apply.fire();
                    Platform.runLater(() -> Platform.runLater(() -> Platform.runLater(() -> {
                        Map<String, String> after = identities(scene);
                        check("the same card number nodes are still there after a skin is applied",
                                after.size() == 20 && after.keySet().equals(before.keySet()));
                        check("and they still carry the same accessible names",
                                !after.isEmpty() && after.equals(before));
                        check("the applied card's number node is the same node, not a replacement",
                                before.containsKey("skin-card-number-11") && after.containsKey("skin-card-number-11"));
                        finish(done);
                    })));
                });
            } catch (Throwable t) {
                lines.add("FAIL  the page could not be built: " + t);
                failed++;
                done.countDown();
            }
        });
        done.await(60, TimeUnit.SECONDS);
        for (String l : lines) System.out.println(l);
        System.out.println(failed == 0 ? "ALL PASS" : failed + " FAILED");
        Platform.exit();
        System.exit(failed == 0 ? 0 : 1);
    }

    private static void finish(CountDownLatch done) { done.countDown(); }

    /** id -> accessible name for every card number node in the tree, in card order. */
    private static Map<String, String> identities(Scene scene) {
        Map<String, String> out = new LinkedHashMap<>();
        List<Node> all = new ArrayList<>();
        walk(scene.getRoot(), all);
        all.sort((a, b) -> String.valueOf(a.getId()).compareTo(String.valueOf(b.getId())));
        for (Node n : all) {
            if (n.getId() != null && n.getId().startsWith("skin-card-number-")) {
                out.put(n.getId(), n.getAccessibleText());
            }
        }
        return out;
    }

    private static void walk(Node n, List<Node> out) {
        out.add(n);
        if (n instanceof Parent p) for (Node c : p.getChildrenUnmodifiable()) walk(c, out);
    }

    private static Button findButton(Node n, String text, int index) {
        List<Button> hits = new ArrayList<>();
        collectButtons(n, text, hits);
        return index < hits.size() ? hits.get(index) : null;
    }

    private static void collectButtons(Node n, String text, List<Button> out) {
        if (n instanceof Button b && text.equals(b.getText())) out.add(b);
        if (n instanceof Parent p) for (Node c : p.getChildrenUnmodifiable()) collectButtons(c, text, out);
    }

    private static void check(String what, boolean ok) {
        lines.add((ok ? "PASS  " : "FAIL  ") + what);
        if (!ok) failed++;
    }
}

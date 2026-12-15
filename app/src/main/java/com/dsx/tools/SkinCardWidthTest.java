package com.dsx.tools;

import com.dsx.core.Settings;
import com.dsx.i18n.I18n;
import com.dsx.ui.AppContext;
import com.dsx.ui.Shell;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * The skins page, measured in every language: no card may be wider than its column and no run of text inside a card
 * may be laid out wider than the card that holds it.
 *
 * <p>The defect this catches: in a mirrored (Arabic) interface a wrapped label asks for the width of the whole
 * sentence, the card grows to hold it and the paragraph is painted across the capture above it and past the card's
 * edge - measured at 1563 px inside a 370 px card. It passed every test in the suite because none of them laid the page
 * out in Arabic and looked at what the text asked for.
 *
 * <p>It measures the laid-out tree rather than reading the code, so it fails if the wrapping is taken out again,
 * whatever the fix looks like.
 */
public final class SkinCardWidthTest {

    private static int failures;
    private static final double CARD_W = 370;
    private static final double TOLERANCE = 2;

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        if (!ok) failures++;
    }

    public static void main(String[] args) throws Exception {
        // one toolkit per JVM, so every language runs inside a single launch
        java.util.concurrent.CountDownLatch all = new java.util.concurrent.CountDownLatch(1);
        Platform.startup(() -> {
            try {
                for (String lang : new String[] {"ar", "en"}) runOne(lang);
            } catch (Exception e) {
                e.printStackTrace();
                failures++;
            } finally {
                all.countDown();
            }
        });
        all.await();
        System.out.println(failures == 0 ? "ALL PASS" : failures + " FAILED");
        System.exit(failures == 0 ? 0 : 1);
    }

    private static void runOne(String lang) throws Exception {
        Path tmp = Files.createTempDirectory("skin-width-" + lang);
        final int[] result = {0};
        final String[] worst = {""};
        final double[] widest = {0};
        I18n.set(lang);
        {
            try {
                AppContext ctx = new AppContext(new Settings(tmp.resolve("settings.json")));
                Stage stage = new Stage();
                Shell shell = new Shell(ctx, stage);
                Scene scene = new Scene(shell, 1280, 720);
                java.net.URL css = SkinCardWidthTest.class.getResource("/app.css");
                if (css != null) {
                    ctx.themeEngine.setAppCss(css.toExternalForm());
                    scene.getStylesheets().add(css.toExternalForm());
                }
                ctx.themeEngine.register(scene);
                List<String> ids = com.dsx.theme.Themes.ids();
                if (!ids.isEmpty()) ctx.themeEngine.apply(ids.get(0));
                stage.setScene(scene);
                stage.show();
                shell.show("skins");
                scene.getRoot().applyCss();
                scene.getRoot().layout();
                List<Parent> cards = new ArrayList<>();
                findCards(scene.getRoot(), cards);
                result[0] = cards.size();
                for (Parent card : cards) {
                    double w = card.getLayoutBounds().getWidth();
                    if (w > widest[0]) { widest[0] = w; worst[0] = "the card itself"; }
                    for (Node child : card.getChildrenUnmodifiable()) {
                        double cw = child.getLayoutBounds().getWidth();
                        if (cw > widest[0]) { widest[0] = cw; worst[0] = child.getClass().getSimpleName(); }
                    }
                    for (Node n : com.dsx.i18n.I18n.rtl() ? descendants(card) : java.util.List.<Node>of()) {
                        String text = null;
                        javafx.scene.text.Font font = null;
                        if (n instanceof javafx.scene.control.Labeled l && l.isWrapText()) {
                            text = l.getText();
                            font = l.getFont();
                        } else if (n instanceof javafx.scene.text.Text t) {
                            text = t.getText();
                            font = t.getFont();
                        }
                        if (text == null || text.isEmpty() || text.indexOf('\n') >= 0) continue;
                        javafx.scene.text.Text measure = new javafx.scene.text.Text(text);
                        if (font != null) measure.setFont(font);
                        double natural = measure.getLayoutBounds().getWidth();
                        if (natural > widest[0]) { widest[0] = natural; worst[0] = "an unbroken run of text"; }
                    }
                }
            } catch (Exception e) {
                e.printStackTrace();
                result[0] = -1;
            }
        }
        check(lang + ": the skins page laid out with " + result[0] + " cards", result[0] > 0);
        check(lang + ": the widest thing inside a card is " + Math.round(widest[0]) + " px (" + worst[0]
                        + "), and the card is " + (int) CARD_W + " px",
                widest[0] <= CARD_W + TOLERANCE);
    }

    private static List<Node> descendants(Node n) {
        List<Node> all = new ArrayList<>();
        if (n instanceof Parent p) {
            for (Node c : p.getChildrenUnmodifiable()) {
                all.add(c);
                all.addAll(descendants(c));
            }
        }
        return all;
    }

    private static void findCards(Node n, List<Parent> out) {
        if (n instanceof Parent p) {
            boolean hasCapture = false;
            for (Node c : p.getChildrenUnmodifiable()) {
                if (c instanceof javafx.scene.image.ImageView) hasCapture = true;
            }
            if (hasCapture) out.add(p);
            for (Node c : p.getChildrenUnmodifiable()) findCards(c, out);
        }
    }
}

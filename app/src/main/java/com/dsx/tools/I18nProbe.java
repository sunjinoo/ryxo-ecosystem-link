package com.dsx.tools;

import com.dsx.core.Settings;
import com.dsx.i18n.I18n;
import com.dsx.ui.AppContext;
import com.dsx.ui.Shell;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Labeled;
import javafx.scene.text.Text;
import javafx.stage.Stage;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Draws every page in one language and reports two things a translated interface can get wrong without anyone
 * noticing: a string the table cannot answer (so the page falls back to English) and a label whose text does not
 * fit the space it was given (the Arabic line is often the longer one).
 *
 * Usage: I18nProbe [lang] [width] [height]
 */
public final class I18nProbe {

    private static final String[] VIEWS = {
            "dashboard", "themes", "themestudio", "skins", "chrome", "files", "studio", "iconstudio",
            "desktop", "widgetstudio", "integration", "assistant", "monitors", "gaming", "automation",
            "clipboard", "startx", "launcher", "profiles", "recovery", "modforge",
            "components", "system", "settings", "about"
    };

    public static void main(String[] args) throws Exception {
        String lang = args.length > 0 ? args[0] : "ar";
        double w = args.length > 1 ? Double.parseDouble(args[1]) : 1280;
        double h = args.length > 2 ? Double.parseDouble(args[2]) : 720;
        Path tmp = Files.createTempDirectory("i18n-probe");
        I18n.set(lang);
        Platform.startup(() -> {
            try {
                AppContext ctx = new AppContext(new Settings(tmp.resolve("settings.json")));
                Stage stage = new Stage();
                Shell shell = new Shell(ctx, stage);
                Scene scene = new Scene(shell, w, h);
                java.net.URL css = I18nProbe.class.getResource("/app.css");
                if (css != null) {
                    ctx.themeEngine.setAppCss(css.toExternalForm());
                    scene.getStylesheets().add(css.toExternalForm());
                }
                ctx.themeEngine.register(scene);
                List<String> themes = com.dsx.theme.Themes.ids();
                if (!themes.isEmpty()) ctx.themeEngine.apply(themes.get(0));
                stage.setScene(scene);
                stage.show();

                int clipped = 0;
                for (String id : VIEWS) {
                    try {
                        shell.show(id);
                    } catch (Exception e) {
                        System.out.println("PAGE " + id + " failed: " + e);
                        continue;
                    }
                    scene.getRoot().applyCss();
                    scene.getRoot().layout();
                    List<String> problems = clipReport(scene.getRoot(), w);
                    clipped += problems.size();
                    // Two different things were being added together. A label whose text needs more room than its box
                    // is a real defect in any direction. A node whose mirrored coordinates land past the window edge
                    // is not evidence of anything in a right-to-left layout: the same card that paints inside the
                    // window measures at 1303 px there, which is why the Settings page looked broken by this count and
                    // is plainly fine in a capture. They are counted and printed apart.
                    long textFit = problems.stream().filter(p -> p.startsWith("Label") || p.startsWith("Text")
                            || p.startsWith("TextFlow")).count();
                    System.out.println("PAGE " + id + " textfit=" + textFit + " geometry="
                            + (problems.size() - textFit));
                    for (String p : problems) System.out.println("   " + p);
                    List<String> wide = new ArrayList<>();
                    widest(scene.getRoot(), wide);
                    wide.sort((a, b) -> Double.compare(Double.parseDouble(b.split(" ")[0]), Double.parseDouble(a.split(" ")[0])));
                    for (int i = 0; i < Math.min(4, wide.size()); i++) System.out.println("   WIDE " + wide.get(i));
                }
                System.out.println("MISSING_KEYS " + I18n.missing().size());
                for (String k : I18n.missing()) System.out.println("   " + k.replace("\n", "\\n"));
                System.out.println("CLIPPED_TOTAL " + clipped);
            } catch (Throwable t) {
                t.printStackTrace();
            }
            Platform.exit();
            System.exit(0);
        });
    }

    /** A label whose text is wider than the box it was given, or a node pushed past the window's right edge. */
    private static List<String> clipReport(Node root, double sceneWidth) {
        List<String> out = new ArrayList<>();
        walk(root, out, sceneWidth);
        return out;
    }

    /** The widest text-bearing nodes on the page, to find what pushes an RTL layout wider than the window. */
    private static void widest(Node n, List<String> out) {
        if (n instanceof javafx.scene.control.Labeled l && l.getText() != null && !l.getText().isBlank() && l.getWidth() > 0) {
            String t = l.getText().replace("\n", " ");
            out.add(String.format(java.util.Locale.ROOT, "%.0f wrap=%s %s [%s]", l.getWidth(), l.isWrapText(),
                    l.getClass().getSimpleName(), t.length() > 45 ? t.substring(0, 45) : t));
        }
        if (n instanceof javafx.scene.Parent par) for (Node c : par.getChildrenUnmodifiable()) widest(c, out);
    }

    private static void walk(Node n, List<String> out, double sceneWidth) {
        if (n instanceof Labeled l) {
            String text = l.getText();
            if (text != null && !text.isBlank() && !l.isWrapText() && l.getWidth() > 0) {
                Text measure = new Text(text);
                measure.setFont(l.getFont());
                double need = measure.getLayoutBounds().getWidth();
                double have = l.getWidth() - l.getInsets().getLeft() - l.getInsets().getRight();
                if (need > have + 2) {
                    out.add(String.format("%s needs %.0f has %.0f [%s]",
                            l.getClass().getSimpleName(), need, have, text.length() > 60 ? text.substring(0, 60) + "..." : text));
                }
            }
        }
        if (n.getLocalToSceneTransform() != null && n.getScene() != null && n.isVisible()) {
            double maxX = n.localToScene(n.getBoundsInLocal()).getMaxX();
            if (maxX > sceneWidth + 2) {
                String label = n.getClass().getSimpleName();
                if (n instanceof Labeled l && l.getText() != null) {
                    label += " [" + (l.getText().length() > 40 ? l.getText().substring(0, 40) : l.getText()) + "]";
                }
                StringBuilder chain = new StringBuilder();
                for (Node q = n.getParent(); q != null && chain.length() < 160; q = q.getParent()) {
                    chain.append(q.getClass().getSimpleName()).append('(').append((int) q.getBoundsInLocal().getWidth()).append(")>");
                }
                out.add(String.format("past the edge: %s at %.0f > %.0f via %s", label, maxX, sceneWidth, chain));
            }
        }
        if (n instanceof Parent p) {
            for (Node c : p.getChildrenUnmodifiable()) walk(c, out, sceneWidth);
        }
    }
}

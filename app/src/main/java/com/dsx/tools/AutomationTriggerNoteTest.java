package com.dsx.tools;

import com.dsx.components.Editions;
import com.dsx.core.Settings;
import com.dsx.ui.AppContext;
import com.dsx.ui.Shell;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.stage.Stage;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;

/**
 * The Automation page never points at a page the edition does not have.
 *
 * <p>Its game-detected trigger used to say "depends on gaming mode detection, see that page" in every edition, and Lite
 * has no Gaming page: the reviewer reading the candidate found a Lite user being sent to look at something the edition
 * does not contain. The sentence keeps the part that is true everywhere and drops the pointer where the page is absent.
 *
 * <p>This asserts both halves, in both directions: an edition with gaming keeps the pointer, an edition without it does
 * not. Removing the condition in either direction fails here, which is the only way this stays fixed when the page is
 * next touched.
 *
 * <p>Needs a display; the suite runs it under a virtual one.
 */
public final class AutomationTriggerNoteTest {


    public static void main(String[] args) throws Exception {
        List<String> failures = new ArrayList<>();
        CountDownLatch done = new CountDownLatch(1);
        Path tmp = Files.createTempDirectory("automation-note");
        Platform.startup(() -> {
            try {
                for (String edition : new String[]{"infinity", "lite"}) {
                    Editions.setActive(edition);
                    for (String lang : new String[]{"en", "ar"}) {
                        com.dsx.i18n.I18n.set(lang);
                        String row = gameRow(tmp, edition + "-" + lang);
                        boolean gaming = Editions.has("gaming");
                        boolean pointed = row.contains(com.dsx.i18n.T.t("depends on gaming mode detection, see that page"));
                        System.out.println((pointed == gaming ? "PASS  " : "FAIL  ") + edition + "/" + lang
                                + "  gaming page " + (gaming ? "present" : "absent") + ", pointer "
                                + (pointed ? "present" : "absent") + "  \"" + row + "\"");
                        if (pointed != gaming) {
                            failures.add(edition + "/" + lang + ": the note "
                                    + (pointed ? "points at a page this edition does not have" : "lost its pointer"));
                        }
                        // The part that is true in every edition has to survive both ways.
                        if (!row.contains(com.dsx.i18n.T.t("depends on gaming mode detection"))) {
                            System.out.println("FAIL  " + edition + "/" + lang + "  the note no longer says what it depends on");
                            failures.add(edition + "/" + lang + ": the note lost the part that is true everywhere");
                        }
                    }
                }
            } catch (Throwable t) {
                t.printStackTrace();
                failures.add("the check itself threw: " + t);
            } finally {
                done.countDown();
            }
        });
        done.await();
        if (!failures.isEmpty()) {
            System.out.println("AutomationTriggerNoteTest: " + failures.size() + " failure(s)");
            for (String f : failures) System.out.println("  " + f);
            System.exit(1);
        }
        System.out.println("AutomationTriggerNoteTest: ok, the pointer is there only where the page is");
        System.exit(0);
    }

    /** The game-detected row as a person reads it on the Automation page in this edition. */
    private static String gameRow(Path tmp, String tag) throws Exception {
        AppContext ctx = new AppContext(new Settings(tmp.resolve("settings-" + tag + ".json")));
        Stage stage = new Stage();
        Shell shell = new Shell(ctx, stage);
        Scene scene = new Scene(shell, 1400, 900);
        java.net.URL css = AutomationTriggerNoteTest.class.getResource("/app.css");
        if (css != null) {
            ctx.themeEngine.setAppCss(css.toExternalForm());
            scene.getStylesheets().add(css.toExternalForm());
        }
        ctx.themeEngine.register(scene);
        stage.setScene(scene);
        stage.show();
        shell.show("automation");
        shell.applyCss();
        shell.layout();
        List<Node> all = new ArrayList<>();
        walk(shell, all);
        String found = null;
        for (Node n : all) {
            if (n instanceof Label l && l.getText() != null && l.getStyleClass().contains("metric-note")
                    && l.getText().contains(com.dsx.i18n.T.t("depends on gaming mode detection"))) {
                found = l.getText();
            }
        }
        stage.close();
        if (found == null) throw new IllegalStateException("the Automation page has no game-detected row in " + tag);
        return found;
    }

    private static void walk(Parent root, List<Node> out) {
        for (Node n : root.getChildrenUnmodifiable()) {
            out.add(n);
            if (n instanceof Parent p) walk(p, out);
        }
    }
}

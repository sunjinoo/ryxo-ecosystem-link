package com.dsx.tools;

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
 * A page never promises what the platform refuses at the point of use.
 *
 * <p>The Icon Studio subtitle offered to put an icon straight onto an application's shortcut, and on Windows
 * {@code IconTargets.apply} throws instead, in words: the shortcut API is not there. So the page promised something
 * the same page then refused. The subtitle is a platform fact now: where shortcuts can take an icon it says so, and
 * where they cannot it does not.
 *
 * <p>The OS name is the property the code itself reads, so it is set here and put back afterwards. Removing the
 * condition fails this in both directions, which is what keeps the two sentences from drifting apart again.
 *
 * <p>Needs a display; the suite runs it under a virtual one.
 */
public final class PlatformSubtitleTest {

    public static void main(String[] args) throws Exception {
        List<String> failures = new ArrayList<>();
        CountDownLatch done = new CountDownLatch(1);
        Path tmp = Files.createTempDirectory("platform-subtitle");
        Platform.startup(() -> {
            String real = System.getProperty("os.name");
            try {
                for (String os : new String[]{"Linux", "Windows 11"}) {
                    System.setProperty("os.name", os);
                    boolean writable = com.dsx.icons.IconTargets.shortcutsWritable();
                    for (String lang : new String[]{"en", "ar"}) {
                        com.dsx.i18n.I18n.set(lang);
                        String sub = subtitle(tmp, os + "-" + lang);
                        String promise = com.dsx.i18n.T.t(
                                "Design an icon, export it as a multi-size .ico, or put it straight onto an application's shortcut.");
                        boolean promises = sub.equals(promise);
                        boolean should = "Linux".equals(os) && writable;
                        System.out.println((promises == should ? "PASS  " : "FAIL  ") + os + "/" + lang
                                + "  shortcut " + (writable ? "possible" : "refused") + ", subtitle "
                                + (promises ? "offers it" : "does not offer it") + "  \"" + sub + "\"");
                        if (promises != should) {
                            failures.add(os + "/" + lang + ": the subtitle "
                                    + (promises ? "promises a shortcut this platform refuses" : "dropped a shortcut it can do"));
                        }
                        if (!sub.contains(".ico")) {
                            failures.add(os + "/" + lang + ": the subtitle no longer says what the page does export");
                        }
                    }
                }
            } catch (Throwable t) {
                t.printStackTrace();
                failures.add("the check itself threw: " + t);
            } finally {
                System.setProperty("os.name", real);
                done.countDown();
            }
        });
        done.await();
        if (!failures.isEmpty()) {
            System.out.println("PlatformSubtitleTest: " + failures.size() + " failure(s)");
            for (String f : failures) System.out.println("  " + f);
            System.exit(1);
        }
        System.out.println("PlatformSubtitleTest: ok, the subtitle offers a shortcut only where one can be written");
        System.exit(0);
    }

    /** The Icon Studio subtitle as a person reads it. */
    private static String subtitle(Path tmp, String tag) throws Exception {
        AppContext ctx = new AppContext(new Settings(tmp.resolve("settings-" + tag + ".json")));
        Stage stage = new Stage();
        Shell shell = new Shell(ctx, stage);
        Scene scene = new Scene(shell, 1400, 900);
        java.net.URL css = PlatformSubtitleTest.class.getResource("/app.css");
        if (css != null) {
            ctx.themeEngine.setAppCss(css.toExternalForm());
            scene.getStylesheets().add(css.toExternalForm());
        }
        ctx.themeEngine.register(scene);
        stage.setScene(scene);
        stage.show();
        shell.show("iconstudio");
        shell.applyCss();
        shell.layout();
        List<Node> all = new ArrayList<>();
        walk(shell, all);
        String found = null;
        for (Node n : all) {
            if (n instanceof Label l && l.getText() != null && l.getStyleClass().contains("section-sub")
                    && l.getText().contains(".ico")) {
                found = l.getText();
            }
        }
        stage.close();
        if (found == null) throw new IllegalStateException("the Icon Studio page has no subtitle in " + tag);
        return found;
    }

    private static void walk(Parent root, List<Node> out) {
        for (Node n : root.getChildrenUnmodifiable()) {
            out.add(n);
            if (n instanceof Parent p) walk(p, out);
        }
    }
}

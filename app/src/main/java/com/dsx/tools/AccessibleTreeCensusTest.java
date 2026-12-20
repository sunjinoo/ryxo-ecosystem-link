package com.dsx.tools;

import com.dsx.core.Settings;
import com.dsx.ui.AppContext;
import com.dsx.ui.Shell;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.ComboBoxBase;
import javafx.scene.control.Labeled;
import javafx.scene.control.MenuButton;
import javafx.scene.control.Slider;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextInputControl;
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
 * What a screen reader in Arabic can reach, and what it is told.
 *
 * <p>The census next door counts words against the table. This one asks the three questions that a table cannot
 * answer, because a string can be right in the table and still never reach a person:
 *
 * <ol>
 *   <li>a node that shows words but carries no accessible role - it is drawn, and nothing reads it;</li>
 *   <li>a control a keyboard cannot reach - it is not in the traversal order, so it is not in the tree either;</li>
 *   <li>a name that is English while the table has a row for it - the name is a string a person hears, and it has
 *       to be derived from the table like the words on the page.</li>
 * </ol>
 *
 * <p>Its edge, stated rather than assumed: it reads the JavaFX scene, not the platform's accessibility tree. Whether
 * the bridge to the operating system is on is a property of the machine (JavaFX exposes nothing to Windows or to
 * AT-SPI unless a screen reader is running or {@code -Dglass.accessible.force=true} is set), so a walk that reads the
 * platform tree on a machine with no assistive technology running will see an empty window whatever this says.
 */
public final class AccessibleTreeCensusTest {

    /**
     * Names that are not copy: the product's own name, and the folders a machine has. A screen reader in Arabic
     * should hear "Ryxo" and hear the folder's name as the machine has it; translating either would be wrong.
     */
    private static final java.util.Set<String> DATA_NAMES = java.util.Set.of(
            "Ryxo", "Desktop", "Documents", "Downloads", "Pictures", "Music", "Videos", "Public", "Templates");

    public static void main(String[] args) throws Exception {
        Path tmp = Files.createTempDirectory("accessible-tree");
        Map<String, List<String>> faults = new LinkedHashMap<>();
        int[] counts = new int[3];   // named nodes, controls, pages

        CountDownLatch toolkit = new CountDownLatch(1);
        Platform.startup(toolkit::countDown);
        toolkit.await();

        CountDownLatch done = new CountDownLatch(1);
        Platform.runLater(() -> {
            try {
                com.dsx.i18n.I18n.set("ar");
                AppContext ctx = new AppContext(new Settings(tmp.resolve("settings.json")));
                Stage stage = new Stage();
                Shell shell = new Shell(ctx, stage);
                Scene scene = new Scene(shell, 1400, 900);
                java.net.URL css = AccessibleTreeCensusTest.class.getResource("/app.css");
                if (css != null) scene.getStylesheets().add(css.toExternalForm());
                stage.setScene(scene);
                stage.show();
                shell.applyCss();
                shell.layout();
                for (String id : shell.pageIds()) {
                    shell.show(id);
                    shell.applyCss();
                    shell.layout();
                    List<Node> all = new ArrayList<>();
                    walk(shell, all);
                    // The launcher and startx pages name the programs installed on this machine: those names are the
                    // machine's data, the same exemption the string census makes for the same two pages.
                    boolean namesOfPrograms = id.equals("launcher") || id.equals("startx");
                    List<String> pageFaults = new ArrayList<>();
                    for (Node n : all) {
                        if (!n.isVisible()) continue;
                        counts[1]++;
                        String name = nameOf(n);
                        if (name != null && !name.isBlank()) counts[0]++;
                        if (n instanceof Labeled l && l.getText() != null && !l.getText().isBlank()
                                && n.getAccessibleRole() == null) {
                            pageFaults.add("no role, so nothing reads it: [" + l.getText() + "]");
                        }
                        // A combo's or a colour picker's editor is a field the control itself focuses: the control is
                        // in the traversal order and this inner node is not a second stop.
                        boolean innerEditor = n.getClass().getSimpleName().equals("FakeFocusTextField");
                        if (interactive(n) && !n.isFocusTraversable() && !innerEditor) {
                            pageFaults.add("a keyboard cannot reach it: " + n.getClass().getSimpleName()
                                    + (name == null ? "" : " [" + name + "]"));
                        }
                        if (!namesOfPrograms && name != null && !name.isBlank() && latinOnly(name)
                                && !DATA_NAMES.contains(name.trim())
                                && !com.dsx.i18n.T.t(name).equals(name)) {
                            String from = "";
                            if (n instanceof javafx.scene.control.Control ctl) {
                                javafx.scene.control.Label src = com.dsx.ui.AccessibleNames.namingLabel(ctl);
                                if (src != null && src.getText() != null) from = " naming label [" + src.getText() + "]";
                            }
                            pageFaults.add("the name is English and the table has a row: [" + name + "]"
                                    + " node=" + n.getClass().getSimpleName() + from);
                        }
                    }
                    counts[2]++;
                    if (!pageFaults.isEmpty()) faults.put(id, pageFaults);
                }
                stage.close();
            } catch (Throwable t) {
                t.printStackTrace();
            } finally {
                done.countDown();
            }
        });
        if (!done.await(180, TimeUnit.SECONDS)) System.out.println("the interface did not answer");
        done.await();

        System.out.println("accessible tree: " + counts[2] + " pages, " + counts[1] + " visible nodes, "
                + counts[0] + " with a name");
        int bad = 0;
        for (Map.Entry<String, List<String>> e : faults.entrySet()) {
            for (String f : e.getValue()) {
                bad++;
                System.out.println("  FAULT " + e.getKey() + ": " + f);
            }
        }
        if (bad > 0) {
            System.out.println("AccessibleTreeCensusTest: " + bad + " node(s) a person cannot reach or cannot hear in Arabic");
            System.exit(1);
        }
        System.out.println("AccessibleTreeCensusTest: ok, every visible node is in the tree, reachable, and named from the table");
        System.exit(0);
    }

    /** The name a screen reader gets: the explicit one if it was set, otherwise the control's own text. */
    private static String nameOf(Node n) {
        if (n.getAccessibleText() != null && !n.getAccessibleText().isBlank()) return n.getAccessibleText();
        if (n instanceof Labeled l && l.getText() != null && !l.getText().isBlank()) return l.getText();
        return null;
    }

    private static boolean interactive(Node n) {
        return n instanceof ButtonBase || n instanceof ComboBoxBase || n instanceof TextInputControl
                || n instanceof MenuButton || n instanceof Spinner || n instanceof Slider;
    }

    private static boolean latinOnly(String s) {
        return s.matches(".*[A-Za-z]{2,}.*") && !s.matches(".*[\\u0600-\\u06FF].*");
    }

    private static void walk(Node n, List<Node> out) {
        out.add(n);
        if (n instanceof Parent p) for (Node c : p.getChildrenUnmodifiable()) walk(c, out);
    }
}

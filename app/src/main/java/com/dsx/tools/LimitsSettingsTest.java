package com.dsx.tools;

import com.dsx.core.Settings;
import com.dsx.system.ResourceLimits;
import com.dsx.ui.AppContext;
import com.dsx.ui.Shell;
import com.dsx.ui.views.SettingsView;
import com.dsx.ui.views.SystemView;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Slider;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextField;
import javafx.stage.Stage;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * The resource limits live in Settings, and the values move with them.
 *
 * <p>A limit that resets because its key moved is the quiet kind of regression: nothing errors, the person finds out
 * weeks later that the cap they set is gone. So every case here reads the settings file itself after the control is
 * touched, and reads it again through a fresh Settings built from the same file, and checks the other limits and an
 * unrelated setting are untouched.
 *
 * <p>The System page keeps the measurement of what the machine gives, and is checked to carry no editable control of
 * its own: a limit that can be set in two places is a limit that disagrees with itself.
 */
public final class LimitsSettingsTest {

    private static final AtomicInteger failures = new AtomicInteger();
    private static final List<String> lines = new ArrayList<>();

    public static void main(String[] args) throws Exception {
        Path tmp = Files.createTempDirectory("limits-settings");
        CountDownLatch done = new CountDownLatch(1);
        Platform.startup(() -> {
            try {
                run(tmp);
            } catch (Throwable t) {
                t.printStackTrace();
                failures.incrementAndGet();
            } finally {
                done.countDown();
            }
        });
        done.await(120, TimeUnit.SECONDS);
        for (String l : lines) System.out.println(l);
        System.out.println(failures.get() == 0 ? "ALL PASS" : failures.get() + " FAILED");
        Platform.exit();
        System.exit(failures.get() == 0 ? 0 : 1);
    }

    private static void run(Path tmp) throws Exception {
        Path file = tmp.resolve("settings.json");

        // A settings file written before this card existed: the three limits under the keys they have always used,
        // a memory figure that is not one of the offered steps, and an unrelated setting that must not move.
        Settings before = new Settings(file);
        before.load();
        before.set(ResourceLimits.MEMORY, 3072);
        before.set(ResourceLimits.DOWNLOADS, 3);
        before.set(ResourceLimits.THREADS, 5);
        before.set("metrics.intervalMs", 2000);
        before.save();

        Settings ctxSettings = new Settings(file);
        ctxSettings.load();
        AppContext ctx = new AppContext(ctxSettings);
        Stage stage = new Stage();
        Shell shell = new Shell(ctx, stage);
        SettingsView view = new SettingsView(ctx, shell);
        view.onShow();

        ComboBox<?> memory = (ComboBox<?>) find(view.node(), "limit-memory");
        ComboBox<?> downloads = (ComboBox<?>) find(view.node(), "limit-downloads");
        ComboBox<?> threads = (ComboBox<?>) find(view.node(), "limit-threads");
        check("the Settings page carries a memory limit control", memory != null);
        check("the Settings page carries a downloads limit control", downloads != null);
        check("the Settings page carries a threads limit control", threads != null);
        if (memory == null || downloads == null || threads == null) return;

        check("a memory limit saved before this card existed is shown, not reset", Integer.valueOf(3072).equals(memory.getValue()));
        check("that saved figure is offered as it is, not snapped to a nearby step",
                memory.getItems().contains(3072));
        check("a downloads limit saved before this card existed is shown", Integer.valueOf(3).equals(downloads.getValue()));
        check("a threads limit saved before this card existed is shown", Integer.valueOf(5).equals(threads.getValue()));

        // Change one limit: the file must carry the new value and the other two must not move.
        @SuppressWarnings("unchecked")
        ComboBox<Integer> mem = (ComboBox<Integer>) memory;
        mem.setValue(8192);
        mem.getOnAction().handle(new javafx.event.ActionEvent());
        Settings afterMemory = new Settings(file);
        afterMemory.load();
        check("the new memory limit is written to the settings file", afterMemory.getInt(ResourceLimits.MEMORY, -1) == 8192);
        check("the downloads limit did not move when the memory limit changed",
                afterMemory.getInt(ResourceLimits.DOWNLOADS, -1) == 3);
        check("the threads limit did not move when the memory limit changed",
                afterMemory.getInt(ResourceLimits.THREADS, -1) == 5);
        check("an unrelated setting did not move", afterMemory.getInt("metrics.intervalMs", -1) == 2000);

        @SuppressWarnings("unchecked")
        ComboBox<Integer> dl = (ComboBox<Integer>) downloads;
        dl.setValue(6);
        dl.getOnAction().handle(new javafx.event.ActionEvent());
        @SuppressWarnings("unchecked")
        ComboBox<Integer> th = (ComboBox<Integer>) threads;
        th.setValue(8);
        th.getOnAction().handle(new javafx.event.ActionEvent());

        // A fresh reader of the same file: this is what the app sees the next time it starts.
        Settings reopened = new Settings(file);
        reopened.load();
        check("the memory limit survives a restart", reopened.getInt(ResourceLimits.MEMORY, -1) == 8192);
        check("the downloads limit survives a restart", reopened.getInt(ResourceLimits.DOWNLOADS, -1) == 6);
        check("the threads limit survives a restart", reopened.getInt(ResourceLimits.THREADS, -1) == 8);

        // And the limits are read by the thing that spends them, not only stored.
        ResourceLimits limits = new ResourceLimits(reopened);
        check("the limit the model threads are taken from is the saved one",
                limits.threadsForModel() == Math.min(Runtime.getRuntime().availableProcessors(), 8));
        check("the download allowance obeys the saved limit", limits.downloadsAllowed(8) == 6);

        // The configured-versus-measured table sits beside the controls that set them.
        check("the Settings page shows what this machine gives, beside the controls",
                labelTexts(view.node()).contains(com.dsx.i18n.T.t("This machine")));
        check("the Settings page shows the column of values the person set",
                labelTexts(view.node()).contains(com.dsx.i18n.T.t("You set")));
        check("the saved memory figure appears in that table",
                labelTexts(view.node()).contains("3072 MB"));

        // The System page reports what the machine gives, sets nothing, and carries no second copy of the table.
        SystemView system = new SystemView(ctx);
        system.onShow();
        List<Node> editable = editableControls(system.node());
        check("the System page carries no control that changes a limit: " + editable.size() + " found", editable.isEmpty());
        List<String> systemText = labelTexts(system.node());
        check("the System page no longer carries the configured-versus-measured table",
                !systemText.contains(com.dsx.i18n.T.t("You set")));
        check("the System page sends the reader to the page that sets them",
                systemText.contains(com.dsx.i18n.T.t("The limits are set in Settings, beside what this machine gives.")));
    }

    /** The control with this id, found by walking the page: lookup() does not reach a scroll pane's content. */
    private static Node find(Node node, String id) {
        if (id.equals(node.getId())) return node;
        if (node instanceof javafx.scene.control.ScrollPane sp && sp.getContent() != null) {
            Node hit = find(sp.getContent(), id);
            if (hit != null) return hit;
        }
        if (node instanceof Parent p) {
            for (Node child : p.getChildrenUnmodifiable()) {
                Node hit = find(child, id);
                if (hit != null) return hit;
            }
        }
        return null;
    }

    /** Every control on a page a person could change a setting with. */
    private static List<Node> editableControls(Node node) {
        List<Node> out = new ArrayList<>();
        if (node instanceof ComboBox || node instanceof Spinner || node instanceof Slider
                || node instanceof TextField || node instanceof CheckBox) {
            out.add(node);
        }
        if (node instanceof javafx.scene.control.ScrollPane sp && sp.getContent() != null) out.addAll(editableControls(sp.getContent()));
        if (node instanceof Parent p) for (Node child : p.getChildrenUnmodifiable()) out.addAll(editableControls(child));
        return out;
    }

    /** Every label's text on a page, so a check can ask whether a table or a pointer is there. */
    private static List<String> labelTexts(Node node) {
        List<String> out = new ArrayList<>();
        if (node instanceof javafx.scene.control.Labeled l && l.getText() != null) out.add(l.getText());
        // The pages put their cards in a scroll pane, whose content is not one of its children.
        if (node instanceof javafx.scene.control.ScrollPane sp && sp.getContent() != null) out.addAll(labelTexts(sp.getContent()));
        if (node instanceof javafx.scene.Parent p) for (Node c : p.getChildrenUnmodifiable()) out.addAll(labelTexts(c));
        return out;
    }

    private static void check(String what, boolean ok) {
        lines.add((ok ? "PASS " : "FAIL ") + what);
        if (!ok) failures.incrementAndGet();
    }
}

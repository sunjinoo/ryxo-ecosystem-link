package com.dsx.tools;

import com.dsx.core.Settings;
import com.dsx.ui.AppContext;
import com.dsx.ui.Shell;
import com.dsx.ui.views.StudioView;
import com.dsx.widgets.Widget;
import com.dsx.widgets.WidgetHost;
import com.dsx.widgets.WidgetKind;
import javafx.application.Platform;
import javafx.stage.Stage;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Headless proof that a panel removed in the Visual Studio stays removed, and that undo brings it back.
 *
 * <p>The canvas is a picture of the widget records, so removing an entry from the picture alone puts it straight back
 * the next time the picture is rebuilt. The check that matters is therefore not what the canvas holds after a removal
 * but what a fresh reader of the records finds: that is the thing the user sees when the app starts again.
 *
 * <p>Runs on the real StudioView, the real WidgetHost and a real settings file in a temporary folder, so the save is
 * exercised rather than mocked. The steps are chained through the JavaFX queue rather than called in a row, because
 * that is the order a person produces them in: the page redraws from a queued callback between one click and the next.
 * Needs a display; the suite runs it under a virtual one.
 */
public final class StudioRemoveTest {

    private static final AtomicInteger failures = new AtomicInteger();

    public static void main(String[] args) throws Exception {
        Path tmp = Files.createTempDirectory("studio-remove");
        CountDownLatch done = new CountDownLatch(1);
        Platform.startup(() -> {
            try {
                chain(tmp, done);
            } catch (Throwable t) {
                t.printStackTrace();
                failures.incrementAndGet();
                done.countDown();
            }
        });
        done.await(120, java.util.concurrent.TimeUnit.SECONDS);
        System.out.println(failures.get() == 0 ? "ALL PASS" : failures.get() + " FAILED");
        Platform.exit();
        System.exit(failures.get() == 0 ? 0 : 1);
    }

    private static void chain(Path tmp, CountDownLatch done) throws Exception {
        AppContext ctx = new AppContext(new Settings(tmp.resolve("settings.json")));
        Stage stage = new Stage();
        Shell shell = new Shell(ctx, stage);
        StudioView view = new StudioView(ctx, shell);
        view.onShow();

        List<Runnable> steps = new ArrayList<>();
        Widget[] ids = new Widget[2];

        steps.add(() -> {
            ids[0] = ctx.widgets.add(WidgetKind.CLOCK);
            ids[1] = ctx.widgets.add(WidgetKind.NOTES);
            failures.addAndGet(check("two panels were added", ctx.widgets.widgets().size() == 2));
        });

        steps.add(() -> {
            view.removeWidget(ids[0].id);
            failures.addAndGet(check("the removed panel is gone from the records",
                    ctx.widgets.widgets().stream().noneMatch(w -> w.id.equals(ids[0].id))));
            // The defect: read the records again, as a restart would, and see whether it came back.
            WidgetHost reloaded = new WidgetHost(ctx);
            reloaded.load();
            failures.addAndGet(check("and it does not come back when the records are read again",
                    reloaded.widgets().stream().noneMatch(w -> w.id.equals(ids[0].id))));
            failures.addAndGet(check("the panel that was not removed is still there",
                    reloaded.widgets().stream().anyMatch(w -> w.id.equals(ids[1].id))));
        });

        steps.add(() -> {
            view.doUndo();
            WidgetHost afterUndo = new WidgetHost(ctx);
            afterUndo.load();
            failures.addAndGet(check("undo puts the removed panel back in the records",
                    afterUndo.widgets().stream().anyMatch(w -> w.id.equals(ids[0].id))));
            failures.addAndGet(check("and its window is open again", ctx.widgets.isOpen(ids[0].id)));
        });

        steps.add(() -> {
            view.doRedo();
            WidgetHost afterRedo = new WidgetHost(ctx);
            afterRedo.load();
            failures.addAndGet(check("redo removes the panel again",
                    afterRedo.widgets().stream().noneMatch(w -> w.id.equals(ids[0].id))));
            failures.addAndGet(check("and its window is gone again", !ctx.widgets.isOpen(ids[0].id)));
        });

        steps.add(() -> {
            view.clearWidgets();
            WidgetHost afterClear = new WidgetHost(ctx);
            afterClear.load();
            failures.addAndGet(check("clearing removes every panel, and none of them comes back",
                    afterClear.widgets().isEmpty()));
        });

        next(steps, 0, done);
    }

    private static void next(List<Runnable> steps, int i, CountDownLatch done) {
        if (i >= steps.size()) {
            done.countDown();
            return;
        }
        Platform.runLater(() -> {
            try {
                steps.get(i).run();
            } catch (Throwable t) {
                t.printStackTrace();
                failures.incrementAndGet();
            }
            next(steps, i + 1, done);
        });
    }

    private static int check(String what, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        return ok ? 0 : 1;
    }
}

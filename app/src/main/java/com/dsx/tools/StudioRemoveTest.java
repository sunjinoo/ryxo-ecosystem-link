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
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Headless proof that a panel removed in the Visual Studio stays removed.
 *
 * <p>The canvas is a picture of the widget records, so removing an entry from the picture alone puts it straight back
 * the next time the picture is rebuilt. The check that matters is therefore not what the canvas holds after a removal
 * but what a fresh reader of the records finds: that is the thing the user sees when the app starts again.
 *
 * <p>Runs on the real StudioView, the real WidgetHost and a real settings file in a temporary folder, so the save is
 * exercised rather than mocked. Needs a display; the suite runs it under a virtual one.
 */
public final class StudioRemoveTest {

    private static final AtomicInteger failures = new AtomicInteger();

    public static void main(String[] args) throws Exception {
        Path tmp = Files.createTempDirectory("studio-remove");
        java.util.concurrent.CountDownLatch done = new java.util.concurrent.CountDownLatch(1);
        Platform.startup(() -> {
            try {
                run(tmp);
            } catch (Throwable t) {
                t.printStackTrace();
                failures.incrementAndGet();
            }
            System.out.println(failures.get() == 0 ? "ALL PASS" : failures.get() + " FAILED");
            done.countDown();
        });
        done.await(60, java.util.concurrent.TimeUnit.SECONDS);
        Platform.exit();
        System.exit(failures.get() == 0 ? 0 : 1);
    }

    private static void run(Path tmp) throws Exception {
        AppContext ctx = new AppContext(new Settings(tmp.resolve("settings.json")));
        Stage stage = new Stage();
        Shell shell = new Shell(ctx, stage);
        StudioView view = new StudioView(ctx, shell);
        view.onShow();

        Widget a = ctx.widgets.add(WidgetKind.CLOCK);
        Widget b = ctx.widgets.add(WidgetKind.NOTES);
        failures.addAndGet(check("two panels were added", ctx.widgets.widgets().size() == 2));

        view.removeWidget(a.id);
        failures.addAndGet(check("the removed panel is gone from the records",
                ctx.widgets.widgets().stream().noneMatch(w -> w.id.equals(a.id))));

        // The defect: read the records again, as a restart would, and see whether it came back.
        // A fresh host reads the saved records the way the application does when the desktop is restored. load() is
        // called here explicitly because the application, not the constructor, calls it.
        WidgetHost reloaded = new WidgetHost(ctx);
        reloaded.load();
        failures.addAndGet(check("and it does not come back when the records are read again",
                reloaded.widgets().stream().noneMatch(w -> w.id.equals(a.id))));
        failures.addAndGet(check("the panel that was not removed is still there",
                reloaded.widgets().stream().anyMatch(w -> w.id.equals(b.id))));

        view.clearWidgets();
        WidgetHost afterClear = new WidgetHost(ctx);
        afterClear.load();
        failures.addAndGet(check("clearing removes every panel, and none of them comes back",
                afterClear.widgets().isEmpty()));
    }

    private static int check(String what, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        return ok ? 0 : 1;
    }
}

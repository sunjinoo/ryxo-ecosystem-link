package com.dsx.tools;

import com.dsx.core.Notifications;
import com.dsx.core.Settings;
import com.dsx.explorer.Explorer;
import com.dsx.ui.AppContext;
import com.dsx.ui.Shell;
import com.dsx.ui.views.FileActions;
import com.dsx.ui.views.FilesView;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.stage.Stage;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Explorer X, stage 2: renaming and deleting from the Files page change the disk, and the page shows what the disk
 * holds afterwards.
 *
 * <p>The point of the check is that the list is not the truth. Every case here looks at the filesystem after the
 * action, and again through a fresh listing of the page, so a rename that only relabels a row or a delete that only
 * hides one is red. The refusals are checked the same way: the entry is still on disk, and the reason reaches the
 * notification centre, which is where the person reads it.
 *
 * <p>Runs on the real FilesView, the real Explorer and a real temporary folder, under the suite's virtual display.
 */
public final class FilesActionsTest {

    private static final AtomicInteger failures = new AtomicInteger();
    private static final List<String> lines = new ArrayList<>();

    public static void main(String[] args) throws Exception {
        Path root = Files.createTempDirectory("files-actions");
        Files.writeString(root.resolve("a.txt"), "one");
        Files.writeString(root.resolve("b.txt"), "two");
        Files.createDirectory(root.resolve("sub"));
        Files.writeString(root.resolve("sub").resolve("inside.txt"), "kept");
        Files.createDirectory(root.resolve("empty"));
        Path readOnly = Files.createDirectory(root.resolve("readonly"));
        Files.writeString(readOnly.resolve("stuck.txt"), "x");
        Files.setPosixFilePermissions(readOnly, PosixFilePermissions.fromString("r-xr-xr-x"));

        System.setProperty("dsx.filesStart", root.toString());
        CountDownLatch done = new CountDownLatch(1);
        Platform.startup(() -> {
            try {
                run(root);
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

    private static void run(Path root) throws Exception {
        // The answer a dialog gives, before any page is involved: a cancel is not a rename, and neither is leaving
        // the name as it was. A blank answer is passed on so the model can say why a blank name is not a name.
        check("a cancelled rename dialog renames nothing",
                FileActions.readRenameAnswer("a.txt", Optional.empty()) == FileActions.RenameAsk.CANCELLED);
        check("leaving the name as it was is not a rename",
                FileActions.readRenameAnswer("a.txt", Optional.of("  a.txt ")) == FileActions.RenameAsk.UNCHANGED);
        check("a blank answer is passed on to be refused with a reason",
                FileActions.readRenameAnswer("a.txt", Optional.of("   ")) == FileActions.RenameAsk.RENAME);
        check("a new name is a rename",
                FileActions.readRenameAnswer("a.txt", Optional.of("c.txt")) == FileActions.RenameAsk.RENAME);
        check("a dismissed delete dialog deletes nothing", !FileActions.deleteConfirmed(Optional.empty()));
        check("a cancelled delete dialog deletes nothing",
                !FileActions.deleteConfirmed(Optional.of(javafx.scene.control.ButtonType.CANCEL)));
        check("confirming the delete dialog deletes",
                FileActions.deleteConfirmed(Optional.of(javafx.scene.control.ButtonType.OK)));

        AppContext ctx = new AppContext(new Settings(root.resolve("settings.json")));
        Stage stage = new Stage();
        Shell shell = new Shell(ctx, stage);
        FilesView view = new FilesView(ctx, shell);
        view.onShow();

        check("the page lists the folder it was pointed at", names(view).contains("a.txt") && names(view).contains("sub"));
        check("every row carries a Rename and a Delete control", rowButtons(view, "Rename") >= 5 && rowButtons(view, "Delete") >= 5);

        // Rename: the disk changes, and the page shows the disk.
        String problem = view.renameEntry(root.resolve("a.txt"), "renamed.txt");
        check("renaming a file is accepted", problem.isEmpty());
        check("the renamed file is on disk under the new name", Files.exists(root.resolve("renamed.txt")));
        check("the old name is gone from the disk", !Files.exists(root.resolve("a.txt")));
        check("the list shows the new name", names(view).contains("renamed.txt") && !names(view).contains("a.txt"));
        check("a fresh reader of the folder sees the rename too", freshListing(root).contains("renamed.txt"));

        // Name already taken.
        problem = view.renameEntry(root.resolve("renamed.txt"), "b.txt");
        check("renaming onto an existing name is refused", !problem.isEmpty());
        check("the refusal names the reason", problem.contains("already something"));
        check("the refused file keeps its name", Files.exists(root.resolve("renamed.txt")));
        check("the file it would have overwritten is untouched", "two".equals(Files.readString(root.resolve("b.txt"))));
        check("the person is told why in the notification centre", recentSays(ctx, "already something"));

        // Invalid input.
        problem = view.renameEntry(root.resolve("renamed.txt"), "   ");
        check("a blank name is refused as a blank name, not as a name already taken",
                problem.contains("Type a name") && Files.exists(root.resolve("renamed.txt")));
        // A name carrying a separator would move the file somewhere else rather than rename it, so the check is that
        // the file is still where it was and nothing appeared outside the folder.
        Path escaped = root.getParent().resolve("escaped.txt");
        Files.deleteIfExists(escaped);   // a previous run of this check may have left one behind
        problem = view.renameEntry(root.resolve("renamed.txt"), "../escaped.txt");
        check("a name carrying a folder separator is refused", !problem.isEmpty()
                && Files.exists(root.resolve("renamed.txt")) && !Files.exists(escaped));
        problem = view.renameEntry(root.resolve("renamed.txt"), "..");
        check("a dot name is refused", !problem.isEmpty() && Files.exists(root.resolve("renamed.txt")));

        // A file in a folder that cannot be written to: the reason arrives and nothing moves.
        problem = view.renameEntry(root.resolve("readonly").resolve("stuck.txt"), "loose.txt");
        check("a rename the filesystem refuses says so", !problem.isEmpty());
        check("the file that could not be renamed is still there",
                Files.exists(root.resolve("readonly").resolve("stuck.txt")));

        // Delete a file.
        problem = view.deleteEntry(root.resolve("renamed.txt"));
        check("deleting a file is accepted", problem.isEmpty());
        check("the deleted file is gone from the disk", !Files.exists(root.resolve("renamed.txt")));
        check("the list no longer shows it", !names(view).contains("renamed.txt"));
        check("a fresh reader of the folder does not find it either", !freshListing(root).contains("renamed.txt"));
        check("the deletion is announced to the person", recentSays(ctx, "Deleted renamed.txt"));

        // A non-empty folder is refused, and its contents survive.
        problem = view.deleteEntry(root.resolve("sub"));
        check("a non-empty folder is refused", !problem.isEmpty() && problem.contains("not empty"));
        check("the folder is still on disk", Files.isDirectory(root.resolve("sub")));
        check("what was inside it is still there", Files.exists(root.resolve("sub").resolve("inside.txt")));
        check("the list still shows the folder", names(view).contains("sub"));

        // An empty folder is deleted.
        problem = view.deleteEntry(root.resolve("empty"));
        check("an empty folder is deleted", problem.isEmpty() && !Files.exists(root.resolve("empty")));
        check("the list drops the deleted folder", !names(view).contains("empty"));

        // Deleting the folder being looked at would leave the page showing nothing at all. The folder here is empty, so
        // the only thing that can stop the delete is the page refusing to remove the folder it is standing in.
        Path here = Files.createDirectory(root.resolve("here"));
        System.setProperty("dsx.filesStart", here.toString());
        FilesView onHere = new FilesView(ctx, shell);
        onHere.onShow();
        problem = onHere.deleteEntry(here);
        check("the folder on screen is not deleted from under the page",
                !problem.isEmpty() && problem.contains("looking at") && Files.isDirectory(here));

        // A file that cannot be removed: the folder it sits in cannot be written to.
        Path readOnly = root.resolve("readonly");
        problem = view.deleteEntry(readOnly.resolve("stuck.txt"));
        check("a delete the filesystem refuses says so", !problem.isEmpty());
        check("the file that could not be deleted is still there", Files.exists(readOnly.resolve("stuck.txt")));
        check("the person is told the delete failed", recentSays(ctx, "could not be deleted"));


        // A name longer than the filesystem allows: the refusal arrives and the file keeps the name it had.
        String longName = "n".repeat(300) + ".txt";
        problem = view.renameEntry(root.resolve("b.txt"), longName);
        check("a name longer than the filesystem allows is refused", !problem.isEmpty());
        check("nothing was created under the over-long name", !Files.exists(root.resolve(longName)));
        check("the file it was asked to rename still has its own name",
                "two".equals(Files.readString(root.resolve("b.txt"))));

        // Reopening: a page built fresh after the delete reads the folder from the disk, not from what the old page had.
        System.setProperty("dsx.filesStart", root.toString());
        Path gone = Files.writeString(root.resolve("gone.txt"), "x");
        view.onShow();
        check("the file about to be deleted is on the page", names(view).contains("gone.txt"));
        problem = view.deleteEntry(gone);
        FilesView reopened = new FilesView(ctx, shell);
        reopened.onShow();
        check("a page opened after the delete does not show the file", !names(reopened).contains("gone.txt"));
        check("and the folder on disk no longer holds it", !freshListing(root).contains("gone.txt"));

        // The same two actions on the Arabic interface: the controls are there, their words are Arabic, and the reason
        // a refusal gives is Arabic too, not an English sentence on an Arabic page.
        com.dsx.i18n.I18n.set("ar");
        FilesView arabic = new FilesView(ctx, shell);
        javafx.scene.Scene scene = new javafx.scene.Scene(new javafx.scene.layout.StackPane(arabic.node()), 1280, 720);
        java.net.URL css = FilesActionsTest.class.getResource("/app.css");
        if (css != null) scene.getStylesheets().add(css.toExternalForm());
        Stage arabicStage = new Stage();
        arabicStage.setScene(scene);
        arabicStage.show();
        arabic.onShow();
        scene.getRoot().applyCss();
        scene.getRoot().layout();
        String arRename = com.dsx.i18n.T.t("Rename");
        String arDelete = com.dsx.i18n.T.t("Delete");
        check("the Arabic page carries the Rename control", rowButtons(arabic, arRename) >= 3);
        check("the Arabic page carries the Delete control", rowButtons(arabic, arDelete) >= 3);
        check("those words are Arabic, not the English ones",
                !arRename.equals("Rename") && !arDelete.equals("Delete"));
        check("neither row control is squeezed below the width its word needs", !clipped(arabic));
        problem = arabic.renameEntry(root.resolve("b.txt"), "   ");
        check("a refusal on the Arabic page is in Arabic", !problem.isEmpty()
                && problem.equals(com.dsx.i18n.T.t("Type a name to rename it to.")));
        check("the file is still there after the Arabic refusal", "two".equals(Files.readString(root.resolve("b.txt"))));
        arabicStage.close();
        com.dsx.i18n.I18n.set("en");

        Files.setPosixFilePermissions(readOnly, PosixFilePermissions.fromString("rwxr-xr-x"));
    }

    /** True when a row control is laid out narrower than the words it carries need. */
    private static boolean clipped(FilesView view) {
        for (Button b : buttons(view.node())) {
            if (b.getText() == null || b.getText().isBlank()) continue;
            if (b.getWidth() > 0 && b.getWidth() + 0.5 < b.prefWidth(-1)) return true;
        }
        return false;
    }

    /** The names the page is currently showing. */
    private static List<String> names(FilesView view) {
        List<String> out = new ArrayList<>();
        for (Explorer.Entry e : view.listed()) out.add(e.name);
        return out;
    }

    /** What a reader that has never seen the page finds in the folder. */
    private static List<String> freshListing(Path dir) throws Exception {
        List<String> out = new ArrayList<>();
        try (var s = Files.list(dir)) {
            s.forEach(p -> out.add(p.getFileName().toString()));
        }
        return out;
    }

    /** How many of the page's row buttons carry this label. */
    private static int rowButtons(FilesView view, String label) {
        int n = 0;
        for (Button b : buttons(view.node())) if (label.equals(b.getText())) n++;
        return n;
    }

    private static List<Button> buttons(Node node) {
        List<Button> out = new ArrayList<>();
        if (node instanceof Button b) out.add(b);
        // The page's rows sit in a scroll pane's content, which is not one of its children, so both are walked.
        if (node instanceof javafx.scene.control.ScrollPane sp && sp.getContent() != null) out.addAll(buttons(sp.getContent()));
        if (node instanceof Parent p) for (Node child : p.getChildrenUnmodifiable()) out.addAll(buttons(child));
        return out;
    }

    private static boolean recentSays(AppContext ctx, String fragment) {
        for (Notifications.Note n : ctx.notifications.recent(20)) {
            if (n.text != null && n.text.contains(fragment)) return true;
        }
        return false;
    }

    private static void check(String what, boolean ok) {
        lines.add((ok ? "PASS " : "FAIL ") + what);
        if (!ok) failures.incrementAndGet();
    }
}

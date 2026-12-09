package com.dsx.tools;

import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.stage.Stage;

/**
 * Proves the mechanism behind the window-close defect on any desktop, without needing Windows.
 *
 * <p>The claim under test: hiding the last window ends the JavaFX runtime unless the implicit exit is switched off.
 * This starts a window, hides it, and three seconds later prints whether the toolkit is still there. With
 * {@code --implicit true} the process is gone before that line can print; with {@code --implicit false} it prints and
 * exits 0. Run it twice and compare, which is what makes it a measurement rather than an assertion.
 */
public final class CloseToTrayTest {

    private static boolean implicit = true;

    public static void main(String[] args) {
        for (String a : args) {
            if (a.equals("--implicit=true")) implicit = true;
            if (a.equals("--implicit=false")) implicit = false;
        }
        // Platform.startup rather than Application.launch: this runs from the classpath the package uses, where the
        // JavaFX launcher's main-class check does not apply.
        Platform.startup(() -> run());
    }

    private static void run() {
        Stage stage = new Stage();
        Platform.setImplicitExit(implicit);
        stage.setScene(new Scene(new Label("close-to-tray mechanism test"), 320, 120));
        stage.show();
        System.out.println("shown: pid=" + ProcessHandle.current().pid() + " implicitExit=" + Platform.isImplicitExit());
        // the close handler's action, without a tray: hide the last window
        stage.hide();
        System.out.println("hidden: stageShowing=" + stage.isShowing());
        new Thread(() -> {
            try {
                Thread.sleep(3000);
            } catch (InterruptedException ignored) {
            }
            Platform.runLater(() -> {
                System.out.println("STILL-RUNNING pid=" + ProcessHandle.current().pid());
                Platform.exit();
            });
        }, "test-wait").start();
    }
}

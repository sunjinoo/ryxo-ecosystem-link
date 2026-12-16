package com.dsx.tools;

import com.dsx.i18n.I18n;
import com.dsx.i18n.T;
import com.dsx.ui.ScrollArrows;
import javafx.application.Platform;
import javafx.geometry.Orientation;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.ScrollBar;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

import java.util.concurrent.CountDownLatch;

/**
 * The arrow names survive a live language switch.
 *
 * <p>A name is read once, when the arrow is built, so a window that switched language kept announcing the language it
 * had been in before. This test builds a bar, names its arrows in English, switches the interface to Arabic with the
 * window still open, and reads the same two nodes again. It asserts the property, not the sentence: the name after the
 * switch is what the table now says for that arrow, and it is not what it said before.
 *
 * <p>Needs a display; the suite runs it under a virtual one.
 */
public final class ScrollArrowNameTest {

    private static int failures;

    public static void main(String[] args) throws Exception {
        CountDownLatch done = new CountDownLatch(1);
        Platform.startup(() -> {
            try {
                Stage stage = new Stage();
                ScrollBar vertical = new ScrollBar();
                vertical.setOrientation(Orientation.VERTICAL);
                ScrollBar horizontal = new ScrollBar();
                horizontal.setOrientation(Orientation.HORIZONTAL);
                Scene scene = new Scene(new StackPane(vertical, horizontal), 320, 320);
                stage.setScene(scene);
                stage.show();
                scene.getRoot().applyCss();
                scene.getRoot().layout();

                ScrollArrows.name(scene.getRoot());
                String englishDown = name(vertical, "increment-button");
                String englishBack = name(horizontal, "decrement-button");
                check("a vertical arrow has a name to begin with", !englishDown.isBlank());
                check("a horizontal arrow has a name to begin with", !englishBack.isBlank());

                I18n.set("ar");
                String arabicDown = name(vertical, "increment-button");
                String arabicBack = name(horizontal, "decrement-button");
                String arabicUp = name(vertical, "decrement-button");
                String arabicForward = name(horizontal, "increment-button");

                check("the vertical arrow changed language with the window", !arabicDown.equals(englishDown));
                check("the horizontal arrow changed language with the window", !arabicBack.equals(englishBack));
                check("vertical increment now reads the table's word for down",
                        arabicDown.equals(T.t("Scroll down")));
                check("vertical decrement now reads the table's word for up",
                        arabicUp.equals(T.t("Scroll up")));
                check("horizontal increment now reads the table's word for forward",
                        arabicForward.equals(T.t("Scroll forward")));
                check("horizontal decrement now reads the table's word for back",
                        arabicBack.equals(T.t("Scroll back")));
                check("no arrow is a tab stop", !arrow(vertical, "increment-button").isFocusTraversable());

                System.out.println("names: down=" + arabicDown + " up=" + arabicUp
                        + " forward=" + arabicForward + " back=" + arabicBack);
                I18n.set("en");
            } catch (Throwable t) {
                failures++;
                System.out.println("FAIL " + t);
                t.printStackTrace();
            } finally {
                done.countDown();
            }
        });
        done.await();
        if (failures > 0) {
            System.out.println("ScrollArrowNameTest: " + failures + " failed");
            System.exit(1);
        }
        System.out.println("ScrollArrowNameTest: ok");
        System.exit(0);
    }

    private static Node arrow(ScrollBar bar, String styleClass) {
        for (Node child : bar.getChildrenUnmodifiable()) {
            if (child.getStyleClass().contains(styleClass)) return child;
        }
        throw new IllegalStateException("no " + styleClass + " on the bar");
    }

    private static String name(ScrollBar bar, String styleClass) {
        String text = arrow(bar, styleClass).getAccessibleText();
        return text == null ? "" : text;
    }

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "ok   " : "FAIL ") + what);
        if (!ok) failures++;
    }
}

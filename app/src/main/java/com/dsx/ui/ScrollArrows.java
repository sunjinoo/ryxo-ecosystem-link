package com.dsx.ui;

import com.dsx.i18n.T;
import javafx.geometry.Orientation;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.ScrollBar;
import javafx.scene.control.ScrollPane;

/**
 * The names a screen reader hears on a scrollbar's arrow buttons.
 *
 * <p>JavaFX gives every scrollbar two arrow buttons, and the stylesheet in app.css hides them: transparent background,
 * zero padding, empty arrow shape. They stay in the scene graph at 8x1 px (vertical) and 12x1 px (horizontal), and in
 * the accessibility tree as buttons - so a screen reader in an Arabic interface announced the English words
 * "increment" and "decrement" for controls nobody can see. Measured on the Windows run of build 111.
 *
 * <p>The names are set here rather than in the stylesheet because a stylesheet cannot set accessible text. Vertical
 * arrows are named by the direction they move, which is the same in both reading directions; horizontal arrows are
 * named forward and back, because the side they sit on mirrors with the interface and a name that said left or right
 * would be wrong in an Arabic window.
 */
public final class ScrollArrows {

    private static final String HOOKED = "dsx.scrollArrowsHooked";

    /** Every bar named so far, weakly, so a page that is gone does not keep its bar alive. */
    private static final java.util.Set<ScrollBar> BARS =
            java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());
    private static boolean listening;

    private ScrollArrows() {
    }

    /** Name the arrows on every scrollbar under this node, and on any created later. */
    public static void name(Node root) {
        if (root == null) return;
        if (root instanceof ScrollBar) {
            ScrollBar bar = (ScrollBar) root;
            BARS.add(bar);
            listen();
            nameArrows(bar);
            if (!bar.getProperties().containsKey(HOOKED)) {
                bar.getProperties().put(HOOKED, Boolean.TRUE);
                bar.skinProperty().addListener((o, was, is) -> nameArrows(bar));
                bar.orientationProperty().addListener((o, was, is) -> nameArrows(bar));
            }
        }
        if (root instanceof ScrollPane) {
            // A scroll pane builds its scrollbars in its own skin, which does not exist until the page is laid out, so
            // the bars cannot be found by walking the page when the page is shown. Name them after the skin is set.
            ScrollPane pane = (ScrollPane) root;
            Runnable pass = () -> {
                for (Node child : pane.getChildrenUnmodifiable()) if (child instanceof ScrollBar) name(child);
            };
            pass.run();
            if (!pane.getProperties().containsKey(HOOKED)) {
                pane.getProperties().put(HOOKED, Boolean.TRUE);
                pane.skinProperty().addListener((o, was, is) -> javafx.application.Platform.runLater(pass));
            }
        }
        if (root instanceof Parent) {
            for (Node child : ((Parent) root).getChildrenUnmodifiable()) name(child);
        }
    }

    /**
     * Re-apply the names when the language changes.
     *
     * <p>A name is read once, when the arrow is built, so a live switch left every arrow in the window announcing the
     * language the window was in before: measured on build 111, the words stayed English while the page around them
     * turned Arabic. The title has the same shape and is fixed the same way, on I18n.onChange.
     */
    private static void listen() {
        if (listening) return;
        listening = true;
        com.dsx.i18n.I18n.onChange(lang -> {
            Runnable pass = () -> {
                for (ScrollBar bar : BARS) nameArrows(bar);
            };
            if (javafx.application.Platform.isFxApplicationThread()) pass.run();
            else javafx.application.Platform.runLater(pass);
        });
    }

    private static void nameArrows(ScrollBar bar) {
        boolean vertical = bar.getOrientation() == Orientation.VERTICAL;
        for (Node child : bar.getChildrenUnmodifiable()) {
            if (child.getStyleClass().contains("increment-button")) {
                child.setAccessibleText(T.t(vertical ? "Scroll down" : "Scroll forward"));
            } else if (child.getStyleClass().contains("decrement-button")) {
                child.setAccessibleText(T.t(vertical ? "Scroll up" : "Scroll back"));
            } else {
                continue;
            }
            // A control that cannot be seen must not be a tab stop. The platform already leaves these out of the focus
            // order - measured false on every arrow - and saying so here keeps it true if a future skin changes that:
            // stopping twice per scrollable region on something invisible and unnecessary is worse than no name at all.
            child.setFocusTraversable(false);
        }
    }
}

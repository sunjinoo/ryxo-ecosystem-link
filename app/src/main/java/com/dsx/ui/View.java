package com.dsx.ui;

import javafx.scene.Node;

/** A page in the shell. */
public interface View {
    String id();
    String title();
    Node node();
    default void onShow() { }
    default void onHide() { }

    /**
     * The interface language changed. A page builds its own labels, so the page has to rebuild them itself:
     * the shell cannot know what a page says. Pages that build once override this and build again.
     */
    default void onLanguage() { }
}

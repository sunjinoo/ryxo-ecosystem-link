package com.dsx.ui;

import javafx.scene.Node;

/** A page in the shell. */
public interface View {
    String id();
    String title();
    Node node();
    default void onShow() { }
    default void onHide() { }
}

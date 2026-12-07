package com.dsx.ui.views;

import com.dsx.ui.AppContext;
import com.dsx.ui.Shell;
import com.dsx.ui.View;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.VBox;

/** Temporary page used while a module is being built. It never pretends to be a finished feature. */
public class StubView implements View {
    private final String id;
    private final String title;
    private final String note;
    private final ScrollPane root = new ScrollPane();
    private final VBox content = new VBox(10);

    public StubView(AppContext ctx, Shell shell, String id, String title, String note) {
        this.id = id;
        this.title = title;
        this.note = note;
        root.setFitToWidth(true);
        content.setPadding(new Insets(18, 20, 26, 20));
        Label t = new Label(title);
        t.getStyleClass().add("section-title");
        Label n = new Label(note);
        n.getStyleClass().add("section-sub");
        n.setWrapText(true);
        content.getChildren().addAll(t, n);
        root.setContent(content);
    }

    protected VBox content() { return content; }

    @Override public String id() { return id; }
    @Override public String title() { return title; }
    @Override public Node node() { return root; }
}

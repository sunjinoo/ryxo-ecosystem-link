package com.dsx.ui.views;

import com.dsx.components.Component;
import com.dsx.components.ComponentCatalogue;
import com.dsx.components.ComponentInstaller;
import com.dsx.components.ComponentStore;
import com.dsx.i18n.T;
import com.dsx.ui.AppContext;
import com.dsx.ui.Shell;
import com.dsx.ui.View;
import com.dsx.ui.components.Card;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.util.ArrayList;
import java.util.List;

/**
 * The components page: every part of RYXO this build carries, with what it is responsible for, how big it is and what
 * it is licensed under. Nothing is silently missing and nothing pretends to be installed. No part of the product is a
 * separate download today, so the page offers none.
 */
public final class ComponentsView implements View {
    private final AppContext ctx;
    private final Shell shell;
    private final ScrollPane root = new ScrollPane();
    private final VBox content = new VBox(14);
    private final ComponentStore store = new ComponentStore();
    private final ComponentInstaller installer = new ComponentInstaller(store);
    private final Label progress = new Label();
    private boolean built;

    public ComponentsView(AppContext ctx, Shell shell) {
        this.ctx = ctx;
        this.shell = shell;
        root.setFitToWidth(true);
        content.setPadding(new Insets(18, 20, 26, 20));
        root.setContent(content);
    }

    @Override public String id() { return "components"; }
    @Override public String title() { return T.t("Components"); }
    @Override public Node node() { return root; }

    @Override
    public void onShow() {
        rebuild();
    }

    @Override
    public void onLanguage() {
        // This page already rebuilds from its own strings; a language change asks it for the same thing.
        rebuild();
    }

    private void rebuild() {
        built = true;
        content.getChildren().clear();

        VBox titles = new VBox(2);
        Label t = new Label(T.t("Components"));
        t.getStyleClass().add("section-title");
        Label sub = new Label(T.t("Everything this build carries, what each part does, how big it is and what licence "
                + "it carries. All of it ships inside the application package."));
        sub.getStyleClass().add("section-sub");
        sub.setWrapText(true);
        titles.getChildren().addAll(t, sub);
        content.getChildren().add(titles);

        for (Component.Group g : Component.Group.values()) {
            List<Component> inGroup = new ArrayList<>();
            for (Component c : ComponentCatalogue.all()) if (c.group == g && c.readiness == Component.Readiness.READY) inGroup.add(c);
            if (inGroup.isEmpty()) continue;
            Card card = new Card(T.t(g.label.toUpperCase())).withAccentBar();
            VBox rows = new VBox(12);
            for (Component c : inGroup) rows.getChildren().add(row(c));
            card.setBody(rows);
            content.getChildren().add(card);
        }

        progress.getStyleClass().add("metric-note");
        progress.setWrapText(true);
        Label keyNote = new Label(T.t("The key that opens installed components is kept on this machine with owner-only "
                + "permissions. The encryption protects the files from casual copying; it is not a claim that the owner of "
                + "this computer cannot open them."));
        keyNote.getStyleClass().add("metric-note");
        keyNote.setWrapText(true);
        content.getChildren().addAll(progress, keyNote);
    }

    private Node row(Component c) {
        ComponentStore.State st = store.state(c);

        Label name = new Label(c.name);
        name.getStyleClass().add("section-title");
        name.setStyle("-fx-font-size: 14px;");
        boolean running = c.id.equals("core-app");
        HBox head = new HBox(10, name);
        head.setAlignment(Pos.CENTER_LEFT);

        Label purpose = new Label(c.purpose);
        purpose.getStyleClass().add("metric-note");
        purpose.setWrapText(true);

        Label facts = new Label(c.humanSize() + "  ·  " + T.t("licence") + " " + c.license
                + (c.required ? "  ·  " + T.t("required") : "  ·  " + T.t("optional")));
        facts.getStyleClass().add("metric-note");
        facts.setWrapText(true);

        VBox text = new VBox(4, head, purpose, facts);
        if (!c.note.isBlank()) {
            Label note = new Label(c.note);
            note.getStyleClass().add("metric-note");
            note.setWrapText(true);
            text.getChildren().add(note);
        }
        if (st.installed && !st.detail.isBlank()) {
            Label detail = new Label(st.detail);
            detail.getStyleClass().add("metric-note");
            detail.setWrapText(true);
            text.getChildren().add(detail);
        }

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Node action;
        if (running) {
            Button here = new Button(T.t("You are using it now"));
            here.getStyleClass().add("ghost-button");
            here.setDisable(true);
            action = here;
        } else if (st.installed) {
            Button remove = new Button(T.t("Remove"));
            remove.getStyleClass().add("danger-button");
            remove.setOnAction(e -> {
                try {
                    store.remove(c);
                    progress.setText(T.t("Removed") + " " + c.name + ". " + T.t("The app keeps working without it."));
                } catch (Exception ex) {
                    progress.setText(T.t("Could not remove") + " " + c.name + ": " + com.dsx.core.Log.describe(ex));
                }
                rebuild();
            });
            action = remove;
        } else if (c.readiness == Component.Readiness.PENDING) {
            Button waiting = new Button(T.t("Not packaged yet"));
            waiting.getStyleClass().add("ghost-button");
            waiting.setDisable(true);
            action = waiting;
        } else {
            Button bundled = new Button(T.t("Ships with the installer"));
            bundled.getStyleClass().add("ghost-button");
            bundled.setDisable(true);
            action = bundled;
        }

        HBox row = new HBox(14, text, spacer, action);
        row.setAlignment(Pos.TOP_LEFT);
        HBox.setHgrow(text, Priority.ALWAYS);
        return row;
    }

}

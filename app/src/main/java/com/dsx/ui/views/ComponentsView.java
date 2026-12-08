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
import com.dsx.voice.tts.TtsComponent;
import com.dsx.voice.tts.TtsModelManifest;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.util.ArrayList;
import java.util.List;

/**
 * The components page: every part of RYXO, installed or not, with what it is responsible for, how big it is, what it
 * is licensed under, and the way to get it. Nothing is silently missing and nothing pretends to be installed.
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

    private void rebuild() {
        built = true;
        content.getChildren().clear();

        VBox titles = new VBox(2);
        Label t = new Label(T.t("Components"));
        t.getStyleClass().add("section-title");
        Label sub = new Label(T.t("RYXO installs small and grows on request. Each part below says what it is responsible for, "
                + "how big it is, what it is licensed under, and whether it is on this machine. Anything not installed stays "
                + "visible here as an option with the way to get it, and its files are stored encrypted beside the app."));
        sub.getStyleClass().add("section-sub");
        sub.setWrapText(true);
        titles.getChildren().addAll(t, sub);
        content.getChildren().add(titles);

        for (Component.Group g : Component.Group.values()) {
            List<Component> inGroup = new ArrayList<>();
            for (Component c : ComponentCatalogue.all()) if (c.group == g) inGroup.add(c);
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
        Label badge = new Label();
        badge.getStyleClass().addAll("badge", st.installed ? "badge-ok" : c.readiness == Component.Readiness.PENDING ? "badge-warn" : "badge-warn");
        boolean running = c.id.equals("core-app");
        if (running) badge.getStyleClass().setAll("badge", "badge-ok");
        badge.setText(running ? T.t("IN THIS BUILD")
                : st.installed ? T.t("INSTALLED")
                : c.readiness == Component.Readiness.PENDING ? T.t("NOT PACKAGED YET") : T.t("NOT INSTALLED"));

        HBox head = new HBox(10, name, badge);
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
        } else if (c.downloadable() || c.id.equals("lisa-voice-namaa")) {
            Button get = new Button(T.t("Download and install"));
            get.getStyleClass().add("primary-button");
            get.setOnAction(e -> download(c));
            action = get;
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

    private void download(Component c) {
        List<ComponentInstaller.RemoteFile> files = new ArrayList<>();
        if (c.id.equals("lisa-voice-namaa")) {
            for (TtsComponent f : TtsModelManifest.namaa().components) {
                if (f.required) files.add(new ComponentInstaller.RemoteFile(f.name, f.url(), f.bytes, f.sha256));
            }
        }
        if (files.isEmpty()) {
            progress.setText(T.t("This component has no download source in this build yet."));
            return;
        }
        Alert a = new Alert(Alert.AlertType.CONFIRMATION);
        a.setTitle(T.t("Download a component"));
        a.setHeaderText(T.t("Download") + " " + c.name + " (" + c.humanSize() + ")?");
        a.setContentText(T.t("Every file is checked against the publisher's checksum before anything is installed, "
                + "and the files are stored encrypted beside the app."));
        ButtonType yes = new ButtonType(T.t("Download"), ButtonBar.ButtonData.YES);
        ButtonType no = new ButtonType(T.t("Cancel"), ButtonBar.ButtonData.CANCEL_CLOSE);
        a.getButtonTypes().setAll(no, yes);
        if (a.showAndWait().filter(b -> b == yes).isEmpty()) {
            progress.setText(T.t("Download cancelled; nothing was fetched."));
            return;
        }
        progress.setText(T.t("Downloading") + " " + c.name + "…");
        Thread t = new Thread(() -> {
            ComponentInstaller.Result r = installer.install(c, files, (what, done, total) ->
                    Platform.runLater(() -> progress.setText(what + "  ·  " + (done / (1024 * 1024)) + " / " + (total / (1024 * 1024)) + " MB")));
            Platform.runLater(() -> {
                progress.setText(r.message);
                rebuild();
            });
        }, "ryxo-component-download");
        t.setDaemon(true);
        t.start();
    }
}

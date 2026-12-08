package com.dsx.ui.views;

import com.dsx.i18n.T;
import com.dsx.ui.components.Card;
import com.dsx.voice.tts.NamaaModelManager;
import com.dsx.voice.tts.NamaaSpeechEngine;
import com.dsx.voice.tts.TtsComponent;
import com.dsx.voice.tts.TtsEngines;
import com.dsx.voice.tts.TtsModelManifest;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;

/**
 * The voice engine card: what the model is, how big it is, what it needs, what it is licensed under, and exactly
 * which parts are not verified - shown before anything is downloaded, as the instruction requires.
 */
public final class VoiceEnginePanel {

    private final NamaaModelManager manager;
    private final NamaaSpeechEngine engine;
    private final Card card = new Card(T.t("LISA - VOICE ENGINE")).withAccentBar();
    private final Label badge = new Label();
    private final Label state = new Label();
    private final Label progress = new Label();
    private final Label pythonLine = new Label();
    private final ProgressBar bar = new ProgressBar(0);
    private final Button install = new Button(T.t("Download and install"));
    private final Button remove = new Button(T.t("Remove the model"));
    private final Button verify = new Button(T.t("Verify files"));
    private boolean built;

    public VoiceEnginePanel() {
        this.manager = new NamaaModelManager(TtsModelManifest.namaa());
        this.engine = TtsEngines.namaa();
    }

    public Node node() {
        if (!built) build();
        refresh();
        return card;
    }

    private void build() {
        built = true;
        TtsModelManifest m = manager.manifest();

        badge.getStyleClass().addAll("badge", "badge-warn");
        card.headerRight(badge);

        Label title = new Label(m.name + "  ·  " + T.t("revision") + " " + m.revision.substring(0, 8));
        title.getStyleClass().add("metric-note");
        title.setWrapText(true);

        GridPane facts = new GridPane();
        facts.setHgap(14);
        facts.setVgap(4);
        int row = 0;
        add(facts, row++, T.t("Licence"), m.license + (m.commercialUse ? T.t(" · commercial use permitted") : T.t(" · commercial use NOT permitted")));
        add(facts, row++, T.t("Redistribution"), m.redistribution ? T.t("permitted with attribution") : T.t("not permitted"));
        add(facts, row++, T.t("Download"), m.humanTotal() + "  (" + m.requiredBytes() + " " + T.t("bytes required") + ")");
        add(facts, row++, T.t("Disk"), T.fmt("{0} MB free is needed, the model is kept in its own folder", m.diskMb));
        add(facts, row++, T.t("Memory"), T.fmt("{0} MB of RAM or more", m.minRamMb));
        add(facts, row++, T.t("Graphics"), T.t("Runs on the processor. No graphics card is required, and none is used yet."));
        add(facts, row++, T.t("Runtime"), m.runtime);
        add(facts, row++, T.t("Attribution"), m.attribution);

        Label compsLbl = new Label(T.t("FILES THAT WILL BE DOWNLOADED"));
        compsLbl.getStyleClass().add("eyebrow");
        VBox comps = new VBox(3);
        for (TtsComponent c : m.components) {
            Label l = new Label("- " + c.name + "  ·  " + c.humanSize() + "  ·  "
                    + (c.repoUrl.contains("NAMAA") ? "NAMAA-Space/NAMAA-Egyptian-TTS" : "ResembleAI/chatterbox")
                    + (c.required ? "" : "  ·  " + T.t("optional")));
            l.getStyleClass().add("metric-note");
            l.setWrapText(true);
            comps.getChildren().add(l);
        }

        Label openLbl = new Label(T.t("NOT VERIFIED"));
        openLbl.getStyleClass().add("eyebrow");
        VBox open = new VBox(3);
        for (String q : m.openQuestions) {
            Label l = new Label("- " + q);
            l.getStyleClass().add("metric-note");
            l.setWrapText(true);
            open.getChildren().add(l);
        }

        state.getStyleClass().add("metric-note");
        state.setWrapText(true);
        pythonLine.getStyleClass().add("metric-note");
        pythonLine.setWrapText(true);
        progress.getStyleClass().add("metric-note");
        progress.setWrapText(true);
        bar.setMaxWidth(Double.MAX_VALUE);
        bar.setVisible(false);
        bar.setManaged(false);

        install.getStyleClass().add("primary-button");
        install.setOnAction(e -> install());
        remove.getStyleClass().add("danger-button");
        remove.setOnAction(e -> {
            try {
                manager.remove();
                progress.setText(T.t("The model files were deleted. Lisa keeps working without them."));
            } catch (Exception ex) {
                progress.setText(T.t("Could not remove the model") + ": " + com.dsx.core.Log.describe(ex));
            }
            refresh();
        });
        verify.getStyleClass().add("ghost-button");
        verify.setOnAction(e -> {
            progress.setText(manager.state());
            refresh();
        });
        HBox actions = new HBox(8, install, verify, remove);
        actions.setAlignment(Pos.CENTER_LEFT);

        VBox body = new VBox(10, title, facts, compsLbl, comps, openLbl, open, state, pythonLine, actions, bar, progress);
        body.setPadding(new Insets(0));
        card.setBody(body);
    }

    private void install() {
        Alert a = new Alert(Alert.AlertType.CONFIRMATION);
        a.setTitle(T.t("Download the voice model"));
        a.setHeaderText(T.t("Download " + manager.manifest().humanTotal() + "?"));
        a.setContentText(T.t("The files come from the two repositories listed above, are checked against the publisher's "
                + "checksums, and are kept in the app's own models folder. Nothing else is downloaded."));
        ButtonType yes = new ButtonType(T.t("Download"), ButtonBar.ButtonData.YES);
        ButtonType no = new ButtonType(T.t("Cancel"), ButtonBar.ButtonData.CANCEL_CLOSE);
        a.getButtonTypes().setAll(no, yes);
        if (a.showAndWait().filter(b -> b == yes).isEmpty()) {
            progress.setText(T.t("Download cancelled; nothing was fetched."));
            return;
        }
        bar.setVisible(true);
        bar.setManaged(true);
        install.setDisable(true);
        Thread t = new Thread(() -> {
            try {
                manager.download((what, done, total) -> Platform.runLater(() -> {
                    bar.setProgress(total <= 0 ? 0 : Math.min(1, done / (double) total));
                    progress.setText(what + "  ·  " + (done / (1024 * 1024)) + " / " + (total / (1024 * 1024)) + " MB");
                }));
                Platform.runLater(() -> {
                    progress.setText(manager.state());
                    install.setDisable(false);
                    refresh();
                });
            } catch (Exception ex) {
                Platform.runLater(() -> {
                    progress.setText(T.t("The download failed") + ": " + com.dsx.core.Log.describe(ex));
                    install.setDisable(false);
                    refresh();
                });
            }
        }, "ryxo-namaa-download");
        t.setDaemon(true);
        t.start();
    }

    private void refresh() {
        boolean ok = manager.installed();
        badge.setText(ok ? T.t("INSTALLED AND VERIFIED") : T.t("NOT INSTALLED"));
        badge.getStyleClass().setAll("badge", ok ? "badge-ok" : "badge-warn");
        state.setText(manager.state());
        java.nio.file.Path py = engine.python();
        pythonLine.setText(py == null
                ? T.t("Python was not found on this machine, so the engine cannot start even once the model is here. "
                    + "Install Python 3.10 or newer, or set DSX_PYTHON.")
                : T.t("Python found at ") + py);
        remove.setDisable(!ok);
        verify.setDisable(!ok);
        install.setDisable(false);
    }

    private static void add(GridPane g, int row, String key, String value) {
        Label k = new Label(key);
        k.getStyleClass().add("eyebrow");
        Label v = new Label(value);
        v.getStyleClass().add("metric-note");
        v.setWrapText(true);
        g.add(k, 0, row);
        g.add(v, 1, row);
        ColumnConstraints c1 = new ColumnConstraints();
        c1.setMinWidth(110);
        ColumnConstraints c2 = new ColumnConstraints();
        c2.setHgrow(Priority.ALWAYS);
        if (g.getColumnConstraints().isEmpty()) g.getColumnConstraints().addAll(c1, c2);
    }
}

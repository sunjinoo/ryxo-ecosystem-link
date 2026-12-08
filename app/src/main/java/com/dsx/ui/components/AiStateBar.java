package com.dsx.ui.components;

import com.dsx.ai.AiStatus;
import com.dsx.core.Settings;
import com.dsx.i18n.T;
import com.dsx.net.Net;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;

/**
 * The line a page shows about the AI: ready, or the reason it is not, with the action that fixes it.
 *
 * <p>A page that uses the assistant puts one of these at the top, so the state is never silence. The install
 * runs on a background thread and the line reports progress in megabytes, because these files are large.
 */
public final class AiStateBar extends HBox {

    private final Settings settings;
    private final Label text = new Label();
    private final Label progress = new Label();
    private final Button action = new Button();
    private boolean working;

    public AiStateBar(Settings settings) {
        this.settings = settings;
        setSpacing(10);
        setAlignment(Pos.CENTER_LEFT);
        setPadding(new Insets(10, 12, 10, 12));
        getStyleClass().add("card");
        text.setWrapText(true);
        text.getStyleClass().add("row-sub");
        HBox.setHgrow(text, Priority.ALWAYS);
        progress.getStyleClass().add("row-sub");
        getChildren().addAll(text, progress, action);
        action.setOnAction(e -> install());
        refresh();
    }

    /** Re-reads the disk and updates the line. */
    public void refresh() {
        if (working) return;
        AiStatus.Status s = AiStatus.check(settings);
        text.setText(s.sentence());
        boolean installable = s.state == AiStatus.State.NOT_INSTALLED || s.state == AiStatus.State.INCOMPLETE;
        action.setVisible(installable);
        action.setManaged(installable);
        action.setText(T.t("Install the engine"));
        progress.setText("");
    }

    private void install() {
        if (working) return;
        working = true;
        action.setDisable(true);
        text.setText(T.t("Downloading the engine. This is the only step that needs the internet."));
        Thread t = new Thread(() -> {
            String err = AiStatus.install(settings, (got, total) -> Platform.runLater(() ->
                    progress.setText((got / 1048576) + " / " + (total / 1048576) + " MB")));
            Platform.runLater(() -> {
                working = false;
                action.setDisable(false);
                progress.setText("");
                if (err.isEmpty()) {
                    refresh();
                } else {
                    text.setText(T.t("The engine could not be installed: ") + err);
                }
            });
        }, "ai-engine-install");
        t.setDaemon(true);
        t.start();
    }
}

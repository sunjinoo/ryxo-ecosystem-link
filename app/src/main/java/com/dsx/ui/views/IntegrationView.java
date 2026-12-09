package com.dsx.ui.views;

import com.dsx.i18n.T;
import com.dsx.integration.AiLink;
import com.dsx.integration.BuildRecord;
import com.dsx.ui.AppContext;
import com.dsx.ui.Shell;
import com.dsx.ui.View;
import com.dsx.ui.components.Card;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/**
 * Integration Manager: the desktop side of the RYXO AI link.
 *
 * <p>The desktop asks and the AI app never advertises, so nothing here happens on its own: a person presses connect,
 * one request goes to the AI app on this machine, and the answer - the state, the AI's own edition and the reason in
 * the contract's own words - is shown. This build asks and reads the answer; it does not yet hold the session open
 * after the answer, and it says that on the page rather than implying a session that is not there.
 */
public final class IntegrationView implements View {

    private final AppContext ctx;
    private final Shell shell;
    private final ScrollPane root = new ScrollPane();
    private final VBox content = new VBox(14);
    private final Label state = new Label();
    private final Label detail = new Label();
    private final VBox log = new VBox(4);
    private final Button connect = new Button(T.t("Connect to RYXO AI"));
    private boolean built;

    public IntegrationView(AppContext ctx, Shell shell) {
        this.ctx = ctx;
        this.shell = shell;
        root.setFitToWidth(true);
        content.setPadding(new Insets(18, 20, 26, 20));
        root.setContent(content);
    }

    @Override public String id() { return "integration"; }
    @Override public String title() { return "Integration Manager"; }
    @Override public Node node() { return root; }

    @Override
    public void onShow() {
        if (!built) build();
        refresh();
    }

    private void build() {
        built = true;
        Label t = new Label(T.t("Integration manager"));
        t.getStyleClass().add("section-title");
        Label sub = new Label(T.t("Connect this desktop to RYXO AI on the same machine. The desktop asks; the AI app answers with what it will allow, and nothing is sent until you press the button."));
        sub.getStyleClass().add("section-sub");
        sub.setWrapText(true);

        Card link = new Card(T.t("RYXO AI ON THIS MACHINE")).withAccentBar();
        state.getStyleClass().add("metric-value");
        detail.getStyleClass().add("metric-note");
        detail.setWrapText(true);
        connect.getStyleClass().add("primary-button");
        connect.setOnAction(e -> ask());
        Button forget = new Button(T.t("Clear the log"));
        forget.getStyleClass().add("ghost-button");
        forget.setOnAction(e -> { log.getChildren().clear(); });
        HBox actions = new HBox(8, connect, forget);
        actions.setAlignment(Pos.CENTER_LEFT);
        link.setBody(new VBox(10, state, detail, actions));

        Card what = new Card(T.t("WHAT THIS BUILD CAN REACH")).withAccentBar();
        Label body = new Label(T.t("Full integration needs RYXO Desktop Infinity with RYXO AI Infinity, and a signed build record whose key the AI side has pinned in its own build. Without both, the most this pair can be given is a session. This build connects and reads the AI app's answer; it does not yet send machine actions, so there is nothing here for a session to carry out. If the AI app is not running, or its switch for this desktop is off, the answer says so in its own words."));
        body.getStyleClass().add("metric-note");
        body.setWrapText(true);
        what.setBody(body);

        Card history = new Card(T.t("ANSWERS")).withAccentBar();
        history.setBody(log);

        content.getChildren().addAll(new VBox(2, t, sub), link, what, history);
    }

    private void refresh() {
        if (log.getChildren().isEmpty()) {
            Label l = new Label(T.t("Nothing asked yet in this session."));
            l.getStyleClass().add("metric-note");
            l.setWrapText(true);
            log.getChildren().add(l);
        }
        if (state.getText() == null || state.getText().isBlank()) state.setText(T.t("Not connected"));
    }

    /** One ask, off the interface thread, because a socket that is not answered must not freeze the window. */
    private void ask() {
        connect.setDisable(true);
        state.setText(T.t("Asking RYXO AI..."));
        detail.setText("");
        final String edition = com.dsx.components.Editions.activeId();
        final BuildRecord record = record(edition);
        new Thread(() -> {
            String head;
            String text;
            try {
                AiLink.Answer a = AiLink.pair(edition, record == null ? null : record.toSend(), "control", nonce());
                head = "off".equals(a.state) ? T.t("Not connected")
                        : ("full".equals(a.state) ? T.t("Full integration") : T.t("Connected for this session"));
                text = describe(a);
                if (record != null && !record.verified) text = text + "  " + T.t("Build record not sent") + ": " + record.problem;
            } catch (Exception e) {
                head = T.t("Not connected");
                text = T.t("The AI app did not answer") + ": " + (e.getMessage() == null ? e.toString() : e.getMessage());
            }
            final String finalHead = head;
            final String finalText = text;
            javafx.application.Platform.runLater(() -> {
                state.setText(finalHead);
                detail.setText(finalText);
                Label row = new Label(LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss")) + "  " + finalText);
                row.getStyleClass().add("metric-note");
                row.setWrapText(true);
                if (log.getChildren().size() == 1 && log.getChildren().get(0) instanceof Label first
                        && first.getText() != null && first.getText().startsWith(T.t("Nothing asked yet"))) {
                    log.getChildren().clear();
                }
                log.getChildren().add(0, row);
                connect.setDisable(false);
            });
        }, "ryxo-integration-ask").start();
    }

    private String describe(AiLink.Answer a) {
        StringBuilder b = new StringBuilder(a.describe());
        if (!a.edition.isBlank()) b.append("  (").append(T.t("AI edition") ).append(": ").append(a.edition).append(")");
        if (!a.audit.isBlank()) b.append("  audit ").append(a.audit);
        return b.toString().trim();
    }

    /** The signed build record for this running edition, looked for beside the jar and in the working folder. */
    private static BuildRecord record(String edition) {
        java.nio.file.Path jarDir = null;
        try {
            java.net.URL loc = IntegrationView.class.getProtectionDomain().getCodeSource().getLocation();
            if (loc != null) {
                java.nio.file.Path p = java.nio.file.Paths.get(loc.toURI());
                jarDir = java.nio.file.Files.isDirectory(p) ? p : p.getParent();
            }
        } catch (Exception ignored) {
            // no code source: the working folder is still tried
        }
        return BuildRecord.forEdition(edition,
                java.nio.file.Paths.get("build-record.json"),
                jarDir == null ? null : jarDir.resolve("build-record.json"),
                jarDir == null || jarDir.getParent() == null ? null : jarDir.getParent().resolve("build-record.json"));
    }

    private String nonce() {
        return Long.toHexString(System.nanoTime() & 0xffffffffL);
    }
}

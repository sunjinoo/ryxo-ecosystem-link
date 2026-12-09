package com.dsx.ui.views;

import com.dsx.i18n.T;
import com.dsx.integration.AiLink;
import com.dsx.integration.BuildRecord;
import com.dsx.integration.EcosystemLink;
import com.dsx.ui.AppContext;
import com.dsx.ui.Shell;
import com.dsx.ui.View;
import com.dsx.ui.components.Card;
import javafx.application.Platform;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

/**
 * The Assistant page: the AI surfaces, present only while the desktop is linked to RYXO AI.
 *
 * <p>Everything here goes over the paired socket and nothing is invented. A question is one ask line; the answer is
 * shown only when the reply carries the id that was sent. When the AI answers with a reason instead - no model loaded,
 * no system voice - that reason is what the person sees, and no conversation is drawn around it.
 */
public final class AssistantView implements View {

    private final AppContext ctx;
    private final Shell shell;
    private final ScrollPane root = new ScrollPane();
    private final VBox content = new VBox(14);
    private final Label linkState = new Label();
    private final TextField question = new TextField();
    private final TextArea answer = new TextArea();
    private final Button ask = new Button(T.t("Ask RYXO AI"));
    private final Button speak = new Button(T.t("Read it aloud"));

    public AssistantView(AppContext ctx, Shell shell) {
        this.ctx = ctx;
        this.shell = shell;
        build();
    }

    private void build() {
        content.setPadding(new javafx.geometry.Insets(22, 26, 22, 26));
        Label t = new Label(T.t("Assistant"));
        t.getStyleClass().add("h1");
        Label sub = new Label(T.t("RYXO AI answers over the link this desktop holds. The page exists only while the two are linked; nothing here runs on its own."));
        sub.setWrapText(true);
        sub.getStyleClass().add("metric-note");

        Card askCard = new Card(T.t("Ask")).withAccentBar();
        question.setPromptText(T.t("Type a question for RYXO AI"));
        question.setOnAction(e -> askNow());
        ask.getStyleClass().add("ghost-button");
        ask.setOnAction(e -> askNow());
        answer.setEditable(false);
        answer.setWrapText(true);
        answer.setPrefRowCount(8);
        answer.setPromptText(T.t("Nothing asked yet."));
        speak.getStyleClass().add("ghost-button");
        speak.setOnAction(e -> speakNow());
        askCard.setBody(new VBox(10, question, ask, answer, speak));

        content.getChildren().addAll(new VBox(2, t, sub), linkStateCard(), askCard);
        refreshLink();
    }

    private Card linkStateCard() {
        Card c = new Card(T.t("The link")).withAccentBar();
        linkState.setWrapText(true);
        c.setBody(linkState);
        return c;
    }

    private void refreshLink() {
        EcosystemLink.Pair p = EcosystemLink.sync("desktop", com.dsx.components.Editions.activeId(),
                com.dsx.ui.DsxApp.version());
        if (p.linked) {
            linkState.setText(T.t("Linked") + ": " + String.join(" + ", p.apps));
        } else {
            linkState.setText(T.t("Not linked. Link this desktop to RYXO AI in the Integration Manager, and this page starts working."));
        }
        boolean on = p.linked;
        ask.setDisable(!on);
        speak.setDisable(!on);
        question.setDisable(!on);
    }

    private void askNow() {
        String text = question.getText() == null ? "" : question.getText().trim();
        if (text.isEmpty()) {
            answer.setText(T.t("Type a question first."));
            return;
        }
        ask.setDisable(true);
        answer.setText(T.t("Asking RYXO AI..."));
        final String edition = com.dsx.components.Editions.activeId();
        final BuildRecord record = BuildRecord.forEdition(edition,
                Path.of("build-record.json"));
        new Thread(() -> {
            String shown;
            try (AiLink.Session s = AiLink.Session.open(edition, record == null ? null : record.toSend(),
                    AiLink.nonce())) {
                if (!s.usable()) {
                    shown = T.t("No session with RYXO AI.") + " " + s.answer.sentence();
                } else {
                    Map<String, Object> reply = s.ask(text);
                    shown = render(reply, "answer");
                }
            } catch (Exception e) {
                shown = T.t("The AI app did not answer") + ": "
                        + (e.getMessage() == null ? e.toString() : e.getMessage());
            }
            final String out = shown;
            Platform.runLater(() -> {
                answer.setText(out);
                ask.setDisable(false);
            });
        }, "ryxo-assistant-ask").start();
    }

    private void speakNow() {
        String text = answer.getText() == null ? "" : answer.getText().trim();
        if (text.isEmpty()) return;
        speak.setDisable(true);
        final String edition = com.dsx.components.Editions.activeId();
        new Thread(() -> {
            String shown;
            try (AiLink.Session s = AiLink.Session.open(edition, null, AiLink.nonce())) {
                if (!s.usable()) {
                    shown = T.t("No session with RYXO AI.") + " " + s.answer.sentence();
                } else {
                    Map<String, Object> reply = s.speak(text);
                    Object audio = reply.get("audio_b64");
                    if (Boolean.TRUE.equals(reply.get("ok")) && audio instanceof String b64 && !b64.isEmpty()) {
                        Path file = com.dsx.core.AppPaths.root().resolve("voice").resolve("spoken.wav");
                        Files.createDirectories(file.getParent());
                        Files.write(file, java.util.Base64.getDecoder().decode(b64));
                        shown = T.t("The AI's voice was written here") + ": " + file;
                    } else {
                        shown = render(reply, "spoken");
                    }
                }
            } catch (Exception e) {
                shown = T.t("The AI app did not answer") + ": "
                        + (e.getMessage() == null ? e.toString() : e.getMessage());
            }
            final String out = shown;
            Platform.runLater(() -> {
                answer.setText(out);
                speak.setDisable(false);
            });
        }, "ryxo-assistant-speak").start();
    }

    /** A reply is shown for what it is: an answer, or the AI's own reason, in its own words. */
    private String render(Map<String, Object> reply, String kind) {
        Object ok = reply.get("ok");
        String reason = String.valueOf(reply.getOrDefault("reason", ""));
        String gotKind = String.valueOf(reply.getOrDefault("kind", ""));
        if ("id_mismatch".equals(gotKind)) {
            return T.t("The reply did not match the request, so it was not shown") + ": " + reason;
        }
        if (Boolean.TRUE.equals(ok)) {
            Object text = reply.get(kind.equals("answer") ? "text" : "audio_b64");
            return text == null ? T.t("The AI answered with nothing.") : String.valueOf(text);
        }
        return T.t("RYXO AI answered with a reason") + ": " + reason;
    }

    @Override
    public String id() {
        return "assistant";
    }

    @Override
    public String title() {
        return T.t("Assistant");
    }

    @Override
    public javafx.scene.Node node() {
        root.setContent(content);
        root.setFitToWidth(true);
        return root;
    }
}

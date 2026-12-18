package com.dsx.ui.views;

import com.dsx.ai.AiEngine;
import com.dsx.ai.DesktopActionsImpl;
import com.dsx.ai.EngineRouter;
import com.dsx.ai.EngineText;
import com.dsx.i18n.T;
import com.dsx.ui.AppContext;
import com.dsx.ui.Shell;
import com.dsx.ui.View;
import com.dsx.ui.components.Card;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.List;

/**
 * The Assistant page: one chat that always answers, and a badge that names the engine that answered it.
 *
 * <p>Three engines can answer and the page never blurs them. The small model shipped in Infinity, the command engine
 * that needs nothing, and RYXO AI when the two apps are linked. All three are Infinity only: this page's capability is
 * the ecosystem link, and the Max and Lite editions remove it, so there is no edition where the page exists without
 * the command engine behind it. Each answer carries the name
 * of the engine that produced it, and when the answer came from a lower tier the reason is printed with it, so nobody
 * has to guess why the chat sounds different from one turn to the next.
 *
 * <p>The page never disables itself. A missing model, a missing runtime, a dead link and a refused question are all
 * things the command engine answers through, so there is no state in which this page is a dead input box.
 */
public final class AssistantView implements View {

    private final AppContext ctx;
    private final Shell shell;
    private final ScrollPane root = new ScrollPane();
    private final VBox content = new VBox(14);
    private final VBox transcript = new VBox(10);
    private final Label emptyHint = new Label(T.t("Nothing asked yet. Ask a question, or ask for a page or a theme."));
    private final ScrollPane transcriptScroll = new ScrollPane();
    private final TextField question = new TextField();
    private final Button send = new Button(T.t("Send"));
    private final Label engineBadge = new Label();
    private final Label modelState = new Label();
    private final Label linkState = new Label();
    private final Label fallbackState = new Label();
    private final Button retryModel = new Button(T.t("Try the model again"));
    private final Button disconnect = new Button(T.t("Disconnect"));
    private final Button connect = new Button(T.t("Connect"));
    private final List<AiEngine.Turn> history = new ArrayList<>();
    private EngineRouter router;
    private long lastAnswerMs;

    public AssistantView(AppContext ctx, Shell shell) {
        this.ctx = ctx;
        this.shell = shell;
        build();
    }

    private EngineRouter router() {
        if (router == null) {
            router = new EngineRouter(ctx.settings, new DesktopActionsImpl(ctx, shell),
                    "desktop", com.dsx.components.Editions.activeId(), com.dsx.ui.DsxApp.version());
        }
        return router;
    }

    @Override
    public void onLanguage() {
        // The transcript and the conversation live in fields, so the page can be written again without losing what
        // was asked. The labels that are fields too are given their text in the new language first.
        emptyHint.setText(T.t("Nothing asked yet. Ask a question, or ask for a page or a theme."));
        send.setText(T.t("Send"));
        retryModel.setText(T.t("Try the model again"));
        disconnect.setText(T.t("Disconnect"));
        connect.setText(T.t("Connect"));
        content.getChildren().clear();
        build();
        refreshStatus();
    }

    private void build() {
        content.setPadding(new Insets(22, 26, 22, 26));
        Label title = new Label(T.t("Assistant"));
        title.getStyleClass().add("h1");
        Label sub = new Label(T.t("This chat answers on this machine. Nothing is sent anywhere unless you link RYXO AI."));
        sub.setWrapText(true);
        sub.getStyleClass().add("metric-note");

        Card ask = chatCard();
        content.getChildren().addAll(new VBox(2, title, sub), engineCard(), ask);
        // The input row belongs on the window's bottom edge, not wherever the stack happens to end. The page
        // fills the window height and the Ask card takes the slack, so the transcript gives up height first
        // and the row stays inside the window at every window height. Below the point where the page's own
        // minimum does not fit, the page scrolls instead.
        VBox.setVgrow(ask, Priority.ALWAYS);
        refreshStatus();
    }

    private Card engineCard() {
        Card card = new Card(T.t("Engine")).withAccentBar();

        engineBadge.getStyleClass().add("chip");
        Label badgeCaption = new Label(T.t("Answered by"));
        badgeCaption.getStyleClass().add("metric-note");

        ToggleGroup modes = new ToggleGroup();
        RadioButton builtin = new RadioButton(T.t("Built-in (this machine)"));
        RadioButton linked = new RadioButton(T.t("RYXO AI (when linked)"));
        builtin.setToggleGroup(modes);
        linked.setToggleGroup(modes);
        builtin.setSelected(true);
        modes.selectedToggleProperty().addListener((obs, was, now) -> {
            if (now == null) {
                modes.selectToggle(was);
                return;
            }
            router().setMode(now == linked ? AiEngine.RYXO_AI : EngineRouter.MODE_BUILTIN);
            refreshStatus();
        });

        retryModel.getStyleClass().add("ghost-button");
        retryModel.setOnAction(e -> {
            router().modelEngine().reset();
            refreshStatus();
        });
        // The manual disconnect is the person's, and it is remembered: this desktop stops using the link until the
        // same button turns it back on. The other app is never touched.
        disconnect.getStyleClass().add("ghost-button");
        disconnect.setOnAction(e -> {
            router().setLinkAllowed(false);
            refreshStatus();
        });
        connect.getStyleClass().add("ghost-button");
        connect.setOnAction(e -> {
            router().setLinkAllowed(true);
            refreshStatus();
        });

        modelState.setWrapText(true);
        linkState.setWrapText(true);
        fallbackState.setWrapText(true);
        fallbackState.getStyleClass().add("metric-note");

        HBox modeRow = new HBox(16, builtin, linked);
        modeRow.setAlignment(Pos.CENTER_LEFT);
        HBox badgeRow = new HBox(10, badgeCaption, engineBadge);
        badgeRow.setAlignment(Pos.CENTER_LEFT);
        HBox buttons = new HBox(10, retryModel, disconnect, connect);
        buttons.setAlignment(Pos.CENTER_LEFT);

        card.setBody(new VBox(10, badgeRow, modeRow, modelState, linkState, fallbackState, buttons));
        return card;
    }

    private Card chatCard() {
        Card card = new Card(T.t("Ask")).withAccentBar();
        transcript.setPadding(new Insets(4));
        emptyHint.setWrapText(true);
        emptyHint.getStyleClass().add("metric-note");
        // The transcript is a field and survives a language change, so its hint may still be in it: adding a node that
        // already has a parent throws, and the throw left the whole page empty - every card and control built but never
        // added. Measured on 122: the page painted 2 colours after a live switch to Arabic and 201 when the app started
        // in Arabic, which is the difference between building once and building twice.
        if (transcript.getChildren().isEmpty()) transcript.getChildren().add(emptyHint);
        transcriptScroll.setContent(transcript);
        transcriptScroll.setFitToWidth(true);
        transcriptScroll.setPrefViewportHeight(300);
        transcriptScroll.setStyle("-fx-background-color: transparent;");

        question.setPromptText(T.t("Type a question"));
        question.setOnAction(e -> askNow());
        send.getStyleClass().add("ghost-button");
        send.setOnAction(e -> askNow());
        HBox.setHgrow(question, Priority.ALWAYS);
        HBox row = new HBox(10, question, send);
        row.setAlignment(Pos.CENTER_LEFT);

        Label hint = new Label(EngineText.t(
                "The command engine carries out commands: open a page, change a theme, control the player, launch an application. The model answers free-form questions. Both work with no network.",
                "The command engine carries out commands: open a page, change a theme, control the player, launch an application. The model answers free-form questions. Both work with no network."));
        hint.setWrapText(true);
        hint.getStyleClass().add("metric-note");

        VBox body = new VBox(10, transcriptScroll, row, hint);
        VBox.setVgrow(transcriptScroll, Priority.ALWAYS);
        transcriptScroll.setMinHeight(0);
        card.setBody(body);
        return card;
    }

    private void askNow() {
        String text = question.getText() == null ? "" : question.getText().trim();
        if (text.isEmpty()) return;
        question.clear();
        addTurn("user", text, null, null);
        question.setDisable(true);
        send.setDisable(true);
        List<AiEngine.Turn> sent = new ArrayList<>(history);
        new Thread(() -> {
            AiEngine.Answer a;
            long started = System.nanoTime();
            try {
                a = router().ask(sent, text);
            } catch (RuntimeException | LinkageError e) {
                a = new AiEngine.Answer(EngineText.t("I could not answer that on this machine.",
                        "I could not answer that on this machine."), AiEngine.BUILTIN_COMMAND, "error", false);
            }
            long ms = (System.nanoTime() - started) / 1_000_000L;
            final AiEngine.Answer answer = a;
            Platform.runLater(() -> {
                lastAnswerMs = ms;
                history.add(new AiEngine.Turn("user", text));
                history.add(new AiEngine.Turn("assistant", answer.text == null ? "" : answer.text));
                addTurn("assistant", answer.text == null ? "" : answer.text, answer.engineId, answer.fallbackReason);
                question.setDisable(false);
                send.setDisable(false);
                question.requestFocus();
                refreshStatus();
            });
        }, "ryxo-assistant-ask").start();
    }

    private void addTurn(String role, String text, String engineId, String reason) {
        transcript.getChildren().remove(emptyHint);
        VBox block = new VBox(4);
        Label who = new Label("user".equals(role) ? T.t("You") : engineName(engineId));
        who.getStyleClass().add("metric-note");
        Label body = new Label(text);
        body.setWrapText(true);
        block.getChildren().addAll(who, body);
        if (reason != null && !reason.isEmpty()) {
            Label why = new Label(reasonText(reason));
            why.setWrapText(true);
            why.getStyleClass().add("metric-note");
            block.getChildren().add(why);
        }
        transcript.getChildren().add(block);
        Platform.runLater(() -> transcriptScroll.setVvalue(1.0));
    }

    private void refreshStatus() {
        EngineRouter r = router();
        EngineRouter.Status st = r.status();
        engineBadge.setText(engineName(st.answeredBy));

        String model = st.modelState;
        String modelLine;
        if (model.isEmpty()) {
            modelLine = lastAnswerMs > 0
                    ? EngineText.fmt("Model: answered the last question in {0} ms.", "Model: answered the last question in {0} ms.", lastAnswerMs)
                    : EngineText.t("Model: the small model shipped with this build is in place.",
                            "Model: the small model shipped with this build is in place.");
        } else if ("model-missing".equals(model)) {
            modelLine = EngineText.t("Model: not in this edition, so the command engine answers.",
                    "Model: not in this edition, so the command engine answers.");
        } else if ("runtime-missing".equals(model)) {
            modelLine = EngineText.t("Model: the program that runs it is missing from this installation, so the command engine answers.",
                    "Model: the program that runs it is missing from this installation, so the command engine answers.");
        } else if ("slow".equals(model)) {
            modelLine = EngineText.t("Model: it was too slow here, so the command engine answers until you try it again.",
                    "Model: it was too slow here, so the command engine answers until you try it again.");
        } else {
            modelLine = EngineText.t("Model: it did not load, so the command engine answers until you try it again.",
                    "Model: it did not load, so the command engine answers until you try it again.");
        }
        modelState.setText(modelLine);

        String link = r.linkState();
        if (link.isEmpty()) {
            linkState.setText(EngineText.fmt("RYXO AI: linked ({0}).", "RYXO AI: linked ({0}).", st.linkedEdition));
        } else if ("link-unavailable".equals(link)) {
            linkState.setText(EngineText.t("RYXO AI: the link is not part of this edition.",
                    "RYXO AI: the link is not part of this edition."));
        } else if ("disconnected".equals(link)) {
            linkState.setText(EngineText.t("RYXO AI: disconnected by you. Connect it again to use its engine here.",
                    "RYXO AI: disconnected by you. Connect it again to use its engine here."));
        } else if ("not-linked".equals(link)) {
            linkState.setText(EngineText.t("RYXO AI: not linked. Link it in the Integration Manager to use its engine here.",
                    "RYXO AI: not linked. Link it in the Integration Manager to use its engine here."));
        } else {
            linkState.setText(EngineText.t("RYXO AI: the link is there but not usable right now.",
                    "RYXO AI: the link is there but not usable right now."));
        }

        retryModel.setVisible(!"".equals(model) && !"model-missing".equals(model));
        retryModel.setManaged(retryModel.isVisible());
        disconnect.setVisible(link.isEmpty());
        disconnect.setManaged(disconnect.isVisible());
        connect.setVisible("disconnected".equals(link));
        connect.setManaged(connect.isVisible());

        if (st.fallbackReason == null || st.fallbackReason.isEmpty()) {
            fallbackState.setText("");
            fallbackState.setManaged(false);
        } else {
            fallbackState.setManaged(true);
            fallbackState.setText(reasonText(st.fallbackReason));
        }
    }

    private static String engineName(String engineId) {
        if (AiEngine.RYXO_AI.equals(engineId)) return T.t("RYXO AI");
        if (AiEngine.BUILTIN_MODEL.equals(engineId)) return T.t("Built-in model");
        return T.t("Built-in command engine");
    }

    /** Every fallback says which engine stepped aside and why, in words rather than a code. */
    private static String reasonText(String code) {
        String c = code == null ? "" : code;
        String said;
        if (c.contains("not-linked")) {
            said = EngineText.t("RYXO AI is not linked.", "RYXO AI is not linked.");
        } else if (c.contains("disconnected")) {
            said = EngineText.t("You disconnected RYXO AI from this desktop.",
                    "You disconnected RYXO AI from this desktop.");
        } else if (c.contains("link-unavailable")) {
            said = EngineText.t("RYXO AI is not part of this edition.", "RYXO AI is not part of this edition.");
        } else if (c.contains("model-missing")) {
            said = EngineText.t("This edition does not carry the model.", "This edition does not carry the model.");
        } else if (c.contains("runtime-missing")) {
            said = EngineText.t("The program that runs the model is missing from this installation.",
                    "The program that runs the model is missing from this installation.");
        } else if (c.contains("slow")) {
            said = EngineText.t("The model was too slow here.", "The model was too slow here.");
        } else if (c.contains("load-failed")) {
            said = EngineText.t("The model did not load.", "The model did not load.");
        } else if (c.contains("io") || c.contains("error")) {
            said = EngineText.t("The link to RYXO AI failed.", "The link to RYXO AI failed.");
        } else {
            said = EngineText.t("RYXO AI did not answer.", "RYXO AI did not answer.");
        }
        return EngineText.fmt("Stepped down: {0}", "Stepped down: {0}", said);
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
        // The page is exactly the window height, so the Ask card's input row sits on the bottom edge.
        root.setFitToHeight(true);
        return root;
    }
}

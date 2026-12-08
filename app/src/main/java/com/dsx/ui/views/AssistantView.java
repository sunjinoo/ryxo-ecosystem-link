package com.dsx.ui.views;

import com.dsx.i18n.T;

import com.dsx.ai.Assistant;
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
 * The assistant page. Two answering paths exist and the page states which one is live:
 * a configured model endpoint, or the preset assistant that ships with the build.
 */
public final class AssistantView implements View {
    private final AppContext ctx;
    private final Shell shell;
    private final ScrollPane root = new ScrollPane();
    private final VBox content = new VBox(14);

    private final VBox transcript = new VBox(10);
    private final ScrollPane transcriptScroll = new ScrollPane();
    private final TextArea input = new TextArea();
    private final Button send = new Button(T.t("Send"));
    private final Label statusBadge = new Label();
    private final Label statusLine = new Label();
    private final Label keyState = new Label();
    private final TextField endpointField = new TextField();
    private final TextField modelField = new TextField();
    private final PasswordField keyField = new PasswordField();
    private final List<Assistant.Turn> history = new ArrayList<>();
    private final VBox starters = new VBox(8);
    private boolean built;
    private boolean busy;

    private final Label voiceState = new Label();
    private final Label voiceCapability = new Label();
    private final ComboBox<String> voiceProfile = new ComboBox<>();
    private final CheckBox speakReplies = new CheckBox();
    private final CheckBox wakeWord = new CheckBox();
    private final TextField wakePhraseField = new TextField();
    private final Label wakePhraseList = new Label();
    private boolean voiceWiring;

    public AssistantView(AppContext ctx, Shell shell) {
        this.ctx = ctx;
        this.shell = shell;
        root.setFitToWidth(true);
        content.setPadding(new Insets(18, 20, 26, 20));
        root.setContent(content);
    }

    @Override public String id() { return "assistant"; }
    @Override public String title() { return "AI Assistant"; }
    @Override public Node node() { return root; }

    @Override
    public void onShow() {
        if (!built) build();
        refreshStatus();
        if (built) refreshVoice();
    }

    private void build() {
        built = true;

        VBox titles = new VBox(2);
        Label t = new Label(T.t("AI assistant"));
        t.getStyleClass().add("section-title");
        Label sub = new Label(T.t("Design help for this app. Answers come either from a model endpoint you configure with your own key, "
                + "or from the preset assistant built into this copy - the badge always says which."));
        sub.getStyleClass().add("section-sub");
        sub.setWrapText(true);
        titles.getChildren().addAll(t, sub);

        Card chat = new Card(T.t("CONVERSATION")).withAccentBar();
        statusBadge.getStyleClass().addAll("badge", "badge-warn");
        chat.headerRight(statusBadge);

        transcript.setFillWidth(true);
        transcript.setPadding(new Insets(2, 2, 2, 2));
        transcriptScroll.setContent(transcript);
        transcriptScroll.setFitToWidth(true);
        transcriptScroll.setMinHeight(240);
        transcriptScroll.setPrefHeight(240);
        VBox.setVgrow(transcriptScroll, Priority.ALWAYS);
        transcriptScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);

        input.setPromptText(T.t("Ask about themes, the current counters, plugins, rules, widgets, or connecting a model..."));
        input.setWrapText(true);
        input.setPrefRowCount(2);
        input.setPrefHeight(62);
        input.setOnKeyPressed(e -> {
            if (e.getCode() == javafx.scene.input.KeyCode.ENTER && !e.isShiftDown()) {
                e.consume();
                sendMessage();
            }
        });
        send.getStyleClass().add("primary-button");
        send.setDefaultButton(false);
        send.setOnAction(e -> sendMessage());

        HBox inputRow = new HBox(10, input, send);
        HBox.setHgrow(input, Priority.ALWAYS);
        inputRow.setAlignment(Pos.BOTTOM_LEFT);
        send.setMinWidth(96);
        send.setMinHeight(62);

        Label startLbl = new Label(T.t("START WITH"));
        startLbl.getStyleClass().add("eyebrow");
        javafx.scene.layout.GridPane grid = new javafx.scene.layout.GridPane();
        grid.setHgap(8);
        grid.setVgap(8);
        String[] prompts = {"What can this build do?", "Suggest a theme", "How are my counters?", "How do I install a plugin?",
                "Which triggers does automation support?", "How does gaming mode work?"};
        for (int i = 0; i < prompts.length; i++) {
            final String pr = prompts[i];
            Button b = new Button(pr);
            b.getStyleClass().add("ghost-button");
            b.setMaxWidth(Double.MAX_VALUE);
            b.setOnAction(e -> { input.setText(pr); sendMessage(); });
            grid.add(b, i % 2, i / 2);
        }
        javafx.scene.layout.ColumnConstraints c1 = new javafx.scene.layout.ColumnConstraints();
        c1.setPercentWidth(50);
        javafx.scene.layout.ColumnConstraints c2 = new javafx.scene.layout.ColumnConstraints();
        c2.setPercentWidth(50);
        grid.getColumnConstraints().addAll(c1, c2);
        starters.getChildren().addAll(startLbl, grid);

        Label memoryNote = new Label(T.t("Conversation history stays in memory for this session only; it is not written to disk."));
        memoryNote.getStyleClass().add("metric-note");
        memoryNote.setWrapText(true);

        VBox chatBody = new VBox(10, transcriptScroll, inputRow, memoryNote);
        VBox.setVgrow(chatBody, Priority.ALWAYS);
        chat.setMaxHeight(Double.MAX_VALUE);
        chat.setBody(chatBody);

        // ---- right column: connection + what it knows
        Card conn = new Card(T.t("MODEL CONNECTION")).withAccentBar();
        keyState.getStyleClass().addAll("badge", "badge-warn");

        Label endpointLbl = new Label(T.t("ENDPOINT"));
        endpointLbl.getStyleClass().add("eyebrow");
        endpointField.setPromptText(T.t("https://api.openai.com/v1/chat/completions"));
        Label modelLbl = new Label(T.t("MODEL"));
        modelLbl.getStyleClass().add("eyebrow");
        modelField.setPromptText(T.t("gpt-4o-mini"));
        Label keyLbl = new Label(T.t("API KEY"));
        keyLbl.getStyleClass().add("eyebrow");
        keyField.setPromptText(T.t("Stored in ai.key with owner-only permissions"));

        Button saveKey = new Button(T.t("Save key"));
        saveKey.getStyleClass().add("primary-button");
        saveKey.setOnAction(e -> {
            String k = keyField.getText() == null ? "" : keyField.getText().trim();
            if (k.isEmpty()) {
                ctx.notifications.warn("Nothing saved", "The key field was empty.");
                return;
            }
            try {
                assistant().saveKey(k);
                keyField.clear();
                ctx.notifications.success("Key saved", "Stored on this machine only, owner-readable only. It is never shown again.");
            } catch (Exception ex) {
                ctx.notifications.error("Could not save the key", String.valueOf(ex.getMessage()));
            }
            refreshStatus();
        });
        Button test = new Button(T.t("Test connection"));
        test.getStyleClass().add("ghost-button");
        test.setOnAction(e -> testConnection());
        Button removeKey = new Button(T.t("Remove key"));
        removeKey.getStyleClass().add("danger-button");
        removeKey.setOnAction(e -> { assistant().clearKey(); refreshStatus(); });

        HBox connActions = new HBox(8, saveKey, test, removeKey);
        connActions.setAlignment(Pos.CENTER_LEFT);

        Label keyHelp = new Label(T.t("The key is written to ai.key in this app's data folder, readable by your user account only. "
                + "It is never logged, never shown back in this page, and never sent anywhere except the endpoint above. "
                + "Leave it empty to keep using the preset assistant."));
        keyHelp.getStyleClass().add("metric-note");
        keyHelp.setWrapText(true);

        VBox connBox = new VBox(6, keyState, endpointLbl, endpointField, modelLbl, modelField, keyLbl, keyField, connActions, keyHelp);
        conn.setBody(connBox);

        Card knows = new Card(T.t("WHAT THE PRESET CAN ANSWER")).withAccentBar();
        VBox list = new VBox(5);
        for (String line : new String[]{
                "Themes and parts: which of the " + com.dsx.desktop.DesktopThemes.ALL.size() + " desktop themes fits the time of day, what the " + com.dsx.appskin.AppSkins.all().size() + " full skins change, and what the editor does.",
                "Counters: the same CPU, memory and process figures the dashboard is reading right now.",
                "Plugins: how a plugin folder is scanned, what permissions look like, and why nothing runs before approval.",
                "Rules: which triggers this build supports, including the ones marked unsupported on this OS.",
                "Widgets, gaming mode, wallpaper: what each one really changes and where the OS limits it.",
                "It cannot run system commands, open websites, or answer questions outside this app's own scope."
        }) {
            Label l = new Label("- " + line);
            l.getStyleClass().add("metric-note");
            l.setWrapText(true);
            list.getChildren().add(l);
        }
        knows.setBody(list);

        VBox right = new VBox(14, conn, toolsCard(), knows);
        HBox.setHgrow(right, Priority.ALWAYS);

        HBox columns = new HBox(14, chat, right);
        HBox.setHgrow(chat, Priority.ALWAYS);
        chat.setMaxWidth(Double.MAX_VALUE);
        right.setPrefWidth(430);
        right.setMinWidth(360);

        endpointField.textProperty().addListener((o, ov, nv) -> a0().setEndpoint(nv));
        modelField.textProperty().addListener((o, ov, nv) -> a0().setModel(nv));

        content.getChildren().addAll(titles, columns, voiceCard(), new VoiceEnginePanel().node());

        transcript.getChildren().add(starters);
        addBubble("assistant", "Ready. " + (assistant().configured()
                ? "A key is stored, so answers come from your configured model."
                : "No key is stored, so I am answering from the preset rules built into this copy."));
    }


    /** The actions Lisa may take, with the gate in plain sight: a sensitive call asks first. */
    private Card toolsCard() {
        Card card = new Card(T.t("ACTIONS LISA CAN TAKE")).withAccentBar();
        Label note = new Label(T.t("RYXO performs these itself; none of them is a shell command. "
                + "A sensitive action shows its exact arguments and waits for your yes, and a refusal is reported as a refusal."));
        note.getStyleClass().add("metric-note");
        note.setWrapText(true);

        ComboBox<String> picker = new ComboBox<>();
        for (com.dsx.ai.tools.RyxoTool t : shell.tools().all()) {
            picker.getItems().add(t.id() + "  [" + t.sensitivity() + "]");
        }
        picker.setPromptText(T.t("Choose an action"));
        picker.setMaxWidth(Double.MAX_VALUE);

        Label argsLbl = new Label(T.t("ARGUMENTS"));
        argsLbl.getStyleClass().add("eyebrow");
        TextField argsField = new TextField();
        argsField.setPromptText(T.t("page = settings"));
        Label result = new Label();
        result.getStyleClass().add("metric-note");
        result.setWrapText(true);

        Button run = new Button(T.t("Run action"));
        run.getStyleClass().add("primary-button");
        run.setOnAction(e -> {
            String picked = picker.getValue();
            if (picked == null) {
                result.setText(T.t("Pick an action first."));
                return;
            }
            String id = picked.split("  \\[")[0].trim();
            com.dsx.ai.tools.ToolRegistry.Result r = shell.tools().execute(id, parseArgs(argsField.getText()), this::confirmTool);
            result.setText((r.refused ? T.t("Refused") + ": " : r.ran ? T.t("Done") + ": " : T.t("Not run") + ": ") + r.message);
        });

        VBox box = new VBox(6, note, picker, argsLbl, argsField, run, result);
        card.setBody(box);
        return card;
    }

    /** key = value pairs, separated by commas, semicolons or spaces. */
    private static java.util.Map<String, Object> parseArgs(String text) {
        java.util.Map<String, Object> args = new java.util.LinkedHashMap<>();
        if (text == null) return args;
        for (String part : text.split("[,;]|\\s{2,}")) {
            String p = part.trim();
            if (p.isEmpty()) continue;
            int eq = p.indexOf('=');
            if (eq <= 0) { args.put(p, "true"); continue; }
            args.put(p.substring(0, eq).trim(), p.substring(eq + 1).trim());
        }
        return args;
    }

    /** The confirmation the gate needs, with the arguments spelled out. */
    private boolean confirmTool(com.dsx.ai.tools.RyxoTool tool, java.util.Map<String, Object> args) {
        Alert a = new Alert(Alert.AlertType.CONFIRMATION);
        a.setTitle(T.t("Confirm action"));
        a.setHeaderText(tool.id() + " is marked " + tool.sensitivity());
        a.setContentText(tool.description() + "\n\n" + T.t("Arguments") + ": " + args);
        ButtonType yes = new ButtonType(T.t("Run it"), ButtonBar.ButtonData.YES);
        ButtonType no = new ButtonType(T.t("Cancel"), ButtonBar.ButtonData.CANCEL_CLOSE);
        a.getButtonTypes().setAll(no, yes);
        return a.showAndWait().filter(b -> b == yes).isPresent();
    }

    /** Lisa: her two greetings, the six voices, spoken replies, the wake phrase and the real capability line. */
    private Card voiceCard() {
        Card card = new Card(T.t("LISA - VOICE ASSISTANT")).withAccentBar();
        voiceState.getStyleClass().addAll("badge", "badge-ok");
        card.headerRight(voiceState);

        Label greetingEn = new Label(T.t("Hello! I'm Lisa, your personal assistant. How can I help you?"));
        greetingEn.getStyleClass().add("metric-note");
        greetingEn.setWrapText(true);
        Label greetingAr = new Label(T.t("أهلًا! أنا Lisa، مساعدتك الشخصية. أقدر أساعدك في إيه؟"));
        greetingAr.getStyleClass().add("metric-note");
        greetingAr.setWrapText(true);
        greetingAr.setNodeOrientation(javafx.geometry.NodeOrientation.RIGHT_TO_LEFT);

        Button greet = new Button(T.t("Hear the greeting"));
        greet.getStyleClass().add("ghost-button");
        greet.setOnAction(e -> {
            boolean arabic = "ar".equals(com.dsx.i18n.I18n.code());
            if (!ctx.voice.speak(arabic ? greetingAr.getText() : greetingEn.getText())) {
                ctx.notifications.warn(T.t("Cannot speak"), ctx.voice.lastError());
            }
            refreshVoice();
        });

        Button stop = new Button(T.t("Stop"));
        stop.getStyleClass().add("danger-button");
        stop.setOnAction(e -> { ctx.voice.stop(); refreshVoice(); });

        Button listen = new Button(T.t("Listen once"));
        listen.getStyleClass().add("ghost-button");
        listen.setOnAction(e -> listenOnce());

        HBox greetRow = new HBox(8, greet, listen, stop);
        greetRow.setAlignment(Pos.CENTER_LEFT);

        voiceCapability.getStyleClass().add("metric-note");
        voiceCapability.setWrapText(true);

        Label profileLbl = new Label(T.t("VOICE"));
        profileLbl.getStyleClass().add("eyebrow");
        java.util.List<com.dsx.voice.VoiceProfile> profiles = com.dsx.voice.VoiceProfile.ALL;
        for (com.dsx.voice.VoiceProfile p : profiles) {
            voiceProfile.getItems().add(p.name + " · " + p.nameAr + " · " + T.fmt("{0} words a minute", p.wordsPerMinute));
        }
        voiceProfile.setMaxWidth(Double.MAX_VALUE);
        voiceProfile.setOnAction(e -> {
            if (voiceWiring) return;
            int i = voiceProfile.getSelectionModel().getSelectedIndex();
            if (i < 0 || i >= profiles.size()) return;
            ctx.voice.setProfile(profiles.get(i).id);
            refreshVoice();
        });
        Label profileNote = new Label(T.t("A profile sets the speaking rate and pitch handed to the system voice. "
                + "Nothing is recorded and nothing is uploaded."));
        profileNote.getStyleClass().add("metric-note");
        profileNote.setWrapText(true);

        speakReplies.setText(T.t("Speak replies aloud"));
        speakReplies.setOnAction(e -> {
            if (voiceWiring) return;
            ctx.voice.setSpokenReplies(speakReplies.isSelected());
            refreshVoice();
        });

        wakeWord.setText(T.t("Wake word"));
        wakeWord.setOnAction(e -> {
            if (voiceWiring) return;
            if (wakeWord.isSelected()) {
                if (!ctx.voice.startWakeWord()) {
                    ctx.notifications.warn(T.t("Wake word is not available"),
                            ctx.voice.lastError() + " " + T.t("Install a local recogniser and the switch will work."));
                    voiceWiring = true;
                    wakeWord.setSelected(false);
                    voiceWiring = false;
                }
            } else {
                ctx.voice.stopWakeWord();
            }
            refreshVoice();
        });

        wakePhraseField.setPromptText(T.t("Add a wake phrase, for example: hey lisa"));
        Button addPhrase = new Button(T.t("Add phrase"));
        addPhrase.getStyleClass().add("ghost-button");
        addPhrase.setOnAction(e -> {
            String p = wakePhraseField.getText() == null ? "" : wakePhraseField.getText().trim();
            if (p.isEmpty()) return;
            ctx.voice.addWakePhrase(p);
            wakePhraseField.clear();
            refreshVoice();
        });
        wakePhraseList.getStyleClass().add("metric-note");
        wakePhraseList.setWrapText(true);

        Label wakeNote = new Label(T.t("Background listening is optional and off by default. With the switch on, "
                + "the microphone is used only to look for these phrases; the audio is transcribed on this machine "
                + "and the clip is deleted straight away."));
        wakeNote.getStyleClass().add("metric-note");
        wakeNote.setWrapText(true);

        HBox phraseRow = new HBox(8, wakePhraseField, addPhrase);
        HBox.setHgrow(wakePhraseField, Priority.ALWAYS);
        phraseRow.setAlignment(Pos.CENTER_LEFT);

        VBox body = new VBox(8, greetingEn, greetingAr, greetRow, voiceCapability, profileLbl, voiceProfile,
                profileNote, speakReplies, wakeWord, phraseRow, wakePhraseList, wakeNote);
        card.setBody(body);

        ctx.voice.onCommand(text -> Platform.runLater(() -> {
            if (!built) return;
            input.setText(text);
            sendMessage();
        }));
        refreshVoice();
        return card;
    }

    private void listenOnce() {
        com.dsx.voice.RecognitionEngine rec = ctx.voice.recognition();
        if (!rec.available()) {
            ctx.notifications.warn(T.t("Listening is not available"), rec.reason());
            refreshVoice();
            return;
        }
        ctx.voice.markListening();
        refreshVoice();
        new Thread(() -> {
            String heard = null;
            String error = null;
            try {
                heard = rec.listenOnce(6);
            } catch (Exception ex) {
                error = String.valueOf(ex.getMessage());
            }
            final String h = heard;
            final String err = error;
            Platform.runLater(() -> {
                if (err != null) {
                    ctx.voice.markError(err);
                    ctx.notifications.error(T.t("Listening failed"), err);
                } else if (h == null || h.isBlank()) {
                    ctx.voice.markIdle();
                    addBubble("error", T.t("Nothing was recognised, so no command was run."));
                } else {
                    ctx.voice.markProcessing();
                    addBubble("user", h);
                    history.add(new Assistant.Turn("user", h));
                    ctx.voice.markIdle();
                    input.setText(h);
                }
                refreshVoice();
            });
        }, "dsx-listen").start();
    }

    private void refreshVoice() {
        com.dsx.voice.VoiceService v = ctx.voice;
        voiceState.setText(v.state().name());
        voiceState.getStyleClass().setAll("badge", switch (v.state()) {
            case ERROR -> "badge-bad";
            case LISTENING, PROCESSING, SPEAKING -> "badge-warn";
            default -> "badge-ok";
        });
        String caps = v.describe();
        if (v.state() == com.dsx.voice.VoiceService.State.ERROR && !v.lastError().isBlank()) {
            caps = caps + "\n" + T.t("Last error: ") + v.lastError();
        }
        voiceCapability.setText(caps);
        voiceWiring = true;
        int idx = 0;
        for (int i = 0; i < com.dsx.voice.VoiceProfile.ALL.size(); i++) {
            if (com.dsx.voice.VoiceProfile.ALL.get(i).id.equals(v.profile().id)) idx = i;
        }
        if (voiceProfile.getSelectionModel().getSelectedIndex() != idx) voiceProfile.getSelectionModel().select(idx);
        speakReplies.setSelected(v.spokenReplies());
        wakeWord.setSelected(v.wakeWordEnabled());
        voiceWiring = false;
        wakePhraseList.setText(T.fmt("Listening for: {0}", String.join(", ", v.wakePhrases())));
    }

    private Assistant assistant() { return ctx.assistant; }

    private Assistant a0() { return ctx.assistant; }

    private void refreshStatus() {
        Assistant a = assistant();
        boolean configured = a.configured();
        statusBadge.setText(configured ? "MODEL: " + a.model() : "PRESET ASSISTANT - NO MODEL");
        statusBadge.getStyleClass().setAll("badge", configured ? "badge-ok" : "badge-warn");
        keyState.setText(configured ? "KEY STORED ON THIS MACHINE" : "NO KEY STORED");
        keyState.getStyleClass().setAll("badge", configured ? "badge-ok" : "badge-warn");
        endpointField.setText(a.endpoint());
        modelField.setText(a.model());
        statusLine.setText(T.t(""));
    }

    private void sendMessage() {
        String text = input.getText() == null ? "" : input.getText().trim();
        if (text.isEmpty() || busy) return;
        input.clear();
        starters.setVisible(false);
        starters.setManaged(false);
        addBubble("user", text);
        history.add(new Assistant.Turn("user", text));
        busy = true;
        send.setDisable(true);
        Label thinking = addBubble("assistant", assistant().configured() ? "Asking the configured model..." : "Thinking...");

        new Thread(() -> {
            Assistant.Reply r = assistant().ask(text, history);
            Platform.runLater(() -> {
                busy = false;
                send.setDisable(false);
                transcript.getChildren().remove(thinking);
                if (r.error != null) {
                    addBubble("error", r.error + "\n\nNo answer was produced, so nothing is being presented as an answer.");
                } else {
                    addBubble("assistant", r.text);
                    history.add(new Assistant.Turn("assistant", r.text));
                    if (ctx.voice.spokenReplies()) ctx.voice.speak(r.text);
                    if (r.suggestedTheme != null) addThemeOffer(r.suggestedTheme);
                }
                transcriptScroll.setVvalue(1.0);
            });
        }, "dsx-assistant").start();
        transcriptScroll.setVvalue(1.0);
    }

    private void addThemeOffer(String themeId) {
        Button apply = new Button(T.fmt("Apply {0}", themeId));
        apply.getStyleClass().add("ghost-button");
        apply.setOnAction(e -> {
            ctx.themeEngine.apply(themeId);
            ctx.notifications.success("Theme applied", themeId + " is now active across the whole application.");
        });
        HBox row = new HBox(apply);
        row.setPadding(new Insets(0, 0, 0, 34));
        transcript.getChildren().add(row);
    }

    private Label addBubble(String who, String text) {
        Label l = new Label(text);
        l.setWrapText(true);
        l.setMaxWidth(Double.MAX_VALUE);
        l.setPadding(new Insets(10, 12, 10, 12));
        if ("user".equals(who)) l.getStyleClass().add("panel-inset");
        else if ("error".equals(who)) { l.getStyleClass().add("panel-inset"); l.getStyleClass().add("bad"); }
        else l.getStyleClass().add("hero");
        Label tag = new Label("user".equals(who) ? "YOU" : ("error".equals(who) ? "ERROR" : "ASSISTANT"));
        tag.getStyleClass().add("eyebrow");
        VBox box = new VBox(3, tag, l);
        if ("assistant".equals(who)) {
            Button speak = new Button(T.t("Speak"));
            speak.getStyleClass().add("ghost-button");
            speak.setOnAction(e -> {
                if (!ctx.voice.speak(text)) ctx.notifications.warn(T.t("Cannot speak"), ctx.voice.lastError());
            });
            HBox row = new HBox(speak);
            row.setAlignment(Pos.CENTER_LEFT);
            box.getChildren().add(row);
        }
        box.setFillWidth(true);
        transcript.getChildren().add(box);
        Platform.runLater(() -> transcriptScroll.setVvalue(1.0));
        return l;
    }

    private void testConnection() {
        if (!assistant().configured()) {
            ctx.notifications.warn("No key stored", "Store a key first; there is nothing to test yet.");
            return;
        }
        ctx.notifications.info("Testing", "Sending one short request to " + assistant().endpoint());
        new Thread(() -> {
            Assistant.Reply r = assistant().test();
            Platform.runLater(() -> {
                if (r.error != null) ctx.notifications.error("Connection failed", r.error);
                else ctx.notifications.success("Connection works", r.text);
            });
        }, "dsx-assistant-test").start();
    }
}

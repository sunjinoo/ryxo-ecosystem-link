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
        loadConversation();
        refreshMemory();
    }

    private boolean conversationLoaded;
    private String lastUserText = "";
    private Label lastAssistantBubble;

    /** Puts the stored conversation back on screen, so it survives a restart. */
    private void loadConversation() {
        if (conversationLoaded) return;
        conversationLoaded = true;
        for (com.dsx.ai.ChatStore.Msg m : assistant().chat().load()) {
            history.add(new Assistant.Turn(m.role, m.text));
            if ("user".equals(m.role)) lastUserText = m.text;
            Label bubble = addBubble(m.role, m.text);
            if ("assistant".equals(m.role)) lastAssistantBubble = bubble;
        }
        if (!history.isEmpty()) {
            starters.setVisible(false);
            starters.setManaged(false);
            transcriptScroll.setVvalue(1.0);
        }
    }

    private void persistConversation() {
        List<com.dsx.ai.ChatStore.Msg> msgs = new ArrayList<>();
        long now = System.currentTimeMillis();
        for (Assistant.Turn t : history) msgs.add(new com.dsx.ai.ChatStore.Msg(t.role, t.text, now));
        assistant().chat().save(msgs);
    }

    private void build() {
        built = true;

        VBox titles = new VBox(2);
        Label t = new Label(T.t("AI assistant"));
        t.getStyleClass().add("section-title");
        Label sub = new Label(T.t("Lisa answers with the language model installed on this machine, or with a model endpoint you configure "
                + "with your own key. The badge above the conversation always names the engine that is answering, and the actions card "
                + "lists what she can do inside RYXO."));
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

        Button newChat = new Button(T.t("New conversation"));
        newChat.getStyleClass().add("ghost-button");
        newChat.setOnAction(e -> {
            java.nio.file.Path archived = assistant().chat().newConversation();
            history.clear();
            transcript.getChildren().clear();
            lastUserText = "";
            lastAssistantBubble = null;
            starters.setVisible(true);
            starters.setManaged(true);
            ctx.notifications.info(T.t("New conversation"), archived == null
                    ? T.t("Started a new conversation.")
                    : T.t("The previous conversation was archived as ") + archived.getFileName());
        });

        Button copy = new Button(T.t("Copy last answer"));
        copy.getStyleClass().add("ghost-button");
        copy.setOnAction(e -> {
            String text = lastAssistantBubble == null ? "" : lastAssistantBubble.getText();
            if (text.isBlank()) { ctx.notifications.warn(T.t("Nothing to copy"), T.t("No answer yet in this conversation.")); return; }
            javafx.scene.input.ClipboardContent cc = new javafx.scene.input.ClipboardContent();
            cc.putString(text);
            javafx.scene.input.Clipboard.getSystemClipboard().setContent(cc);
            ctx.notifications.success(T.t("Copied"), T.t("The last answer is on the clipboard."));
        });

        Button again = new Button(T.t("Regenerate"));
        again.getStyleClass().add("ghost-button");
        again.setOnAction(e -> {
            if (lastUserText.isBlank()) { ctx.notifications.warn(T.t("Nothing to regenerate"), T.t("Ask something first.")); return; }
            if (lastAssistantBubble != null) {
                transcript.getChildren().remove(lastAssistantBubble);
                if (!history.isEmpty() && "assistant".equals(history.get(history.size() - 1).role)) {
                    history.remove(history.size() - 1);
                }
            }
            input.setText(lastUserText);
            sendMessage();
        });

        Button remember = new Button(T.t("Remember this"));
        remember.getStyleClass().add("ghost-button");
        remember.setOnAction(e -> {
            String text = lastAssistantBubble == null ? "" : lastAssistantBubble.getText();
            if (text.isBlank()) { ctx.notifications.warn(T.t("Nothing to remember"), T.t("There is no answer to keep yet.")); return; }
            assistant().memory().remember(text, new ArrayList<>(List.of("chat")));
            refreshMemory();
            ctx.notifications.success(T.t("Remembered"), T.t("Stored on this machine and searchable from the memory card."));
        });

        Button export = new Button(T.t("Export"));
        export.getStyleClass().add("ghost-button");
        export.setOnAction(e -> {
            if (history.isEmpty()) { ctx.notifications.warn(T.t("Nothing to export"), T.t("The conversation is empty.")); return; }
            javafx.stage.FileChooser fc = new javafx.stage.FileChooser();
            fc.setTitle(T.t("Export the conversation"));
            fc.setInitialFileName("ryxo-conversation.txt");
            java.io.File f = fc.showSaveDialog(shell.stage());
            if (f == null) return;
            StringBuilder b = new StringBuilder();
            for (Assistant.Turn turn : history) b.append(turn.role.toUpperCase()).append(": ").append(turn.text).append("\n\n");
            try {
                java.nio.file.Files.writeString(f.toPath(), b.toString());
                ctx.notifications.success(T.t("Exported"), f.getAbsolutePath());
            } catch (Exception ex) {
                ctx.notifications.error(T.t("Could not export"), String.valueOf(ex.getMessage()));
            }
        });

        CheckBox pin = new CheckBox(T.t("Pin this conversation"));
        pin.setSelected(assistant().chat().pinned());
        pin.setOnAction(e -> {
            assistant().chat().setPinned(pin.isSelected());
            ctx.notifications.info(T.t("Pinned"), pin.isSelected()
                    ? T.t("This conversation is pinned and stays at the top of the list.")
                    : T.t("This conversation is no longer pinned."));
        });

        Button good = new Button(T.t("Good answer"));
        good.getStyleClass().add("ghost-button");
        good.setOnAction(e -> rateLast("good"));
        Button bad = new Button(T.t("Bad answer"));
        bad.getStyleClass().add("ghost-button");
        bad.setOnAction(e -> rateLast("bad"));

        javafx.scene.layout.FlowPane chatControls = new javafx.scene.layout.FlowPane(8, 6,
                newChat, copy, again, remember, export, pin, good, bad);
        chatControls.setPrefWrapLength(620);
        chatControls.setAlignment(Pos.CENTER_LEFT);

        String cutoff = com.dsx.ai.llm.LlmManifest.QWEN_05B_Q4KM.knowledgeCutoff;
        Label knowledge = new Label(T.fmt("Knowledge: {0}", cutoff));
        knowledge.getStyleClass().add("metric-note");
        knowledge.setWrapText(true);

        Label memoryNote = new Label(T.t("This conversation is written to disk on this machine and comes back when you reopen the app. Nothing is sent anywhere unless you configure your own endpoint."));
        memoryNote.getStyleClass().add("metric-note");
        memoryNote.setWrapText(true);

        TextField command = new TextField();
        command.setPromptText(T.t("Tell Lisa what to do in RYXO: open settings, switch to the stealth-black theme, close game mode"));
        Label commandResult = new Label();
        commandResult.getStyleClass().add("metric-note");
        commandResult.setWrapText(true);
        Button commandRun = new Button(T.t("Run in RYXO"));
        commandRun.getStyleClass().add("ghost-button");
        Runnable doCommand = () -> {
            com.dsx.ai.tools.Commands.Match match =
                    com.dsx.ai.tools.Commands.parse(command.getText(), shell.pageIds());
            if (match == null) {
                commandResult.setText(T.t("That is not one of RYXO's own actions, so nothing was run. "
                        + "I control this application, not the operating system."));
                return;
            }
            com.dsx.ai.tools.ToolRegistry.Result r =
                    shell.tools().execute(match.tool, match.args, this::confirmTool);
            commandResult.setText((r.refused ? T.t("Refused") + ": " : r.ran ? T.t("Done") + ": " : T.t("Not run") + ": ") + r.message);
        };
        command.setOnKeyPressed(e -> {
            if (e.getCode() == javafx.scene.input.KeyCode.ENTER) { e.consume(); doCommand.run(); }
        });
        commandRun.setOnAction(e -> doCommand.run());
        HBox commandRow = new HBox(8, command, commandRun);
        HBox.setHgrow(command, Priority.ALWAYS);
        commandRow.setAlignment(Pos.CENTER_LEFT);
        VBox commandBox = new VBox(4, commandRow, commandResult);

        VBox chatBody = new VBox(10, transcriptScroll, chatControls, commandBox, inputRow, knowledge, memoryNote);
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
                + "Leave it empty to keep answering with the engine the badge names."));
        keyHelp.getStyleClass().add("metric-note");
        keyHelp.setWrapText(true);

        VBox connBox = new VBox(6, keyState, endpointLbl, endpointField, modelLbl, modelField, keyLbl, keyField, connActions, keyHelp);
        conn.setBody(connBox);

        Card knows = new Card(T.t("WHAT SHE CAN ANSWER AND DO")).withAccentBar();
        VBox list = new VBox(5);
        for (String line : new String[]{
                "Themes and parts: which of the " + com.dsx.desktop.DesktopThemes.ALL.size() + " desktop themes fits the time of day, what the " + com.dsx.appskin.AppSkins.all().size() + " full skins change, and what the editor does.",
                "Counters: the same CPU, memory and process figures the dashboard is reading right now.",
                "Plugins: how a plugin folder is scanned, what permissions look like, and why nothing runs before approval.",
                "Rules: which triggers this build supports, including the ones marked unsupported on this OS.",
                "Widgets, gaming mode, wallpaper: what each one really changes and where the OS limits it.",
                "Inside RYXO she acts: open a page, switch theme or skin, turn gaming mode on or off, put a widget on the desktop, "
                        + "keep text in the clipboard, and tell the desktop music player what to do.",
                "She cannot run system commands, open websites, or answer questions outside this app's own scope."
        }) {
            Label l = new Label("- " + line);
            l.getStyleClass().add("metric-note");
            l.setWrapText(true);
            list.getChildren().add(l);
        }
        knows.setBody(list);

        VBox right = new VBox(14, conn, toolsCard(), memoryCard(), knows);
        HBox.setHgrow(right, Priority.ALWAYS);

        HBox columns = new HBox(14, chat, right);
        HBox.setHgrow(chat, Priority.ALWAYS);
        chat.setMaxWidth(Double.MAX_VALUE);
        right.setPrefWidth(430);
        right.setMinWidth(360);

        endpointField.textProperty().addListener((o, ov, nv) -> a0().setEndpoint(nv));
        modelField.textProperty().addListener((o, ov, nv) -> a0().setModel(nv));

        content.getChildren().addAll(titles, columns);
        // One rule for every control on this page: it appears only when the machine can actually carry it out.
        if (ctx.voice.speech().available() || ctx.voice.recognition().available()) {
            content.getChildren().add(voiceCard());
        }
        content.getChildren().add(new VoiceEnginePanel().node());

        transcript.getChildren().add(starters);
        String greet;
        if (assistant().configured()) {
            greet = "A key is stored, so answers come from your configured model.";
        } else if (assistant().localModel().ready()) {
            greet = "Running the language model on this machine, with no key and no network.";
        } else if (!assistant().localModel().runtimePath().toString().isBlank()) {
            greet = "The local model is set up but cannot start right now: " + assistant().localModel().readiness();
        } else {
            greet = "No key is stored, so I am answering from the preset rules built into this copy.";
        }
        addBubble("assistant", "Ready. " + greet);
    }


    /** The actions Lisa may take, with the gate in plain sight: a sensitive call asks first. */
    private Card toolsCard() {
        Card card = new Card(T.t("ACTIONS LISA CAN TAKE")).withAccentBar();
        Label note = new Label(T.t("Lisa controls this application, not the operating system. RYXO performs these itself; none of them is a shell command. "
                + "For music, Lisa tells the desktop music player what to do; that is the player's own media controls, not control of the operating system. "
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

        HBox greetRow = new HBox(8, greet, stop);
        if (ctx.voice.recognition().available()) greetRow.getChildren().add(1, listen);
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
                profileNote, speakReplies);
        // A switch that cannot work is a promise. The microphone row exists only when a recogniser is installed.
        if (ctx.voice.recognition().available()) {
            body.getChildren().addAll(wakeWord, phraseRow, wakePhraseList, wakeNote);
        }
        card.setBody(body);

        ctx.voice.onCommand(text -> Platform.runLater(() -> {
            if (!built) return;
            // A spoken command is a command the owner already gave: it runs without a dialog. The result is put
            // in the conversation so nothing happens silently.
            com.dsx.ai.tools.Commands.Match match = com.dsx.ai.tools.Commands.parse(text, shell.pageIds());
            if (match != null) {
                com.dsx.ai.tools.ToolRegistry.Result r =
                        shell.tools().execute(match.tool, match.args, (tool, toolArgs) -> true);
                String said = (r.refused ? T.t("Refused") + ": " : r.ran ? T.t("Done") + ": " : T.t("Not run") + ": ") + r.message;
                addBubble("assistant", said);
                history.add(new Assistant.Turn("assistant", said));
                persistConversation();
                return;
            }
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
        boolean local = a.localModel().ready();
        boolean localConfigured = !a.localModel().runtimePath().toString().isBlank();
        String why = local ? "" : a.localModel().readiness();
        if (localConfigured) {
            statusBadge.setText("LOCAL MODEL: " + com.dsx.ai.llm.LlmManifest.QWEN_05B_Q4KM.id
                    + (local ? "" : " - NOT READY"));
            keyState.setText(local ? "LOCAL MODEL ON THIS MACHINE - NO KEY NEEDED"
                                   : "LOCAL MODEL CONFIGURED - NO KEY NEEDED");
        } else {
            statusBadge.setText(configured ? "MODEL: " + a.model() : "PRESET ASSISTANT - NO MODEL");
            keyState.setText(configured ? "KEY STORED ON THIS MACHINE" : "NO KEY STORED");
        }
        statusBadge.getStyleClass().setAll("badge", (local || (configured && !localConfigured)) ? "badge-ok" : "badge-warn");
        keyState.getStyleClass().setAll("badge", (local || (configured && !localConfigured)) ? "badge-ok" : "badge-warn");
        if (localConfigured && !local) { statusBadge.setTooltip(new javafx.scene.control.Tooltip(why)); }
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
        lastUserText = text;
        history.add(new Assistant.Turn("user", text));
        persistConversation();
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
                    Label answer = addBubble("assistant", r.text);
                    lastAssistantBubble = answer;
                    history.add(new Assistant.Turn("assistant", r.text));
                    if (ctx.voice.spokenReplies()) ctx.voice.speak(r.text);
                    if (r.suggestedTheme != null) addThemeOffer(r.suggestedTheme);
                }
                persistConversation();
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

    private final VBox memoryRows = new VBox(4);
    private final TextField memorySearch = new TextField();

    private Card memoryCard() {
        Card c = new Card(T.t("WHAT IT REMEMBERS")).withAccentBar();
        Label note = new Label(T.t("Notes you asked it to keep, stored in a plain file on this machine and searched by word overlap before each answer. Nothing is remembered that was not put here."));
        note.getStyleClass().add("metric-note");
        note.setWrapText(true);
        memorySearch.setPromptText(T.t("Search what it remembers"));
        memorySearch.textProperty().addListener((o, a, b) -> refreshMemory());
        c.setBody(new VBox(8, note, memorySearch, memoryRows));
        refreshMemory();
        return c;
    }

    private void refreshMemory() {
        if (memoryRows == null) return;
        memoryRows.getChildren().clear();
        List<com.dsx.ai.MemoryStore.Note> notes = assistant().memory().search(memorySearch.getText(), 12);
        if (notes.isEmpty()) {
            Label l = new Label(memorySearch.getText() == null || memorySearch.getText().isBlank()
                    ? T.t("Nothing remembered yet. Use Remember this on an answer to keep it.")
                    : T.t("Nothing remembered matches that search."));
            l.getStyleClass().add("metric-note");
            l.setWrapText(true);
            memoryRows.getChildren().add(l);
            return;
        }
        for (com.dsx.ai.MemoryStore.Note n : notes) {
            HBox row = new HBox(8);
            row.setAlignment(Pos.CENTER_LEFT);
            String shortText = n.text.length() > 120 ? n.text.substring(0, 120) + "..." : n.text;
            Label l = new Label(shortText.replace('\n', ' '));
            l.getStyleClass().add("metric-note");
            l.setWrapText(true);
            l.setMaxWidth(360);
            Button del = new Button(T.t("Forget"));
            del.getStyleClass().addAll("ghost-button", "danger-button");
            del.setOnAction(e -> { assistant().memory().forget(n.id); refreshMemory(); });
            row.getChildren().addAll(l, del);
            memoryRows.getChildren().add(row);
        }
    }

    private void rateLast(String rating) {
        int index = -1;
        for (int i = history.size() - 1; i >= 0; i--) {
            if ("assistant".equals(history.get(i).role)) { index = i; break; }
        }
        if (index < 0) { ctx.notifications.warn(T.t("Nothing to rate"), T.t("There is no answer yet.")); return; }
        assistant().chat().rate(index, rating);
        ctx.notifications.info(T.t("Rated"), "good".equals(rating) ? T.t("Marked as a good answer.") : T.t("Marked as a bad answer."));
    }
}

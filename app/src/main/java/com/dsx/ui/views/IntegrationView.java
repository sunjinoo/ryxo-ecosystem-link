package com.dsx.ui.views;

import com.dsx.i18n.T;
import com.dsx.integration.AiAction;
import com.dsx.integration.AiLink;
import com.dsx.integration.BuildRecord;
import com.dsx.integration.DesktopBridge;
import com.dsx.integration.EcosystemLink;
import com.dsx.ui.AppContext;
import com.dsx.ui.Shell;
import com.dsx.ui.View;
import com.dsx.ui.components.Card;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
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
 * the contract's own words - is shown. A person can then ask RYXO AI to allow one machine action: the AI decides, the
 * confirmation carries the command this desktop resolved, and nothing runs unless the AI allows it and the person
 * agrees. An action id or target this build did not publish never reaches a program.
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
    /** True once the AI granted a session in this visit; the machine actions stay disabled until then. */
    private volatile boolean sessionUp = false;
    private final java.util.List<Button> actionButtons = new java.util.ArrayList<>();
    /** The port the AI may reach this desktop on, live only while a session is. */
    /** The token and the inbound listener travel together, so the AI is never given a session nothing is holding. */
    private com.dsx.integration.PairingSession pairing;
    private final Label peers = new Label();
    /** What this desktop has pinned for the AI app's key, in the person's words, and the way to clear it. */
    private final Label pinState = new Label();
    // Short enough to be read whole: the sentence beside it says what the pin is and what forgetting it does.
    private final Button forgetPin = new Button(T.t("Forget identity"));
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

    @Override
    public void onLanguage() {
        // This page builds its labels once, so a language change has to throw them away and build them again.
        if (!built) return;
        content.getChildren().clear();
        built = false;
        build();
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
        // R-03: the pinned key is the value every later pairing is checked against, so the page says what is pinned and
        // offers the one way to clear it. Without this a reinstalled AI with a new key refused every pairing for good.
        pinState.getStyleClass().add("metric-note");
        pinState.setWrapText(true);
        forgetPin.getStyleClass().add("ghost-button");
        forgetPin.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        forgetPin.setOnAction(e -> {
            boolean cleared = com.dsx.integration.PeerHandshake.clearPin();
            refreshPin();
            detail.setText(cleared
                    ? T.t("The pinned AI identity is cleared. The next pairing will pin the key it finds.")
                    : T.t("Nothing was pinned, so there was nothing to clear."));
        });
        HBox pinRow = new HBox(8, pinState, forgetPin);
        pinRow.setAlignment(Pos.CENTER_LEFT);
        link.setBody(new VBox(10, state, detail, actions, pinRow));
        refreshPin();

        Card what = new Card(T.t("WHAT THIS BUILD CAN REACH")).withAccentBar();
        Label body = new Label(T.t("Full integration needs RYXO Desktop Infinity with RYXO AI Max or Infinity, and a signed build record whose key the AI side has pinned in its own build. Without both, the most this pair can be given is a session. When RYXO AI allows a machine action, this desktop runs it only after you confirm, and the confirmation shows the exact command worked out here. If the AI app is not running, or its switch for this desktop is off, the answer says so in its own words."));
        body.getStyleClass().add("metric-note");
        body.setWrapText(true);
        what.setBody(body);

        Card history = new Card(T.t("ANSWERS")).withAccentBar();
        history.setBody(log);

        javafx.scene.control.Button pick = new javafx.scene.control.Button(T.t("Choose the other app's folder"));
        pick.setOnAction(e -> choosePeer());
        Label linkTitle = new Label(T.t("Ecosystem link"));
        linkTitle.getStyleClass().add("h3");
        Label linkBody = new Label(T.t("The RYXO apps that carry the same linking code recognise each other here. This desktop writes its own entry and reads the other apps' entries; nothing is written into another app's folder."));
        linkBody.setWrapText(true);
        VBox linkCard = new VBox(8, linkTitle, linkBody, peers, pick);
        linkCard.getStyleClass().add("card");
        refreshLink();
        content.getChildren().addAll(new VBox(2, t, sub), link, linkCard, linkFileCard(), actionsCard(), what, history);
    }

    /**
     * The link file: where this desktop says where its data is, and what it found on the other side.
     *
     * <p>Three different sentences for three different facts - not installed, found but unreadable, newer than this
     * build - because a single "not linked" would be true in one of them and a lie in the other two.
     */
    private Node linkFileCard() {
        Card card = new Card(T.t("LINK FILE")).withAccentBar();
        Label state = new Label();
        state.setWrapText(true);
        state.getStyleClass().add("metric-note");
        Label paths = new Label();
        paths.setWrapText(true);
        paths.getStyleClass().add("metric-note");
        // What arrived and what is offered, by name. A file that is on the disk and not on this list is a file the
        // person cannot see, and "the file is there but nothing shows it" is not a link anyone can check.
        Label inboxList = new Label();
        inboxList.setWrapText(true);
        inboxList.getStyleClass().add("metric-note");
        Label outboxList = new Label();
        outboxList.setWrapText(true);
        outboxList.getStyleClass().add("metric-note");
        // One link button, and it finds the other app by itself. The owner was explicit: a picker as the primary
        // control is what makes a link feel broken, so the picker only appears when the search comes back with
        // nothing, beside the sentence that says RYXO AI was not found on this machine.
        Button linkNow = new Button(T.t("Link to RYXO AI"));
        Button pickFolder = new Button(T.t("Choose the other app's folder"));
        pickFolder.setVisible(false);
        pickFolder.setManaged(false);
        linkNow.setOnAction(e -> {
            DesktopBridge.Other found = DesktopBridge.link();
            state.setText(found.text());
            paths.setText(DesktopBridge.outbox() + "  |  " + DesktopBridge.inbox());
            listFiles(inboxList, outboxList);
            boolean absent = found.state == DesktopBridge.State.ABSENT;
            pickFolder.setVisible(absent);
            pickFolder.setManaged(absent);
        });
        pickFolder.setOnAction(e -> {
            choosePeer();
            DesktopBridge.Other found = DesktopBridge.readOther();
            state.setText(T.t(found.cause()));
            com.dsx.core.Log.info("integration: " + found.text() + " | " + DesktopBridge.outbox() + " | " + DesktopBridge.inbox());
            paths.setText(T.fmt("Link folder: {0}", DesktopBridge.outbox()));
            listFiles(inboxList, outboxList);
        });
        // Publish on open: a file that only appears when a button is pressed is a file the other side cannot rely on.
        try {
            DesktopBridge.write();
        } catch (Exception ignored) {
            // The state line below says it was not written, which is the honest answer.
        }
        state.setText(T.t(DesktopBridge.stateLine()));
        com.dsx.core.Log.info("integration: " + DesktopBridge.outbox() + " | " + DesktopBridge.inbox());
        paths.setText(T.fmt("Link folder: {0}", DesktopBridge.outbox()));
        listFiles(inboxList, outboxList);
        VBox box = new VBox(8, state, paths, inboxList, outboxList, new HBox(8, linkNow, pickFolder));
        card.setBody(box);
        return card;
    }

    /** Fills the two lists by name, with the count in front, or says plainly that the folder is empty. */
    private void listFiles(Label inboxList, Label outboxList) {
        inboxList.setText(DesktopBridge.listLine(T.t("From RYXO AI"), DesktopBridge.inboxFiles(), T.t("nothing yet")));
        outboxList.setText(DesktopBridge.listLine(T.t("From this desktop"), DesktopBridge.outboxFiles(), T.t("nothing yet")));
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

    /**
     * What the page shows once the proof has been asked for: a line-protocol claim of "full" stands only if the peer
     * proved its identity. Anything else keeps the session it was granted, so the page never reads Full integration on
     * the strength of an answer alone.
     */
    public static String stateAfterProof(String claimed, com.dsx.integration.PeerHandshake.Result proof) {
        if ("full".equals(claimed) && (proof == null || !proof.ok)) return "session";
        return claimed;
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
                if (pairing != null) pairing.close();
                pairing = new com.dsx.integration.PairingSession(edition, record == null ? null : record.toSend(),
                        com.dsx.core.AppPaths.logs().resolve("integration-inbound.log"));
                int listenPort = pairing.ensureListener();
                // R-03: the inbound path asks a person before it runs anything. The confirmer is installed with the
                // pairing, so a listener that is live always has someone to ask.
                com.dsx.integration.ActionListener.setConfirmer(IntegrationView::confirmInbound);
                AiLink.Answer a;
                try (AiLink.Session s = AiLink.Session.open(AiLink.PORT, edition,
                        record == null ? null : record.toSend(), pairing.token(), listenPort)) {
                    a = s.answer;
                }
                // R-03: "full" from the line protocol is a claim, not proof. Before the page shows Full integration the
                // AI side has to prove itself - hello/accept with a fresh nonce, this desktop's session echoed back, and
                // a signed build record whose key is pinned here. A peer that cannot prove it keeps the session it was
                // granted and the page says why it was not shown as full.
                String provenState = a.state;
                String proofRefusal = null;
                if ("full".equals(provenState)) {
                    com.dsx.integration.PeerHandshake.Result proof =
                            com.dsx.integration.PeerHandshake.run(AiLink.PORT, edition, pairing.token());
                    provenState = stateAfterProof(a.state, proof);
                    if (!proof.ok) proofRefusal = proof.reason;
                }
                // a build that cannot ask the person to confirm an action may not claim Full integration, whatever the
                // peer said: the state is what this desktop can do, and it cannot do that part
                provenState = com.dsx.integration.LinkStatus.stateFor(provenState);
                String inboundProblem = com.dsx.integration.LinkStatus.inboundProblem();
                head = "off".equals(provenState) ? T.t("Not connected")
                        : ("full".equals(provenState) ? T.t("Full integration") : T.t("Connected for this session"));
                sessionUp = !"off".equals(provenState);
                text = proofRefusal == null ? describe(a) : describeWithoutClaim(a) + "  " + T.t("Full integration not shown") + ": " + proofRefusal;
                if (record != null && !record.verified) text = text + "  " + T.t("Build record not sent") + ": " + record.problem;
                if (!inboundProblem.isBlank()) {
                    text = text + "  " + T.t("Full integration not shown") + ": " + inboundProblem;
                }
                // The inbound port lives only while a session does. A refused pair closes it here instead of leaving a
                // listener open on loopback for the rest of the session, which is what used to happen.
                if (!sessionUp) closeListener();
            } catch (Exception e) {
                closeListener();
                head = T.t("Not connected");
                sessionUp = false;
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
                refreshPin();
                connect.setDisable(false);
                for (Button b : actionButtons) b.setDisable(!sessionUp);
            });
        }, "ryxo-integration-ask").start();
    }


    /** The machine actions this build publishes, each one a real request to the AI and a real command here. */
    private Card actionsCard() {
        Card c = new Card(T.t("Machine actions")).withAccentBar();
        // R-07: the page resolves what this desktop publishes once, here, instead of walking the launcher's folders
        // again for every check an action goes through afterwards.
        AiAction.refreshTargets();
        java.util.List<String> ids = AiAction.publishedHere();
        VBox rows = new VBox(8);
        Label note = new Label(T.t("RYXO AI decides, this desktop acts, and you confirm in between. The confirmation shows the exact command that will run, worked out here and never taken from the AI's description. Nothing runs unless the AI allows it and you agree."));
        note.setWrapText(true);
        note.getStyleClass().add("metric-note");
        rows.getChildren().add(note);
        if (!ids.isEmpty() && !sessionUp) {
            Label first = new Label(T.t("Connect first: these stay disabled until RYXO AI grants a session, because an action with no session has nothing to allow it."));
            first.setWrapText(true);
            first.getStyleClass().add("metric-note");
            rows.getChildren().add(first);
        }
        if (ids.isEmpty()) {
            Label none = new Label(T.t("This build publishes no machine action right now. Nothing here has an application launcher, a game in your library, or a player interface this build can drive, so there is nothing for RYXO AI to allow, and the pairing does not claim machine control."));
            none.setWrapText(true);
            rows.getChildren().add(none);
        }
        for (String id : ids) {
            Button b = new Button(T.t(AiAction.label(id)));
            b.getStyleClass().add("ghost-button");
            b.setDisable(!sessionUp);
            b.setOnAction(e -> runAction(id, b));
            actionButtons.add(b);
            rows.getChildren().add(b);
        }
        c.setBody(rows);
        return c;
    }

    /** Asks the AI for one action, then acts only on its allowance and the person's confirmation. */
    private void runAction(String id, Button button) {
        button.setDisable(true);
        final String edition = com.dsx.components.Editions.activeId();
        final BuildRecord record = record(edition);
        final java.nio.file.Path audit = com.dsx.core.AppPaths.logs().resolve("integration-actions.log");
        new Thread(() -> {
            String message;
            // N-2: this path used to pair with a fresh 12-hex nonce and no listen port, so the session the AI was given
            // was not the one the inbound listener held and no action could ever arrive. It pairs with the session's own
            // token now, and makes sure the port the AI is told about is the one that is actually open.
            com.dsx.integration.PairingSession live = pairing;
            if (live == null) {
                live = new com.dsx.integration.PairingSession(edition, record == null ? null : record.toSend(),
                        com.dsx.core.AppPaths.logs().resolve("integration-inbound.log"));
                pairing = live;
            }
            int listenPort = live.ensureListener();
            try (AiLink.Session s = AiLink.Session.open(AiLink.PORT, edition,
                    record == null ? null : record.toSend(), live.token(), listenPort)) {
                AiAction.Reason refusal = AiAction.validateReason(edition, com.dsx.ui.DsxApp.version(), record, id,
                        targetFor(id), s.usable());
                if (!refusal.isEmpty()) {
                    AiAction.audit(audit, "action id=" + id + " target=" + targetFor(id) + " result=refused-here ran=no build="
                            + AiAction.buildTag() + " why=" + refusal.english().replace('\n', ' '));
                    message = refusal.translated();
                } else {
                    AiLink.Answer first = s.control(id, targetFor(id), false, "typed");
                    if ("needs-confirmation".equals(first.result) && AiAction.requiresConfirmation(AiAction.Source.TYPED)) {
                        boolean yes = confirmOnScreen(id);
                        if (!yes) {
                            AiAction.audit(audit, "action id=" + id + " target=" + targetFor(id) + " result=declined-by-person build=" + AiAction.buildTag());
                            message = T.t("You did not confirm, so nothing ran.");
                        } else {
                            AiLink.Answer allowed = s.control(id, targetFor(id), true, "typed");
                            message = finishAction(id, allowed, audit);
                        }
                    } else {
                        message = finishAction(id, first, audit);
                    }
                }
            } catch (Exception e) {
                message = T.t("The AI app did not answer") + ": " + (e.getMessage() == null ? e.toString() : e.getMessage());
                AiAction.audit(audit, "action id=" + id + " result=no-answer " + e.getClass().getSimpleName());
            }
            final String finalMessage = message;
            javafx.application.Platform.runLater(() -> {
                detail.setText(finalMessage);
                Label row = new Label(LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss")) + "  " + finalMessage);
                row.getStyleClass().add("metric-note");
                row.setWrapText(true);
                log.getChildren().add(0, row);
                button.setDisable(false);
            });
        }, "ryxo-integration-action").start();
    }

    /** Runs the action only when the AI allowed it, and says what actually happened. */
    private String finishAction(String id, AiLink.Answer answer, java.nio.file.Path audit) {
        if (!answer.ok) {
            AiAction.audit(audit, "action id=" + id + " result=" + answer.result + " ran=no build=" + AiAction.buildTag());
            return T.t("RYXO AI did not allow it") + ": " + answer.sentence();
        }
        AiAction.Result r = AiAction.run(id, targetFor(id));
        AiAction.audit(audit, "action id=" + id + " target=" + targetFor(id) + " result=allowed ran=" + (r.ok ? "yes" : "no") + " build=" + AiAction.buildTag()
                + " " + r.message.replace('\n', ' '));
        return r.translated();
    }

    /** Closes the inbound port, so a refused or failed pairing leaves nothing listening on loopback. */
    private void closeListener() {
        if (pairing != null) {
            // the proof belonged to that session, so it ends with it
            com.dsx.integration.PeerHandshake.forget(pairing.token());
            pairing.close();
            pairing = null;
        }
    }

    /** The target this desktop published for an action: the first one, which is the player or the first application. */
    private static String targetFor(String id) {
        java.util.List<AiAction.Target> t = AiAction.targets(id);
        return t.isEmpty() ? "" : t.get(0).id;
    }

    /**
     * The confirmation for an action the AI asked for, carrying the command this desktop resolved from its own table.
     *
     * <p>Called on the listener thread, so it waits for the person on the interface thread. The command shown is
     * {@code AiAction.resolved(action, target)} - worked out here, never taken from the AI's line - so the person sees
     * what will actually run.
     */
    public static boolean confirmInbound(com.dsx.integration.ActionListener.Request r) {
        java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(1);
        java.util.concurrent.atomic.AtomicBoolean yes = new java.util.concurrent.atomic.AtomicBoolean(false);
        javafx.application.Platform.runLater(() -> {
            Alert a = new Alert(Alert.AlertType.CONFIRMATION);
            a.setTitle(T.t("Confirm the action"));
            a.setHeaderText(T.t("RYXO AI asked this desktop to act. Allow it?"));
            StringBuilder body = new StringBuilder();
            // who is asking: the key that proved itself, whether it is a published build, and whether this desktop had
            // seen it before. A confirmation without the requester asks a person to approve an unnamed caller.
            body.append(T.t("From")).append(": RYXO AI ").append(r.edition).append('\n');
            body.append(T.t("Key")).append(": ").append(r.fingerprint.isEmpty() ? T.t("none")
                    : r.fingerprint.substring(0, 16) + "…");
            body.append(r.trusted ? "  (" + T.t("published RYXO build") + ")" : "  (" + T.t("not a published build") + ")");
            if (r.pinnedOnFirstContact) body.append("  ").append(T.t("pinned on first contact"));
            body.append('\n').append(T.t("Action")).append(": ").append(r.label)
                    .append(" (").append(r.action).append(')');
            if (!r.targetLabel.isBlank()) body.append('\n').append(T.t("Target")).append(": ").append(r.targetLabel);
            body.append('\n').append(T.t("This will run")).append(":\n").append(r.resolved);
            if (com.dsx.integration.ActionListener.consequential(r.action)) {
                body.append('\n').append(T.t("This starts a program on this machine."));
            }
            a.setContentText(body.toString());
            a.getButtonTypes().setAll(ButtonType.OK, ButtonType.CANCEL);
            a.showAndWait().ifPresent(bt -> yes.set(bt == ButtonType.OK));
            latch.countDown();
        });
        try {
            latch.await(120, java.util.concurrent.TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return yes.get();
    }

    /** The confirmation, on the interface thread, carrying the command this desktop resolved. */
    private boolean confirmOnScreen(String id) {
        java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(1);
        java.util.concurrent.atomic.AtomicBoolean yes = new java.util.concurrent.atomic.AtomicBoolean(false);
        javafx.application.Platform.runLater(() -> {
            Alert a = new Alert(Alert.AlertType.CONFIRMATION);
            a.setTitle(T.t("Confirm the action"));
            a.setHeaderText(T.t("RYXO AI asked this desktop to act. Allow it?"));
            a.setContentText(T.t("This will run") + ":\n" + AiAction.resolved(id, targetFor(id)));
            a.getButtonTypes().setAll(ButtonType.OK, ButtonType.CANCEL);
            a.showAndWait().ifPresent(bt -> yes.set(bt == ButtonType.OK));
            latch.countDown();
        });
        try {
            latch.await(120, java.util.concurrent.TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return yes.get();
    }

    /**
     * The answer without its own claim about the pairing state.
     *
     * <p>R-03: after a failed proof the detail line used to end with the AI's own sentence, which says "Full
     * integration" whatever the proof found. The page cannot correct a peer's words by appending to them, so when the
     * proof fails the peer's state sentence is not shown at all: the edition and the audit line are.
     */
    private String describeWithoutClaim(AiLink.Answer a) {
        StringBuilder b = new StringBuilder(T.t("Connected for this session"));
        if (!a.edition.isBlank()) b.append("  (").append(T.t("AI edition")).append(": ").append(a.edition).append(")");
        if (!a.audit.isBlank()) b.append("  audit ").append(a.audit);
        return b.toString().trim();
    }

    private String describe(AiLink.Answer a) {
        StringBuilder b = new StringBuilder(a.describe());
        if (!a.edition.isBlank()) b.append("  (").append(T.t("AI edition") ).append(": ").append(a.edition).append(")");
        if (!a.audit.isBlank()) b.append("  audit ").append(a.audit);
        return b.toString().trim();
    }

    /**
     * The signed build record for this running edition, from the one candidate list.
     *
     * <p>This page kept its own list, with the working folder first: a build-record.json in whatever folder the process
     * happened to start from outranked the one shipped with the build, for the record this page actually sends. Every
     * other reader - PeerHandshake, LinkedEngine, the startup line - already used BuildRecord.defaultCandidates(), so
     * the page could send one record while the log described another. The order lives in one place now.
     */
    private static BuildRecord record(String edition) {
        return BuildRecord.forEdition(edition, BuildRecord.defaultCandidates());
    }

    /** Says what is pinned, in the person's words, and hides the clear button when nothing is. */
    private void refreshPin() {
        String pinned = com.dsx.integration.PeerHandshake.pinnedFingerprint();
        if (pinned.isBlank()) {
            pinState.setText(T.t("No AI identity is pinned yet. The first AI app that proves a signed identity will be pinned here, and every later pairing is checked against it."));
            forgetPin.setDisable(true);
        } else {
            pinState.setText(T.t("Pinned AI identity") + ": " + pinned.substring(0, 16) + "…");
            forgetPin.setDisable(false);
        }
    }

    /** What the shared link directory says right now, in the person's words rather than the code's. */
    private void refreshLink() {
        String edition = com.dsx.components.Editions.activeId();
        EcosystemLink.Pair p = EcosystemLink.sync("desktop", edition, com.dsx.ui.DsxApp.version());
        if (p.linked) {
            peers.setText(T.t("Linked") + ": " + String.join(" + ", p.apps)
                    + "  (" + T.t("pair") + " " + p.id.substring(0, 8) + ")");
        } else if (EcosystemLink.code() == null) {
            // The page itself is only in builds that carry the linking code class, so this says what is true of the
            // installation rather than of the edition: the code has not been provisioned here yet.
            peers.setText(T.t("No linking code is set up on this installation yet, so it cannot link with the other apps."));
        } else {
            peers.setText(T.t("No linked app yet.") + ("no peer".equals(p.problem) || p.problem.isEmpty() ? "" : "  " + p.problem));
        }
    }

    /** The manual pick for a portable install, where the other app is not in the standard place. */
    private void choosePeer() {
        javafx.stage.DirectoryChooser chooser = new javafx.stage.DirectoryChooser();
        chooser.setTitle(T.t("Choose the other app's folder"));
        java.io.File dir = chooser.showDialog(content.getScene() == null ? null : content.getScene().getWindow());
        if (dir == null) return;
        java.nio.file.Path candidate = dir.toPath().resolve("link").resolve(EcosystemLink.FILE_NAME);
        if (!java.nio.file.Files.isRegularFile(candidate)) candidate = dir.toPath().resolve(EcosystemLink.FILE_NAME);
        EcosystemLink.Peer peer = EcosystemLink.read(candidate);
        peers.setText(peer.linked
                ? T.t("That folder carries") + " " + peer.app + " " + peer.edition
                : T.t("That folder is not a linked app") + (peer.problem.isEmpty() ? "" : ": " + peer.problem));
    }

}

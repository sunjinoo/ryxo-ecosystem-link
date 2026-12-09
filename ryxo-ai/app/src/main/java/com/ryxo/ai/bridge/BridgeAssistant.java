package com.ryxo.ai.bridge;

import com.ryxo.ai.chat.ChatService;
import com.ryxo.ai.chat.Conversation;
import com.ryxo.ai.chat.Message;
import com.ryxo.ai.core.Speech;
import com.ryxo.ai.voice.VoiceService;

import java.io.IOException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * The bridge's assistant, made of the two things the application already has: the chat service that answers and the
 * voice that speaks. Either may be missing, and then the bridge answers with the contract's error kind instead.
 */
public final class BridgeAssistant implements Assistant {

    /** How long one question may take before the bridge answers with a reason instead of a result. */
    private static final int ANSWER_TIMEOUT_SECONDS = 180;

    private final ChatService chat;
    private final Speech speech;

    public BridgeAssistant(ChatService chat, Speech speech) {
        this.chat = chat;
        this.speech = speech;
    }

    @Override public boolean canAnswer() { return chat != null; }

    @Override public boolean canSpeak() { return speech != null && speech.canSpeak(); }

    @Override public String noAnswerReason() {
        return "no model is loaded in this build on this machine, so there is nothing to answer with";
    }

    @Override public String noSpeakReason() {
        if (speech == null) return "this edition has no voice";
        String why = speech.speechReason();
        return why == null || why.isEmpty() ? "the voice on this machine cannot produce audio" : why;
    }

    @Override
    public String answer(String question) throws Exception {
        if (chat == null) throw new IOException(noAnswerReason());
        Conversation conversation = chat.newConversation();
        CountDownLatch done = new CountDownLatch(1);
        StringBuilder text = new StringBuilder();
        String[] failure = new String[1];
        chat.send(conversation, question, ChatService.FAST, new ChatService.Stream() {
            @Override public void onToken(String piece) { if (piece != null) text.append(piece); }

            @Override public void onDone(Message assistantMessage, com.ryxo.ai.chat.ContextBuilder.Context context) {
                if (assistantMessage != null && assistantMessage.text != null && !assistantMessage.text.isEmpty()) {
                    text.setLength(0);
                    text.append(assistantMessage.text);
                }
                done.countDown();
            }

            @Override public void onError(String message) {
                failure[0] = message == null || message.isEmpty() ? "the model did not answer" : message;
                done.countDown();
            }
        });
        if (!done.await(ANSWER_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
            chat.stop();
            throw new IOException("the model did not finish in " + ANSWER_TIMEOUT_SECONDS + " seconds");
        }
        if (failure[0] != null) throw new IOException(failure[0]);
        String out = text.toString().trim();
        if (out.isEmpty()) throw new IOException("the model returned an empty answer");
        return out;
    }

    @Override
    public byte[] wav(String text) throws Exception {
        if (speech == null) throw new IOException(noSpeakReason());
        if (speech instanceof VoiceService service) return service.wav(text);
        throw new IOException(noSpeakReason());
    }
}

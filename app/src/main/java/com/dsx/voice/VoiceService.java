package com.dsx.voice;

import com.dsx.core.Log;
import com.dsx.core.Settings;
import com.dsx.i18n.I18n;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Lisa's voice: which profile, which language, whether it may speak at all, and what it is doing right now.
 *
 * Every state here is real. Speaking means a process is running; listening means the microphone is open and a
 * recogniser is installed; error carries the reason the last attempt failed. Nothing is set optimistically.
 */
public final class VoiceService {

    public enum State { IDLE, LISTENING, PROCESSING, SPEAKING, ERROR }

    private final Settings settings;
    private final SpeechEngine detectedSpeech = com.dsx.voice.tts.TtsEngines.detect();
    private final RecognitionEngine detectedRecognition = RecognitionEngine.detect();
    private final List<Consumer<State>> listeners = new ArrayList<>();
    private State state = State.IDLE;
    private String lastError = "";

    public VoiceService(Settings settings) {
        this.settings = settings;
    }

    /** For tests and for a caller that supplies its own engines. */
    public VoiceService(Settings settings, SpeechEngine speech, RecognitionEngine recognition) {
        this.settings = settings;
        this.speechOverride = speech;
        this.recognitionOverride = recognition;
    }

    private SpeechEngine speechOverride;
    private RecognitionEngine recognitionOverride;

    public SpeechEngine speech() { return speechOverride != null ? speechOverride : detectedSpeech; }

    public RecognitionEngine recognition() { return recognitionOverride != null ? recognitionOverride : detectedRecognition; }

    public State state() { return state; }

    public String lastError() { return lastError; }

    public void onChange(Consumer<State> listener) { listeners.add(listener); }

    private void setState(State next, String error) {
        state = next;
        lastError = error == null ? "" : error;
        for (Consumer<State> l : listeners) {
            try { l.accept(next); } catch (Exception e) { Log.error("voice listener failed", e); }
        }
    }

    public VoiceProfile profile() { return VoiceProfile.byId(settings.getString("voice.profile", VoiceProfile.defaultId())); }

    public void setProfile(String id) {
        settings.set("voice.profile", VoiceProfile.byId(id).id);
        settings.save();
    }

    public boolean spokenReplies() { return settings.getBool("voice.speakReplies", false); }

    public void setSpokenReplies(boolean on) {
        settings.set("voice.speakReplies", on);
        settings.save();
    }

    public boolean wakeWordEnabled() { return settings.getBool("voice.wakeWord", false); }

    public void setWakeWordEnabled(boolean on) {
        settings.set("voice.wakeWord", on);
        settings.save();
    }

    /** The phrases that activate Lisa. The first one is always her name. */
    public List<String> wakePhrases() {
        List<String> out = new ArrayList<>();
        out.add("lisa");
        for (Object o : settings.getList("voice.wakePhrases")) {
            String s = String.valueOf(o).trim().toLowerCase();
            if (!s.isEmpty() && !out.contains(s)) out.add(s);
        }
        return out;
    }

    public void addWakePhrase(String phrase) {
        String p = phrase == null ? "" : phrase.trim().toLowerCase();
        if (p.isEmpty()) return;
        List<Object> list = new ArrayList<>(settings.getList("voice.wakePhrases"));
        if (!list.contains(p)) list.add(p);
        settings.set("voice.wakePhrases", list);
        settings.save();
    }

    /** Says something, if speaking is available. Returns false with a reason when it is not. */
    public boolean speak(String text) {
        if (text == null || text.isBlank()) return false;
        SpeechEngine speech = speech();
        if (!speech.available()) {
            setState(State.ERROR, speech.reason());
            return false;
        }
        try {
            setState(State.SPEAKING, "");
            speech.speak(text, profile(), I18n.code());
            // the process runs on its own; the state returns to idle once it has finished
            Thread watcher = new Thread(() -> {
                while (speech.speaking()) {
                    try { Thread.sleep(120); } catch (InterruptedException ignored) { return; }
                }
                setState(State.IDLE, "");
            }, "ryxo-voice-watch");
            watcher.setDaemon(true);
            watcher.start();
            return true;
        } catch (Exception e) {
            Log.error("speech failed", e);
            setState(State.ERROR, Log.describe(e));
            return false;
        }
    }

    /** Stops speaking immediately and closes the microphone if it is open. */
    public void stop() {
        speech().stop();
        setState(State.IDLE, "");
    }

    /** State transitions for a caller that drives one listen itself, such as the page's Listen button. */
    public void markListening() { setState(State.LISTENING, ""); }
    public void markProcessing() { setState(State.PROCESSING, ""); }
    public void markIdle() { setState(State.IDLE, ""); }
    public void markError(String reason) { setState(State.ERROR, reason); }

    /** Called with what the user said after a wake phrase was heard. Runs off the UI thread. */
    public void onCommand(java.util.function.Consumer<String> listener) { commandListener = listener; }

    private volatile java.util.function.Consumer<String> commandListener;

    /**
     * Background listening for the wake phrase. Returns false and names the reason when no recogniser is
     * installed, so the page can say so instead of showing a switch that does nothing.
     */
    public boolean startWakeWord() {
        RecognitionEngine r = recognition();
        if (!r.available()) { setState(State.ERROR, r.reason()); return false; }
        if (wakeRunning) return true;
        wakeRunning = true;
        setWakeWordEnabled(true);
        Thread t = new Thread(this::wakeLoop, "ryxo-wake-word");
        t.setDaemon(true);
        t.start();
        return true;
    }

    public void stopWakeWord() {
        wakeRunning = false;
        setWakeWordEnabled(false);
        setState(State.IDLE, "");
    }

    public boolean wakeWordRunning() { return wakeRunning; }

    /** Whether this machine has a recogniser, and therefore whether a wake-word switch belongs on the page. */
    public boolean canWakeWord() { return recognition().available(); }

    private volatile boolean wakeRunning;

    private void wakeLoop() {
        RecognitionEngine r = recognition();
        while (wakeRunning) {
            if (state == State.SPEAKING) { sleep(300); continue; }
            try {
                setState(State.LISTENING, "");
                String heard = r.listenOnce(4);
                if (heard == null || heard.isBlank()) continue;
                String low = heard.toLowerCase(java.util.Locale.ROOT);
                boolean matched = false;
                for (String phrase : wakePhrases()) if (low.contains(phrase)) { matched = true; break; }
                if (!matched) continue;
                setState(State.PROCESSING, "");
                String command = r.listenOnce(6);
                if (command != null && !command.isBlank()) {
                    java.util.function.Consumer<String> l = commandListener;
                    if (l != null) l.accept(command.trim());
                }
                setState(State.IDLE, "");
            } catch (Exception e) {
                setState(State.ERROR, String.valueOf(e.getMessage()));
                sleep(3000);
            }
        }
        setState(State.IDLE, "");
    }

    private static void sleep(long ms) {
        try { Thread.sleep(ms); } catch (InterruptedException ignored) { Thread.currentThread().interrupt(); }
    }

    /** A one-line honest description of what voice can do on this machine. */
    public String describe() {
        SpeechEngine speech = speech();
        RecognitionEngine recognition = recognition();
        StringBuilder b = new StringBuilder();
        b.append(speech.available() ? "Speech: " + speech.mechanism() : "Speech: " + speech.reason());
        // Nothing about the microphone appears until a recogniser is installed: a line describing a control the
        // page does not offer is a promise, and this page keeps only the ones it can hold.
        if (recognition.available()) {
            b.append("  ").append("Microphone: ").append(recognition.mechanism());
        }
        return b.toString();
    }
}

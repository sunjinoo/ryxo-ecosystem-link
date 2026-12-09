package com.dsx.tools;

import com.dsx.integration.AiLink;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * One session against a live AI app: the pair line as sent and answered, one ask, one speak, and one control action,
 * with every reply printed exactly as it came off the wire. Nothing is interpreted here, so a wrong answer shows.
 *
 * Usage: AiAssistantProbe [port] [recordFile]
 */
public final class AiAssistantProbe {

    public static void main(String[] args) throws Exception {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : AiLink.PORT;
        String record = args.length > 1 && !args[1].isBlank()
                ? Files.readString(Path.of(args[1])).trim() : null;

        String pairLine = AiLink.pairRequest("infinity", record, "control", AiLink.nonce());
        System.out.println("PAIR-LINE " + (pairLine.length() > 400 ? pairLine.substring(0, 400) + "...(" + pairLine.length() + " bytes)" : pairLine));
        try (AiLink.Session s = AiLink.Session.open(port, "infinity", record, "pr0be001")) {
            System.out.println("PAIR-ANSWER state=" + s.answer.state + " reason=" + s.answer.reason
                    + " ai=" + s.answer.edition + " control=" + s.answer.control + " voice=" + s.answer.voice
                    + " build=" + s.answer.build);

            System.out.println("ASK-REPLY " + s.ask("what can you do"));
            java.util.Map<String, Object> spoken = s.speak("RYXO is linked");
            String audio = String.valueOf(spoken.getOrDefault("audio_b64", ""));
            System.out.println("SPEAK-REPLY " + spoken.toString().replace(audio, audio.isEmpty() ? "" : "(" + audio.length() + " base64 chars)"));

            AiLink.Answer a = s.control("media-next", "this-player", true, "typed");
            System.out.println("CONTROL-REPLY ok=" + a.ok + " result=" + a.result);
        }
    }
}

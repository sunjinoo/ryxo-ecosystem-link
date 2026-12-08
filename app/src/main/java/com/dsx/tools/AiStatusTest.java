package com.dsx.tools;

import com.dsx.ai.AiStatus;
import com.dsx.ai.llm.EngineManifest;
import com.dsx.core.Settings;

import java.nio.file.Files;
import java.nio.file.Path;

/** Checks that the AI never reports a state without a reason, and that a linked RYXO AI takes precedence. */
public final class AiStatusTest {
    private static int checks;
    private static int failed;

    public static void main(String[] a) throws Exception {
        Path tmp = Files.createTempDirectory("aistatus");
        Path settingsFile = tmp.resolve("settings.json");
        Settings s = new Settings(settingsFile);
        s.load();

        AiStatus.Status none = AiStatus.check(s);
        check("with no link the state is about the local engine", none.source == AiStatus.Source.NONE);
        check("and it always carries a sentence", !none.sentence().isBlank());

        // a link that points at a complete engine
        Path aiDir = Files.createDirectories(tmp.resolve("ryxo-ai/engines/small"));
        for (EngineManifest.Part p : EngineManifest.SMALL.parts) Files.write(aiDir.resolve(p.name), new byte[8]);
        Path descriptor = tmp.resolve("ryxo-ai.json");
        StringBuilder paths = new StringBuilder();
        for (EngineManifest.Part p : EngineManifest.SMALL.parts) {
            if (paths.length() > 0) paths.append(", ");
            paths.append("\"").append(aiDir.resolve(p.name)).append("\"");
        }
        Files.writeString(descriptor, "{\"schema\":1,\"product\":\"RYXO AI\",\"assistant\":\"Lisa\","
                + "\"engine\":{\"id\":\"ai-engine-small\",\"name\":\"Small\",\"paths\":[" + paths + "]},"
                + "\"runtime\":{\"kind\":\"llama.cpp\",\"server\":\"\"},\"filesDir\":\"" + aiDir + "\","
                + "\"complete\":true}");
        s.set("ai.external.descriptor", descriptor.toString());
        AiStatus.Status linked = AiStatus.check(s);
        check("a complete link is used and reported as the source", linked.source == AiStatus.Source.LINKED_AI);
        check("the link is ready", linked.ready());
        check("the sentence names the folder it came from", linked.sentence().contains(aiDir.toString()));

        // a link whose folder is missing one file
        Path partial = Files.createDirectories(tmp.resolve("ryxo-ai/engines/partial"));
        for (EngineManifest.Part p : EngineManifest.LARGE.parts) {
            if (p.name.endsWith("00003-of-00003.gguf")) continue;
            Files.write(partial.resolve(p.name), new byte[4]);
        }
        Path badDescriptor = tmp.resolve("bad.json");
        StringBuilder badPaths = new StringBuilder();
        for (EngineManifest.Part p : EngineManifest.LARGE.parts) {
            if (p.name.endsWith("00003-of-00003.gguf")) badPaths.append("\"").append(partial.resolve(p.name)).append("\",");
        }
        badPaths.append("\"").append(partial.resolve("missing.gguf")).append("\"");
        Files.writeString(badDescriptor, "{\"complete\":true,\"engine\":{\"id\":\"ai-engine-large\",\"paths\":["
                + badPaths + "]},\"runtime\":{}}");
        s.set("ai.external.descriptor", badDescriptor.toString());
        AiStatus.Status bad = AiStatus.check(s);
        check("an incomplete link is not treated as a source", bad.source == AiStatus.Source.NONE);
        check("and it says why rather than falling silent", bad.sentence().contains("does not point at a complete engine"));
        check("a link marked incomplete is refused", AiStatus.readLink(badDescriptor) == null);

        // a link that does not parse at all
        Path junk = tmp.resolve("junk.json");
        Files.writeString(junk, "not json");
        s.set("ai.external.descriptor", junk.toString());
        AiStatus.Status unparsed = AiStatus.check(s);
        check("a link that cannot be read is not used", unparsed.source == AiStatus.Source.NONE);
        check("and it still carries a reason", !unparsed.sentence().isBlank());

        // engine selection
        AiStatus.Status chosen = AiStatus.choose(s, "ai-engine-large");
        check("choosing an engine stores it", "ai-engine-large".equals(s.getString("ai.engine", "")));
        check("choosing returns a state for that engine", chosen.engine != null && chosen.engine.id.equals("ai-engine-large"));
        AiStatus.Status unknown = AiStatus.choose(s, "no-such-engine");
        check("an unknown engine falls back to the current one", unknown.engine != null);

        System.out.println("AiStatusTest: " + checks + " checks, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }

    private static void check(String what, boolean ok) {
        checks++;
        if (!ok) { failed++; System.out.println("FAIL " + what); }
    }
}

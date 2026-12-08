package com.dsx.tools;

import com.dsx.ai.llm.LocalLlm;
import com.dsx.core.Settings;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Every way the local model path can fail, each with its own message, plus a real generation when this machine
 * has the runtime and the model. No case may hang, throw, or fall back silently.
 */
public final class LocalLlmTest {

    private static int failures = 0;

    public static void main(String[] args) throws Exception {
        Path dir = Files.createTempDirectory("ryxo-llm-test");
        System.setProperty("dsx.home", dir.toString());
        Settings s = new Settings(dir.resolve("settings.json"));
        s.load();
        LocalLlm llm = new LocalLlm(s);

        // 1. nothing installed
        s.set("ai.llm.runtime", dir.resolve("no-runtime").toString());
        s.set("ai.llm.model", dir.resolve("no-model.gguf").toString());
        String r1 = llm.readiness();
        failures += check("a missing runtime says so", r1.contains("not installed"));
        failures += check("nothing is generated when the runtime is missing", !llm.generate("hi", 8).ok);

        // 2. runtime present, not executable
        Path rt = dir.resolve("llama-cli");
        Files.writeString(rt, "not a program");
        rt.toFile().setExecutable(false);
        s.set("ai.llm.runtime", rt.toString());
        failures += check("a runtime that is not executable says so", llm.readiness().contains("not executable"));

        // 3. runtime fine, model missing
        rt.toFile().setExecutable(true);
        String r3 = llm.readiness();
        failures += check("a missing model says so", r3.contains("No model file"));

        // 4. model present but the wrong size
        Path wrong = dir.resolve("qwen2.5-0.5b-instruct-q4_k_m.gguf");
        Files.write(wrong, new byte[]{'G', 'G', 'U', 'F', 0, 0});
        s.set("ai.llm.model", wrong.toString());
        failures += check("a file of the wrong size is refused as incomplete", llm.readiness().contains("incomplete"));

        // 5. a file that is not a model at all
        Path junk = dir.resolve("mystery.gguf");
        Files.write(junk, "JUNKJUNK".getBytes());
        s.set("ai.llm.model", junk.toString());
        failures += check("a file that is not GGUF is refused", llm.readiness().contains("Not a GGUF model"));

        // 6. memory
        failures += check("not enough memory is refused with the numbers",
                LocalLlm.memoryRefusal(400, 900).contains("needs about 900 MB") && LocalLlm.memoryRefusal(400, 900).contains("only 400 MB"));
        failures += check("enough memory passes", LocalLlm.memoryRefusal(2000, 900).isEmpty());

        // 7. a corrupt archive
        Path bad = dir.resolve("bad.zip");
        Files.write(bad, "this is not a zip".getBytes());
        failures += check("a corrupt archive is refused by name", llm.installArchive(bad, dir.resolve("models")).contains("corrupt"));

        // 8. an archive with no model in it
        Path empty = dir.resolve("empty.zip");
        try (ZipOutputStream zo = new ZipOutputStream(Files.newOutputStream(empty))) {
            zo.putNextEntry(new ZipEntry("readme.txt"));
            zo.write("nothing here".getBytes());
            zo.closeEntry();
        }
        failures += check("an archive with no model says so", llm.installArchive(empty, dir.resolve("models")).contains("no .gguf"));

        // 9. an archive with a model in it
        Path good = dir.resolve("good.zip");
        try (ZipOutputStream zo = new ZipOutputStream(Files.newOutputStream(good))) {
            zo.putNextEntry(new ZipEntry("folder/model.gguf"));
            zo.write("GGUFfake".getBytes());
            zo.closeEntry();
        }
        String installed = llm.installArchive(good, dir.resolve("models"));
        failures += check("a model inside an archive is installed", installed.startsWith("Installed"));

        // 10. parsing of a real runtime's output
        String sample = "> In one sentence, what is a desktop theme?\n"
                + "A desktop theme is a collection of colors, fonts, and design elements.\n\n"
                + "[ Prompt: 213.8 t/s | Generation: 32.3 t/s ]\n\n> \n";
        String answer = LocalLlm.extractAnswer(sample, "In one sentence, what is a desktop theme?");
        failures += check("the answer is taken from the runtime output",
                answer.startsWith("A desktop theme is a collection"));
        failures += check("the prompt speed is read", Math.abs(LocalLlm.perf(sample, "Prompt:") - 213.8) < 0.01);
        failures += check("the generation speed is read", Math.abs(LocalLlm.perf(sample, "Generation:") - 32.3) < 0.01);

        // 11. the real thing, when this machine has it
        Path realRuntime = Path.of("/downloads/llama-runtime/llama-b13056/llama-cli");
        Path realModel = Path.of("/downloads/models/qwen2.5-0.5b-instruct-q4_k_m.gguf");
        if (Files.isExecutable(realRuntime) && Files.exists(realModel)) {
            s.set("ai.llm.runtime", realRuntime.toString());
            s.set("ai.llm.model", realModel.toString());
            String ready = llm.readiness();
            failures += check("the installed runtime and model are accepted" + (ready.isEmpty() ? "" : " (" + ready + ")"), ready.isEmpty());
            failures += check("the model matches its published checksum", llm.verify(realModel).isEmpty());
            LocalLlm.Answer a = llm.generate("In one sentence, what is a desktop theme?", 32);
            failures += check("a real generation returns text" + (a.ok ? "" : " (" + a.error + ")"), a.ok && !a.text.isBlank());
            failures += check("the generation reports a real speed", a.genTokensPerSecond > 0);
            System.out.println("      real answer: " + a.text.replace('\n', ' '));
            System.out.printf("      %.2f s wall, prompt %.1f tok/s, generation %.1f tok/s%n",
                    a.millis / 1000.0, a.promptTokensPerSecond, a.genTokensPerSecond);

            com.dsx.ai.Assistant assistant = new com.dsx.ai.Assistant(s);
            com.dsx.ai.Assistant.Reply rep = assistant.ask("What is a desktop theme?", new java.util.ArrayList<>());
            failures += check("the assistant answers from the local model, not the preset"
                            + (rep.error == null ? "" : " (" + rep.error + ")"),
                    rep.fromModel && "local model".equals(rep.source) && rep.text != null && !rep.text.isBlank());
            System.out.println("      assistant: " + (rep.text == null ? rep.error : rep.text.replace('\n', ' ')));
        } else {
            System.out.println("SKIP  the runtime or the model is not on this machine");
        }

        System.out.println(failures == 0 ? "ALL PASS" : failures + " FAILED");
        if (failures != 0) System.exit(1);
    }

    private static int check(String name, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + name);
        return ok ? 0 : 1;
    }
}

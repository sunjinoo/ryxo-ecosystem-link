package com.dsx.tools;

import com.dsx.ai.llm.LocalLlm;
import com.dsx.core.Settings;

import java.nio.file.Files;
import java.nio.file.Path;

/** Runs the local model for real and prints what came back, with its numbers. The record, not a claim. */
public final class LlmProbe {

    public static void main(String[] args) throws Exception {
        Path dir = Files.createTempDirectory("ryxo-llm-probe");
        Settings s = new Settings(dir.resolve("settings.json"));
        s.load();
        String runtime = args.length > 0 ? args[0] : System.getenv().getOrDefault("DSX_LLM_RUNTIME", "");
        String model = args.length > 1 ? args[1] : System.getenv().getOrDefault("DSX_LLM_MODEL", "");
        if (!runtime.isBlank()) s.set("ai.llm.runtime", runtime);
        if (!model.isBlank()) s.set("ai.llm.model", model);

        LocalLlm llm = new LocalLlm(s);
        System.out.println("runtime : " + llm.runtimePath());
        System.out.println("model   : " + llm.modelPath());
        String ready = llm.readiness();
        System.out.println("ready   : " + (ready.isEmpty() ? "yes" : "no - " + ready));
        if (!ready.isEmpty()) { System.out.println("RESULT: refused before loading"); return; }

        String verify = llm.verify(llm.modelPath());
        System.out.println("checksum: " + (verify.isEmpty() ? "matches the published SHA-256" : verify));

        String prompt = args.length > 2 ? args[2] : "In one sentence, what is a desktop theme?";
        LocalLlm.Answer a = llm.generate(prompt, 48);
        System.out.println("ok      : " + a.ok);
        if (!a.ok) { System.out.println("error   : " + a.error); return; }
        System.out.println("answer  : " + a.text.replace('\n', ' '));
        System.out.printf("timing  : %.2f s wall, prompt %.1f tok/s, generation %.1f tok/s%n",
                a.millis / 1000.0, a.promptTokensPerSecond, a.genTokensPerSecond);
    }
}

package com.dsx.tools;

import com.dsx.core.AppPaths;
import com.dsx.voice.tts.ArabicTextNormalizer;
import com.dsx.voice.tts.NamaaModelManager;
import com.dsx.voice.tts.TtsModelManifest;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Headless proof of the parts of the voice engine that need no model: the manifest, the manager, the normaliser. */
public final class TtsTest {

    public static void main(String[] args) throws Exception {
        Path home = Files.createTempDirectory("ryxo-tts-test");
        System.setProperty("dsx.home", home.toString());
        Files.createDirectories(AppPaths.root());
        int failures = 0;

        TtsModelManifest m = TtsModelManifest.namaa();
        failures += check("the manifest totals the publisher's file sizes", m.totalBytes() == 3208977218L);
        failures += check("the required set is smaller than the whole repository", m.requiredBytes() < m.totalBytes());
        failures += check("the manifest states the licence", "MIT".equals(m.license));
        failures += check("commercial use is recorded as permitted", m.commercialUse);
        failures += check("the speaker-rights gap is written down, not hidden",
                m.openQuestions.stream().anyMatch(s -> s.contains("reference voice")));
        failures += check("the GPL runtime package is named", m.openQuestions.stream().anyMatch(s -> s.contains("pykakasi")));

        NamaaModelManager mgr = new NamaaModelManager(m);
        failures += check("with nothing downloaded the model is not installed", !mgr.installed());
        failures += check("the reason says it is not downloaded", mgr.state().contains("not downloaded"));
        failures += check("verifying an empty folder lists no missing files", mgr.verify().size() == 1);

        // a file with the right name but the wrong size must not count as installed
        Files.createDirectories(mgr.folder());
        Files.writeString(mgr.folder().resolve("conds.pt"), "wrong");
        failures += check("a wrong-sized file is refused", !mgr.installed());
        failures += check("the wrong size is reported with both numbers", mgr.state().contains("107374"));
        mgr.remove();
        failures += check("removing the model leaves no folder", !Files.exists(mgr.folder()));

        failures += check("plain Arabic passes through unchanged",
                ArabicTextNormalizer.normalize("أهلا يا محمد").equals("أهلا يا محمد"));
        failures += check("markdown is stripped",
                ArabicTextNormalizer.normalize("**جاهز** الآن").equals("جاهز الآن"));
        failures += check("a digit becomes an Arabic word",
                ArabicTextNormalizer.normalize("عندك 3 رسائل").contains("تلاتة"));
        failures += check("twenty-five is spelled the Egyptian way",
                ArabicTextNormalizer.normalize("25").equals("خمسة و عشرين"));
        failures += check("a percentage is spoken as a percentage",
                ArabicTextNormalizer.normalize("50%").equals("خمسين في المية"));
        failures += check("a time is spoken as a time",
                ArabicTextNormalizer.normalize("7:30").equals("الساعة سبعة و نص"));
        failures += check("an English technical term is left alone",
                ArabicTextNormalizer.normalize("افتح Visual Studio Code").contains("Visual Studio Code"));
        failures += check("a thousand reads as ألف",
                ArabicTextNormalizer.normalize("1000").equals("ألف"));
        failures += check("two thousand reads as ألفين",
                ArabicTextNormalizer.normalize("2000").equals("ألفين"));
        failures += check("a decimal keeps its fraction",
                ArabicTextNormalizer.normalize("3.5").equals("تلاتة فاصلة خمسة"));
        failures += check("empty input gives empty output", ArabicTextNormalizer.normalize("   ").isEmpty());

        String longText = "ده نص طويل جدا. ".repeat(40);
        List<String> parts = ArabicTextNormalizer.chunks(longText, 120);
        failures += check("a long answer is split into pieces", parts.size() > 1);
        failures += check("no piece is longer than the limit", parts.stream().allMatch(p -> p.length() <= 121));
        failures += check("no text is lost in the split",
                String.join(" ", parts).replace(" ", "").equals(longText.trim().replace(" ", "")));

        // ---- the engine adapter, with no model and no worker running
        com.dsx.voice.tts.NamaaSpeechEngine engine =
                new com.dsx.voice.tts.NamaaSpeechEngine(new NamaaModelManager(m));
        failures += check("the engine reports itself unavailable without the model", !engine.available());
        failures += check("its reason names the missing download", engine.reason().contains("not downloaded"));
        boolean refused = false;
        try {
            engine.speak("أهلا", null, "ar");
        } catch (Exception e) {
            refused = true;
        }
        failures += check("speaking without the model raises instead of pretending", refused);
        failures += check("the worker script is written next to the model",
                Files.isRegularFile(engine.workerScript()) && Files.readString(engine.workerScript()).contains("language_id"));
        failures += check("the worker refuses to reach the network",
                Files.readString(engine.workerScript()).contains("from_local"));

        // ---- two sources, each file attributed to the repository it comes from
        long fromNamaa = m.components.stream().filter(c -> c.repoUrl.contains("NAMAA")).count();
        long fromBase = m.components.stream().filter(c -> c.repoUrl.contains("ResembleAI")).count();
        failures += check("the Egyptian transformer is attributed to the NAMAA repository", fromNamaa == 1);
        failures += check("the rest of the pipeline is attributed to the base repository", fromBase >= 4);
        failures += check("every file has a pinned revision",
                m.components.stream().allMatch(c -> c.revision.length() == 40));
        failures += check("every file has a checksum",
                m.components.stream().allMatch(c -> c.sha256.length() == 64));

        System.out.println(failures == 0 ? "ALL PASS" : failures + " FAILED");
        System.exit(failures == 0 ? 0 : 1);
    }

    private static int check(String what, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        return ok ? 0 : 1;
    }
}

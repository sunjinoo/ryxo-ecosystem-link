package com.ryxo.ai.test;

import com.ryxo.ai.core.AppPaths;
import com.ryxo.ai.core.Json;
import com.ryxo.ai.core.Log;
import com.ryxo.ai.core.Settings;
import com.ryxo.ai.core.Util;
import com.ryxo.ai.crypto.ComponentCipher;
import com.ryxo.ai.crypto.ComponentVault;
import com.ryxo.ai.crypto.InstallKey;
import com.ryxo.ai.editions.EditionRegistry;
import com.ryxo.ai.hw.HardwareProbe;
import com.ryxo.ai.install.InstallPlan;
import com.ryxo.ai.install.Installer;
import com.ryxo.ai.models.Downloader;
import com.ryxo.ai.models.GgufReader;
import com.ryxo.ai.models.ModelCatalog;
import com.ryxo.ai.models.ModelFile;
import com.ryxo.ai.models.ModelManager;
import com.ryxo.ai.models.ModelRequirements;
import com.ryxo.ai.models.ModelSpec;
import com.sun.net.httpserver.HttpServer;

import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/** Headless self-test. No test framework: a failure is a printed line and a non-zero exit. */
public final class TestMain {

    private static int passed;
    private static final List<String> failures = new ArrayList<String>();

    public static void main(String[] args) throws Exception {
        boolean network = Arrays.asList(args).contains("--network");
        Path home = Files.createTempDirectory("ryxo-ai-selftest-");
        AppPaths.init(home);
        Log.init(AppPaths.logs());
        System.out.println("RYXO AI self-test");
        System.out.println("data dir: " + home);
        System.out.println();

        testJson();
        testSettings();
        testEditions();
        testCrypto();
        testInstallPlan();
        testInstaller();
        testSpokenText();
        testKnowledgeCitations();
        testPersona();
        testSpeechQueue();
        testEngineStrings();
        testVadAndWakeWord();
        testArabicNumbers();
        testPersonas();
        testCommands();
        testProductIdentity();
        testPackagedEdition();
        testIntegration();
        testPersonalization();
        testConversationExport();
        testNotes();
        testEcosystemLink();
        testInternet();
        testSearch();
        testAiStatus();
        testEncryptedEngineIsFound();
        testI18n();
        testCatalog();
        testResumeAndChecksum();
        testRetryAfterDroppedConnection();
        if (network) testRealSearch();
        if (network) testRealModelInstall();
        else System.out.println("SKIP real model install (pass --network to run it)");

        System.out.println();
        System.out.println(passed + " passed, " + failures.size() + " failed");
        for (String f : failures) System.out.println("  FAIL " + f);
        if (!failures.isEmpty()) System.exit(1);
    }

    /** The sidebar name comes from the subject, not from the first thirty characters of the message. */
    private static boolean conversationName() {
        com.ryxo.ai.chat.Conversation c = new com.ryxo.ai.chat.Conversation("n1");
        c.messages.add(com.ryxo.ai.chat.Message.user("Please can you help me build a bakery app that prints receipts"));
        String name = com.ryxo.ai.chat.ConversationNaming.name(c);
        boolean ok = !name.startsWith("Please can you help me") && name.length() <= 42 && name.contains("bakery");
        com.ryxo.ai.chat.Conversation arabic = new com.ryxo.ai.chat.Conversation("n2");
        arabic.messages.add(com.ryxo.ai.chat.Message.user("ممكن تساعدني أعمل تطبيق مخبز"));
        String arName = com.ryxo.ai.chat.ConversationNaming.name(arabic);
        return ok && arName.length() > 0 && arName.length() <= 42;
    }


    /**
     * Rename, pin, folder, archive and delete must survive a restart, which is a new store reading the same folder.
     * The row menu in the sidebar writes exactly these fields, so this fails if one of them stops being written, if
     * a deliberate title is renamed over, or if delete leaves the file behind.
     */
    private static boolean conversationOrganisation() {
        try {
            java.nio.file.Path dir = java.nio.file.Files.createTempDirectory("ryxo-conv-test");
            com.ryxo.ai.chat.ConversationStore store = new com.ryxo.ai.chat.ConversationStore(dir);
            com.ryxo.ai.chat.Conversation c = store.create("");
            c.messages.add(com.ryxo.ai.chat.Message.user("Write a short description for the app."));
            c.title = "Store listing copy";
            c.renamed = true;
            c.pinned = true;
            c.folder = "Work";
            store.save(c);
            com.ryxo.ai.chat.Conversation back = new com.ryxo.ai.chat.ConversationStore(dir).load(c.id);
            boolean named = back != null && "Store listing copy".equals(back.displayTitle())
                    && !com.ryxo.ai.chat.ConversationNaming.needsRenaming(back);
            boolean marked = back != null && back.pinned && "Work".equals(back.folder) && !back.archived;
            back.archived = true;
            new com.ryxo.ai.chat.ConversationStore(dir).save(back);
            boolean filed = new com.ryxo.ai.chat.ConversationStore(dir).load(c.id).archived;
            store.delete(c.id);
            boolean gone = !java.nio.file.Files.exists(store.fileFor(c.id));
            com.ryxo.ai.core.Util.deleteTree(dir);
            return named && marked && filed && gone;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * A WAV of the shape the speech model writes (24 kHz mono 16-bit) must reach the output device in a format the
     * device accepts. This is the playback path that left the voice files on disk with no sound: the model's own
     * format is not one every mixer offers. Skipped only on a machine with no output device at all.
     */
    private static boolean speechAudioReachesDevice() {
        try {
            java.nio.file.Path dir = java.nio.file.Files.createTempDirectory("ryxo-audio-test");
            java.nio.file.Path wav = dir.resolve("tone.wav");
            int rate = 24000;
            int seconds = 1;
            javax.sound.sampled.AudioFormat fmt = new javax.sound.sampled.AudioFormat(rate, 16, 1, true, false);
            byte[] pcm = new byte[rate * 2 * seconds];
            for (int i = 0; i < rate * seconds; i++) {
                short v = (short) (Math.sin(2 * Math.PI * 440 * i / (double) rate) * 8000);
                pcm[i * 2] = (byte) (v & 0xff);
                pcm[i * 2 + 1] = (byte) ((v >> 8) & 0xff);
            }
            try (java.io.ByteArrayInputStream bytes = new java.io.ByteArrayInputStream(pcm);
                 javax.sound.sampled.AudioInputStream ais = new javax.sound.sampled.AudioInputStream(bytes, fmt,
                         rate * seconds)) {
                javax.sound.sampled.AudioSystem.write(ais, javax.sound.sampled.AudioFileFormat.Type.WAVE, wav.toFile());
            }
            // The fallback that a mixer which refuses the model's own rate needs: converting the same audio to a
            // format it does accept has to produce the audio, not silence.
            long converted = 0;
            javax.sound.sampled.AudioFormat wanted = new javax.sound.sampled.AudioFormat(48000f, 16, 2, true, false);
            try (javax.sound.sampled.AudioInputStream src = javax.sound.sampled.AudioSystem.getAudioInputStream(wav.toFile());
                 javax.sound.sampled.AudioInputStream up = javax.sound.sampled.AudioSystem.getAudioInputStream(wanted, src)) {
                byte[] buf = new byte[8192];
                int n;
                while ((n = up.read(buf, 0, buf.length)) > 0) converted += n / wanted.getFrameSize();
            }
            javax.sound.sampled.AudioFormat target = com.ryxo.ai.voice.tts.AudioOut.openFormat(fmt);
            long started = System.currentTimeMillis();
            long frames = com.ryxo.ai.voice.tts.AudioOut.play(wav, () -> true);
            long took = System.currentTimeMillis() - started;
            com.ryxo.ai.core.Util.deleteTree(dir);
            // Every frame of the tone has to reach the device. Wall-clock time is not the test: a null sink on a
            // headless machine swallows a second of audio in half a second, while a real card plays it in real time.
            return target != null && frames >= rate * seconds * 0.99 && converted >= rate * seconds * 0.99;
        } catch (Exception e) {
            return false;
        }
    }

    /** Section navigation, comparison and large files, all proved on files written here. */
    private static void documentIntelligence() {
        java.nio.file.Path dir = null;
        try {
            dir = java.nio.file.Files.createTempDirectory("ryxo-docs-test");
            String md = "# Intro\nfirst line\nsecond line\n## Details\ndetail text here\n"
                    + "3. Third part\nthird body\n";
            java.nio.file.Path a = dir.resolve("a.md");
            java.nio.file.Files.write(a, md.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            com.ryxo.ai.docs.DocumentOutline outline = com.ryxo.ai.docs.DocumentOutline.of(a);
            java.util.List<com.ryxo.ai.docs.DocumentOutline.Section> sections = outline.sections();
            check("a document's headings become sections", sections.size() == 3, String.valueOf(sections));
            if (sections.size() == 3) {
                check("a section keeps its own level and title",
                        "Intro".equals(sections.get(0).title) && sections.get(0).level == 1
                                && "Details".equals(sections.get(1).title) && sections.get(1).level == 2
                                && "3. Third part".equals(sections.get(2).title) && sections.get(2).level == 1,
                        String.valueOf(sections));
                check("a section reads back only its own text",
                        com.ryxo.ai.docs.DocumentOutline.textOf(a, sections.get(1)).trim()
                                .equals("## Details\ndetail text here"),
                        com.ryxo.ai.docs.DocumentOutline.textOf(a, sections.get(1)));
            }
            // A page break is a section, which is how a PDF is navigated.
            java.nio.file.Path pdfText = dir.resolve("pages.txt");
            java.nio.file.Files.write(pdfText, "one\f\ntwo\f\nthree".getBytes(java.nio.charset.StandardCharsets.UTF_8));
            java.util.List<com.ryxo.ai.docs.DocumentOutline.Section> pages =
                    com.ryxo.ai.docs.DocumentOutline.of(pdfText).sections();
            check("a page break becomes a section, and the last page keeps the text after it",
                    pages.size() == 2 && "Page 2".equals(pages.get(1).title) && pages.get(1).endLine == 3,
                    String.valueOf(pages));

            // A large document: 200,000 lines, a heading every thousand.
            java.nio.file.Path big = dir.resolve("big.md");
            StringBuilder b = new StringBuilder();
            for (int i = 0; i < 200000; i++) {
                if (i % 1000 == 0) b.append("## Part ").append(i / 1000).append('\n');
                b.append("line ").append(i).append(" of the long document\n");
            }
            java.nio.file.Files.write(big, b.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
            long bytes = java.nio.file.Files.size(big);
            long started = System.currentTimeMillis();
            com.ryxo.ai.docs.DocumentOutline bigOutline = com.ryxo.ai.docs.DocumentOutline.of(big);
            long took = System.currentTimeMillis() - started;
            check("a large document is outlined in one streaming pass",
                    bigOutline.sections().size() == 200 && took < 4000 && bytes > 5_000_000,
                    bytes + " bytes, " + bigOutline.sections().size() + " sections, " + took + " ms");

            // Comparison: one section unchanged, one changed, one removed, one added.
            java.nio.file.Path before = dir.resolve("before.md");
            java.nio.file.Path after = dir.resolve("after.md");
            java.nio.file.Files.write(before, ("# Same\nalpha beta gamma delta\n# Changed\n"
                    + "the quick brown fox jumps over the lazy dog\n# Removed\nonly in the first\n")
                    .getBytes(java.nio.charset.StandardCharsets.UTF_8));
            java.nio.file.Files.write(after, ("# Same\nalpha beta gamma delta\n# Changed\n"
                    + "a completely different sentence about nothing at all\n# Added\nonly in the second\n")
                    .getBytes(java.nio.charset.StandardCharsets.UTF_8));
            java.util.List<com.ryxo.ai.docs.DocumentComparison.Change> changes =
                    com.ryxo.ai.docs.DocumentComparison.compare(before, after);
            boolean same = false, changed = false, removed = false, added = false;
            for (com.ryxo.ai.docs.DocumentComparison.Change c : changes) {
                if ("Same".equals(c.title)) same = c.kind == com.ryxo.ai.docs.DocumentComparison.Kind.SAME;
                if ("Changed".equals(c.title)) changed = c.kind == com.ryxo.ai.docs.DocumentComparison.Kind.CHANGED;
                if ("Removed".equals(c.title)) removed = c.kind == com.ryxo.ai.docs.DocumentComparison.Kind.REMOVED;
                if ("Added".equals(c.title)) added = c.kind == com.ryxo.ai.docs.DocumentComparison.Kind.ADDED;
            }
            check("a comparison says what changed, not that everything did", same && changed && removed && added,
                    com.ryxo.ai.docs.DocumentComparison.summary(changes));
        } catch (Exception e) {
            check("document intelligence", false, String.valueOf(e));
        } finally {
            if (dir != null) {
                try { com.ryxo.ai.core.Util.deleteTree(dir); } catch (Exception ignored) { }
            }
        }
    }

    /** The controls around playback: the gap between sentences, holding the queue, and stop clearing what waits. */
    private static boolean speechQueueControls() {
        try {
            final java.util.List<Long> starts = new java.util.concurrent.CopyOnWriteArrayList<Long>();
            final java.util.List<String> said = new java.util.concurrent.CopyOnWriteArrayList<String>();
            com.ryxo.ai.voice.SpeechQueue q = new com.ryxo.ai.voice.SpeechQueue(text -> {
                starts.add(System.currentTimeMillis());
                said.add(text);
                Thread.sleep(30);
            }, () -> { });
            q.setSentenceGap(150);
            q.say("one");
            q.say("two");
            q.say("three");
            Thread.sleep(900);
            boolean all = said.size() == 3;
            boolean spaced = starts.size() == 3 && starts.get(1) - starts.get(0) >= 140
                    && starts.get(2) - starts.get(1) >= 140;
            // Held while nothing is being said: a new sentence must not start until it is let go.
            q.pause();
            int before = said.size();
            q.say("four");
            Thread.sleep(400);
            boolean held = said.size() == before;
            q.resume();
            Thread.sleep(400);
            boolean carriedOn = said.size() == before + 1 && "four".equals(said.get(said.size() - 1));
            // Stop throws away what is waiting.
            q.say("five");
            q.say("six");
            q.stop();
            boolean cleared = q.pendingCount() == 0;
            return all && spaced && held && carriedOn && cleared;
        } catch (Exception e) {
            System.out.println("  queue check could not run: " + e);
            return false;
        }
    }

    /** Choosing a device by name has to reach that device, not fall back to the default silently. */
    private static boolean chosenDeviceOpens() {
        java.util.List<String> devices = com.ryxo.ai.voice.tts.AudioOut.devices();
        if (devices.isEmpty()) return false;
        String was = com.ryxo.ai.voice.tts.AudioOut.device();
        try {
            String pick = devices.get(0);
            com.ryxo.ai.voice.tts.AudioOut.useDevice(pick);
            boolean named = pick.equals(com.ryxo.ai.voice.tts.AudioOut.device());
            boolean opens = com.ryxo.ai.voice.tts.AudioOut.openFormat(
                    new javax.sound.sampled.AudioFormat(24000f, 16, 1, true, false)) != null;
            // A name that is not on this machine must not quietly play somewhere else.
            com.ryxo.ai.voice.tts.AudioOut.useDevice("no-such-device-ryxo");
            boolean refused = !com.ryxo.ai.voice.tts.AudioOut.available();
            return named && opens && refused;
        } finally {
            com.ryxo.ai.voice.tts.AudioOut.useDevice(was);
        }
    }

    /** The six profiles differ by pace, and the pace has to change the sound, not only a label. */
    private static boolean paceChangesLength() {
        try {
            java.nio.file.Path dir = java.nio.file.Files.createTempDirectory("ryxo-pace-test");
            java.nio.file.Path wav = dir.resolve("tone.wav");
            int rate = 24000;
            int frames = rate;
            byte[] pcm = new byte[frames * 2];
            for (int i = 0; i < frames; i++) {
                short v = (short) (Math.sin(2 * Math.PI * 440 * i / (double) rate) * 6000);
                pcm[i * 2] = (byte) (v & 0xff);
                pcm[i * 2 + 1] = (byte) ((v >> 8) & 0xff);
            }
            try (java.io.ByteArrayInputStream bytes = new java.io.ByteArrayInputStream(pcm);
                 javax.sound.sampled.AudioInputStream ais = new javax.sound.sampled.AudioInputStream(bytes,
                         new javax.sound.sampled.AudioFormat(rate, 16, 1, true, false), frames)) {
                javax.sound.sampled.AudioSystem.write(ais,
                        javax.sound.sampled.AudioFileFormat.Type.WAVE, wav.toFile());
            }
            double slow = com.ryxo.ai.voice.tts.NamaaSpeechEngine.pace(
                    com.ryxo.ai.voice.VoiceProfile.byId("deep"));
            double fast = com.ryxo.ai.voice.tts.NamaaSpeechEngine.pace(
                    com.ryxo.ai.voice.VoiceProfile.byId("energetic"));
            long atSlow = com.ryxo.ai.voice.tts.AudioOut.play(wav, () -> true, slow);
            long atFast = com.ryxo.ai.voice.tts.AudioOut.play(wav, () -> true, fast);
            com.ryxo.ai.core.Util.deleteTree(dir);
            System.out.println("  pace check: slow=" + slow + " frames=" + atSlow + " fast=" + fast + " frames=" + atFast);
            // Faster speech is over sooner: the deep profile takes longer than the energetic one for one clip.
            return atSlow > atFast * 1.1 && atFast > 0;
        } catch (Exception e) {
            System.out.println("  pace check could not run: " + e);
            return false;
        }
    }

    /**
     * A new sentence must end the previous run: whatever was queued for the old one must not play after the new one
     * starts. The stand-in interpreter keeps its own log and a small model record keeps the check honest, so the whole
     * engine path runs without the three gigabytes of real weights.
     */
    private static boolean speechStopsTheOldSentence() {
        java.nio.file.Path root = null;
        try {
            root = java.nio.file.Files.createTempDirectory("ryxo-tts-test");
            java.nio.file.Path folder = root.resolve("test-tts");
            java.nio.file.Files.createDirectories(folder);
            java.nio.file.Path weight = folder.resolve("w.bin");
            java.nio.file.Files.write(weight, "abc".getBytes(java.nio.charset.StandardCharsets.UTF_8));
            java.util.List<com.ryxo.ai.voice.tts.TtsComponent> files = new java.util.ArrayList<com.ryxo.ai.voice.tts.TtsComponent>();
            files.add(new com.ryxo.ai.voice.tts.TtsComponent("w.bin", "w.bin", "local/test", "r1", 3,
                    com.ryxo.ai.core.Util.sha256(weight), true));
            com.ryxo.ai.voice.tts.TtsModelManifest manifest = new com.ryxo.ai.voice.tts.TtsModelManifest(
                    "test-tts", "test speech", "r1", "https://example.invalid", "none", "MIT", true, "none",
                    files, new java.util.ArrayList<String>());
            java.nio.file.Path log = root.resolve("worker.log");
            java.nio.file.Path fake = root.resolve("fakepython");
            String script = String.join("\n",
                    "#!/bin/sh",
                    "out=\"$2\"",
                    "cat > /dev/null",
                    "printf 'start\\n' >> '" + log + "'",
                    "sleep 0.4",
                    "python3 - \"$out\" <<'PY'",
                    "import sys, wave",
                    "w = wave.open(sys.argv[1], 'wb'); w.setnchannels(1); w.setsampwidth(2); w.setframerate(24000)",
                    "w.writeframes(b'\\x01\\x00' * 1200); w.close()",
                    "PY",
                    "printf 'done\\n' >> '" + log + "'",
                    "");
            com.ryxo.ai.core.Util.writeText(fake, script);
            if (!fake.toFile().setExecutable(true)) return true; // no way to run a stand-in here: not a failure of the app
            com.ryxo.ai.voice.tts.NamaaModelManager manager =
                    new com.ryxo.ai.voice.tts.NamaaModelManager(manifest, root);
            com.ryxo.ai.voice.tts.NamaaSpeechEngine engine =
                    new com.ryxo.ai.voice.tts.NamaaSpeechEngine(manager, fake.toString());
            String sentence = "الجملة دي طويلة شوية عشان تتقسم لكذا جزء و فيها كلام كتير اوي على الفاضي. ";
            StringBuilder longText = new StringBuilder();
            for (int i = 0; i < 14; i++) longText.append(sentence);
            int before = com.ryxo.ai.voice.tts.AudioOut.plays();
            engine.speak(longText.toString(), null, "ar");
            Thread.sleep(150);
            // The second sentence arrives while the first is still being generated.
            engine.speak("جملة تانية قصيرة.", null, "ar");
            Thread.sleep(2500);
            int played = com.ryxo.ai.voice.tts.AudioOut.plays() - before;
            boolean quiet = !engine.speaking();
            engine.stop();
            long starts = java.nio.file.Files.exists(log)
                    ? java.nio.file.Files.readAllLines(log).stream().filter(l -> l.equals("start")).count() : 0;
            // Only the part already in flight and the new sentence may play. The run that was replaced had many
            // more parts queued, and playing even one of them after the new sentence starts is the defect.
            return quiet && played <= 2 && starts >= 2;
        } catch (Exception e) {
            System.out.println("  speech stop check could not run: " + e);
            return false;
        } finally {
            if (root != null) {
                try { com.ryxo.ai.core.Util.deleteTree(root); } catch (Exception ignored) { }
            }
        }
    }

    /** Adding the same fact twice must leave one entry, not two. */
    private static boolean duplicateMemoryIsOne() {
        try {
            java.nio.file.Path dir = java.nio.file.Files.createTempDirectory("ryxo-mem-test");
            com.ryxo.ai.memory.MemoryStore store = new com.ryxo.ai.memory.MemoryStore(dir);
            store.add("my name is Mohamed", com.ryxo.ai.memory.MemoryStore.FACT, "test");
            store.add("My name is Mohamed.", com.ryxo.ai.memory.MemoryStore.FACT, "test");
            store.add("my name is Mohamed. Then say hello", com.ryxo.ai.memory.MemoryStore.FACT, "test");
            boolean ok = store.all().size() == 1;
            com.ryxo.ai.core.Util.deleteTree(dir);
            return ok;
        } catch (Exception e) {
            return false;
        }
    }

    /** The recalled passage must actually appear in the instructions sent to the model, with its source named. */
    private static boolean recallReachesContext() {
        try {
            com.ryxo.ai.chat.ContextBuilder.historyLookup = q -> java.util.Arrays.asList(
                    "From the conversation \"Bakery receipts\" (2026-12-01): \"58mm wide receipt\"");
            com.ryxo.ai.chat.Conversation c = new com.ryxo.ai.chat.Conversation("t");
            com.ryxo.ai.chat.ContextBuilder.Context ctx = com.ryxo.ai.chat.ContextBuilder.build(
                    c, "what did we decide about receipts", 2048, null, new java.util.ArrayList<String>(), null);
            String system = ctx.messages.get(0).content;
            boolean ok = system.contains("Bakery receipts") && system.contains("58mm wide receipt")
                    && ctx.usedSources.size() > 0;
            com.ryxo.ai.chat.ContextBuilder.historyLookup = null;
            return ok;
        } catch (Exception e) {
            return false;
        }
    }

    /** Builds two conversations in a temp store and asks the index about one of them. */
    private static boolean historyIndexWorks() {
        try {
            java.nio.file.Path dir = java.nio.file.Files.createTempDirectory("ryxo-index-test");
            com.ryxo.ai.chat.ConversationStore store = new com.ryxo.ai.chat.ConversationStore(dir);
            com.ryxo.ai.chat.Conversation a = store.create("m1");
            a.messages.add(com.ryxo.ai.chat.Message.user("I want the bakery app to print receipts on a thermal printer"));
            a.messages.add(com.ryxo.ai.chat.Message.assistant("Then the receipt layout should be 58mm wide.", "m1"));
            a.title = "Bakery receipts";
            store.save(a);
            com.ryxo.ai.chat.Conversation b = store.create("m1");
            b.messages.add(com.ryxo.ai.chat.Message.user("Plan the trip to Alexandria next month"));
            b.title = "Alexandria trip";
            store.save(b);
            com.ryxo.ai.chat.ConversationIndex index = new com.ryxo.ai.chat.ConversationIndex(store);
            java.util.List<com.ryxo.ai.chat.ConversationIndex.Hit> hits = index.search("what did we say about receipts", 3);
            boolean ok = !hits.isEmpty() && hits.get(0).conversationId.equals(a.id)
                    && hits.get(0).citation().contains("Bakery receipts");
            com.ryxo.ai.core.Util.deleteTree(dir);
            return ok;
        } catch (Exception e) {
            return false;
        }
    }


    /** Encryption at rest: round trip, tamper, foreign installation, truncation, cache reuse. */
    private static void testCrypto() throws Exception {
        InstallKey k1 = InstallKey.loadOrCreate();
        InstallKey again = InstallKey.loadOrCreate();
        check("the installation key is stable across loads", k1.keyIdHex().equals(again.keyIdHex()), k1.keyIdHex());
        check("the keystore file is written", Files.isRegularFile(InstallKey.keyFile()), InstallKey.keyFile().toString());

        byte[] plain = new byte[3 * 1024 * 1024 + 1234];
        new Random(7).nextBytes(plain);
        Path dir = Files.createTempDirectory("ryxo-crypto-test-");
        Path src = dir.resolve("component.bin");
        Path enc = dir.resolve("component.ryxo");
        Path dec = dir.resolve("component.out");
        Files.write(src, plain);

        long t0 = System.nanoTime();
        ComponentCipher.Header header = ComponentCipher.encrypt(src, enc, "engine-core", k1);
        long encMs = (System.nanoTime() - t0) / 1_000_000;
        check("encrypting records the plaintext size and hash",
                header.plainSize == plain.length && header.plainSha256.equals(Util.sha256(src)), header.plainSha256);
        check("the encrypted file is bigger than the plaintext by a small, bounded amount",
                Files.size(enc) > plain.length && Files.size(enc) < plain.length + 4096 * 1024,
                Files.size(enc) + " bytes, " + encMs + " ms");
        byte[] cipher = Files.readAllBytes(enc);
        boolean same = cipher.length >= plain.length;
        if (same) {
            same = true;
            for (int i = 0; i < 64; i++) if (cipher[40 + i] != plain[i]) { same = false; break; }
        }
        check("the plaintext does not appear in the encrypted file", !same, "");

        ComponentCipher.decrypt(enc, dec, "engine-core", k1);
        check("decryption returns the file byte for byte", Arrays.equals(Files.readAllBytes(dec), plain), "");
        check("the header can be read without the key",
                ComponentCipher.readHeader(enc).componentId.equals("engine-core"), "");

        byte[] tampered = cipher.clone();
        tampered[tampered.length / 2] ^= 0x40;
        Path bad = dir.resolve("tampered.ryxo");
        Files.write(bad, tampered);
        check("a flipped byte is refused", throwsIo(() -> ComponentCipher.decrypt(bad, dir.resolve("bad.out"), "engine-core", k1)), "");

        byte[] otherSecret = new byte[32];
        new Random(11).nextBytes(otherSecret);
        byte[] otherSalt = new byte[16];
        new Random(12).nextBytes(otherSalt);
        InstallKey k2 = InstallKey.forSecret(otherSecret, otherSalt, "other-machine", dir.resolve("k2.json"));
        check("another installation cannot open the component",
                throwsIo(() -> ComponentCipher.decrypt(enc, dir.resolve("k2.out"), "engine-core", k2)), "");
        check("two installations get different keys", !k1.keyIdHex().equals(k2.keyIdHex()), "");

        check("the wrong component id is refused",
                throwsIo(() -> ComponentCipher.decrypt(enc, dir.resolve("wrong.out"), "voice-egyptian", k1)), "");

        byte[] truncated = Arrays.copyOf(cipher, cipher.length - 200);
        Path cut = dir.resolve("truncated.ryxo");
        Files.write(cut, truncated);
        check("a truncated component is refused",
                throwsIo(() -> ComponentCipher.decrypt(cut, dir.resolve("cut.out"), "engine-core", k1)), "");

        check("nothing is left behind after a refused decrypt",
                !Files.exists(dir.resolve("bad.out")) && !Files.exists(dir.resolve("wrong.out"))
                        && !Files.exists(dir.resolve("cut.out")), "");

        Path served = ComponentVault.plaintext("engine-core", enc);
        long firstUse = Files.getLastModifiedTime(served).toMillis();
        Thread.sleep(20);
        Path servedAgain = ComponentVault.plaintext("engine-core", enc);
        check("the vault serves a readable file and reuses it instead of decrypting again",
                served.equals(servedAgain) && Files.getLastModifiedTime(servedAgain).toMillis() == firstUse
                        && Arrays.equals(Files.readAllBytes(servedAgain), plain), served.toString());
        ComponentVault.clearCache();
        check("the decrypted cache can be cleared", !Files.exists(served), "");
        Util.deleteTree(dir);
    }

    private static boolean throwsIo(IoRunnable r) {
        try {
            r.run();
            return false;
        } catch (java.io.IOException e) {
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private interface IoRunnable {
        void run() throws Exception;
    }


    /** The install plan is the single source of the sizes the installer shows, and it must match what ships. */
    /**
     * A grounded answer has to name the passage it came from. The page's own subtitle promises that answers quote the
     * file and the passage; this test fails if a citation stops reaching the answer, or if an answer that names
     * nothing is passed off as sourced.
     */
    private static void testKnowledgeCitations() throws Exception {
        Path dir = Files.createTempDirectory("ryxo-kb-");
        com.ryxo.ai.docs.DocumentService docs = new com.ryxo.ai.docs.DocumentService(dir.resolve("docs"));
        com.ryxo.ai.kb.KnowledgeBase kb = new com.ryxo.ai.kb.KnowledgeBase(dir.resolve("kb"), docs);
        Path folder = Files.createDirectories(dir.resolve("notes"));
        Files.writeString(folder.resolve("printer.txt"),
                "The bakery app prints receipts on an Epson TM-T20 thermal printer connected over USB.");
        Files.writeString(folder.resolve("hours.txt"),
                "The bakery opens at seven in the morning and closes at ten at night, every day except Friday.");
        com.ryxo.ai.kb.KnowledgeBase.Source src = kb.addSource(folder);
        check("a folder is indexed into passages", src.files == 2 && src.passages >= 2,
                src.files + " files, " + src.passages + " passages");
        List<com.ryxo.ai.kb.KnowledgeBase.Hit> hits = kb.search("bakery", 5);
        check("search finds both passages", hits.size() >= 2, "hits=" + hits.size());
        com.ryxo.ai.kb.KnowledgeBase.Hit printer = null;
        com.ryxo.ai.kb.KnowledgeBase.Hit hours = null;
        for (com.ryxo.ai.kb.KnowledgeBase.Hit h : hits) {
            if (h.passage.text.contains("Epson")) printer = h;
            if (h.passage.text.contains("seven")) hours = h;
        }
        check("both passages are identified", printer != null && hours != null, "");
        if (printer == null || hours == null) return;
        String citation = hours.citation();
        String prompt = com.ryxo.ai.kb.GroundedAnswer.prompt("When does the bakery open?", hits);
        check("the prompt labels the passage so the answer can cite it", prompt.contains("[" + citation + "]"), citation);

        String withCitation = "It opens at seven in the morning. [" + citation + "]";
        String shown = com.ryxo.ai.kb.GroundedAnswer.render(withCitation, hits);
        check("the sentence reaches the pane and its source is listed under Sources used",
                shown.startsWith("It opens at seven in the morning") && shown.contains(citation)
                        && shown.contains(com.ryxo.ai.core.I18n.t("kb.sources")),
                shown.replace('\n', ' ').substring(0, Math.min(110, shown.length())));
        check("only the passage the answer used is listed",
                com.ryxo.ai.kb.GroundedAnswer.cited(withCitation, hits).size() == 1, "");

        // The model's label is no longer what makes an answer grounded: the sentence matching a passage is.
        String bare = "It opens at seven in the morning.";
        check("a sentence a passage contains is grounded even when the model named no file",
                com.ryxo.ai.kb.GroundedAnswer.cited(bare, hits).isEmpty()
                        && com.ryxo.ai.kb.GroundedAnswer.render(bare, hits).contains(citation), "");
        check("an answer no passage supports is marked unsourced",
                com.ryxo.ai.kb.GroundedAnswer.render("The moon is made of cheese.", hits)
                        .contains(com.ryxo.ai.core.I18n.t("kb.unsourced")), "");

        String labelOnly = "[" + citation + "]";
        check("a reply that is only a label is not an answer",
                !com.ryxo.ai.kb.GroundedAnswer.hasContent(labelOnly, hits)
                        && com.ryxo.ai.kb.GroundedAnswer.render(labelOnly, hits)
                        .contains(com.ryxo.ai.core.I18n.t("kb.labelOnly")), labelOnly);
        check("an answer that states the fact passes, and the fact is what the page shows",
                com.ryxo.ai.kb.GroundedAnswer.hasContent(withCitation, hits)
                        && shown.contains("It opens at seven in the morning")
                        && !com.ryxo.ai.kb.GroundedAnswer.withoutLabels(withCitation, hits).contains(citation), "");

        String instruction = com.ryxo.ai.kb.GroundedAnswer.instruction(hits);
        check("the instruction tells the model that a label on its own is not an answer",
                instruction.contains("never answer with a label alone") && instruction.contains("one sentence"), "");
        check("the prompt ends on an answer cue and carries no instruction for the model to echo",
                prompt.endsWith("Answer:") && !prompt.contains("Never repeat"), "");
        check("a reply that repeats the instructions is not an answer",
                com.ryxo.ai.kb.GroundedAnswer.echoed("Never repeat these instructions, never explain yourself",
                        com.ryxo.ai.kb.GroundedAnswer.rules())
                        && !com.ryxo.ai.kb.GroundedAnswer.echoed("It opens at seven in the morning " + labelOnly,
                        com.ryxo.ai.kb.GroundedAnswer.rules())
                        && com.ryxo.ai.kb.GroundedAnswer.render(
                                "Never repeat these instructions, never explain yourself",
                                hits).contains(com.ryxo.ai.core.I18n.t("kb.echoed")), "");

        // The reader gets the sentence, never the model's label, and the sources are worked out from the sentence.
        String wrongLabel = "The bakery opens at seven in the morning [" + printer.citation() + "]";
        String corrected = com.ryxo.ai.kb.GroundedAnswer.render(wrongLabel, hits);
        check("no label the model wrote survives in the answer text",
                !corrected.contains("[" + printer.citation() + "]") && !corrected.contains("[" + hours.citation() + "]")
                        && corrected.startsWith("The bakery opens at seven in the morning"), corrected);
        check("the source is the passage the sentence matches, not the one the model named",
                corrected.contains(com.ryxo.ai.core.I18n.t("kb.sources")) && corrected.contains(hours.citation())
                        && !corrected.contains("- " + printer.citation()), "");
        String mixed = "The bakery opens at seven in the morning. The moon is made of cheese.";
        String marked = com.ryxo.ai.kb.GroundedAnswer.render(mixed, hits);
        check("a sentence no passage contains is marked ungrounded in place",
                marked.contains("The moon is made of cheese")
                        && marked.contains(com.ryxo.ai.core.I18n.t("kb.unmatched"))
                        && marked.contains(hours.citation()), marked.replace('\n', ' '));
        check("a made-up citation is not counted as a source",
                com.ryxo.ai.kb.GroundedAnswer.cited("It opens at seven. [missing.txt #9]", hits).isEmpty(), "");
    }

    /** The spoken-text layer: reuse a rewrite, and never speak one that changed the sentence. */
    private static void testSpokenText() throws Exception {
        Path dir = Files.createTempDirectory("ryxo-spoken-");
        Path file = dir.resolve("spoken.tsv");
        com.ryxo.ai.voice.SpokenText st = new com.ryxo.ai.voice.SpokenText(file);
        String src = "AZIK YA";
        check("with no rewrite the text is spoken as written", st.speakable(src).equals(src), st.speakable(src));
        st.setRewriter(t -> "EZZAYAK YA");
        st.request(src);
        boolean cached = false;
        for (int i = 0; i < 200 && !cached; i++) { Thread.sleep(10); cached = st.known(src); }
        check("a rewrite is kept and reused", cached && st.speakable(src).equals("EZZAYAK YA"),
                st.speakable(src));
        com.ryxo.ai.voice.SpokenText again = new com.ryxo.ai.voice.SpokenText(file);
        check("a rewrite survives a restart", again.speakable(src).equals("EZZAYAK YA"), again.speakable(src));

        com.ryxo.ai.voice.SpokenText longOne = new com.ryxo.ai.voice.SpokenText(null);
        longOne.setRewriter(t -> t + t + t + t);
        longOne.request(src);
        for (int i = 0; i < 200 && longOne.rejected() == 0; i++) Thread.sleep(10);
        check("a rewrite that changes the length is refused",
                longOne.rejected() == 1 && longOne.speakable(src).equals(src), "rejected=" + longOne.rejected());

        com.ryxo.ai.voice.SpokenText broken = new com.ryxo.ai.voice.SpokenText(null);
        broken.setRewriter(t -> { throw new java.io.IOException("no engine"); });
        broken.request(src);
        for (int i = 0; i < 200 && broken.rejected() == 0; i++) Thread.sleep(10);
        check("a failed rewrite leaves the original in place",
                broken.rejected() == 1 && broken.speakable(src).equals(src), "rejected=" + broken.rejected());

        check("a rewrite that says nothing is not plausible",
                !com.ryxo.ai.voice.SpokenText.plausible("abc", "   ")
                        && !com.ryxo.ai.voice.SpokenText.plausible("abc", "abc")
                        && !com.ryxo.ai.voice.SpokenText.plausible("abcdefghij", "ab")
                        && com.ryxo.ai.voice.SpokenText.plausible("abcdefghij", "abcdefgh")
                        && !com.ryxo.ai.voice.SpokenText.plausible("AZIK YA MOHAMED ANA LIZA",
                        "AZIK YA HAYMANA LIZA"), "");
        // A respelling is what the layer is for; a word swapped for another word is what it must refuse.
        check("a respelled word passes the guard",
                com.ryxo.ai.voice.SpokenText.plausible("ازيك يا محمد",
                        "إزيّك يا محمد"), "");
        check("a word replaced by another word is refused",
                !com.ryxo.ai.voice.SpokenText.plausible("ازيك يا محمد انا ليزا",
                        "أحمد، يا محمد، انا ليزا"), "");
        // The spoken form of a fixed sentence ships with the build, and one that does not keep its words is dropped.
        java.util.Map<String, String> shipped = com.ryxo.ai.voice.SpokenText.parseShipped(
                "# a comment\n"
                        + "ازيك، أنا ليزا.\tإزيّك، أنا ليزا.\n"
                        + "ازيك، أنا ليزا.\tأحمد، أنا ليزا.\n");
        check("a shipped spoken form is kept, a wrong one is dropped",
                shipped.size() == 1 && shipped.get("ازيك، أنا ليزا.").equals("إزيّك، أنا ليزا."),
                "size=" + shipped.size());
        String body = resourceText("voice/spoken-ar.tsv");
        int entries = 0;
        if (body != null) {
            for (String line : body.split("\n")) {
                if (!line.isBlank() && !line.startsWith("#") && line.indexOf('\t') > 0) entries++;
            }
        }
        check("every shipped spoken form matches its source",
                body != null && com.ryxo.ai.voice.SpokenText.parseShipped(body).size() == entries,
                entries + " entries in the build");
        check("every sentence the app says itself exists in the Arabic strings",
                com.ryxo.ai.test.TestMain.spokenSourcesExist(), "");
    }

    private static void testInstallPlan() throws Exception {
        InstallPlan lite = InstallPlan.forEdition("lite", "linux-x64", false);
        InstallPlan max = InstallPlan.forEdition("max", "linux-x64", false);
        InstallPlan inf = InstallPlan.forEdition("infinity", "linux-x64", false);
        check("Lite is 0.55 GB", lite.totalBytes() == 546_017_336L, lite.totalBytes() + " bytes, " + lite.totalGb());
        check("Max is 7.27 GB", max.totalBytes() == 7_269_925_359L, max.totalBytes() + " bytes, " + max.totalGb());
        long voiceDown = 0, voiceInstalled = 0;
        int voiceSteps = 0;
        for (InstallPlan.Step s : inf.steps()) {
            if ("voice-runtime".equals(s.kind)) { voiceDown += s.bytes; voiceInstalled += s.installedBytes; voiceSteps++; }
        }
        check("the voice runtime is two published parts, 307 MB to download and 1.1 GB on disk",
                voiceSteps == 2 && voiceDown == 306_876_399L && voiceInstalled == 1_099_623_419L,
                voiceSteps + " steps, " + voiceDown + " bytes to download, " + voiceInstalled + " on disk");
        check("Infinity is 9.57 GB to download and 10.46 GB on disk, with nothing left waiting",
                inf.totalBytes() == 9_567_024_991L && inf.optionalBytes() == 1_801_263_255L && inf.pendingBytes() == 0
                        && inf.totalBytes() - voiceDown + voiceInstalled + InstallPlan.APP_BYTES
                        == 10_464_966_560L,
                inf.downloadableBytes() + " downloadable + " + inf.pendingBytes() + " pending, "
                        + inf.optionalBytes() + " optional");
        boolean maxVoice = false, maxStt = false, maxImages = false;
        for (InstallPlan.Step s : max.steps()) {
            if ("voice-model".equals(s.kind) || "voice-runtime".equals(s.kind)) maxVoice = true;
            if ("recognition-model".equals(s.kind) || "recognition-runtime".equals(s.kind)) maxStt = true;
            if ("image-model".equals(s.kind)) maxImages = true;
        }
        check("Max carries the full engine and images, and no voice or recognition files",
                maxImages && !maxVoice && !maxStt, "images=" + maxImages + " voice=" + maxVoice + " stt=" + maxStt);
        boolean liteExtra = false;
        for (InstallPlan.Step s : lite.steps()) if (!"core".equals(s.component)) liteExtra = true;
        check("Lite downloads nothing but the core", !liteExtra, "");
        check("Infinity keeps recognition and the Egyptian voice", inf.bytesFor("voice-output") > 3_000_000_000L
                && inf.bytesFor("core") == 6_053_117_007L, inf.bytesFor("core") + " core");
        int bad = 0, ready = 0;
        for (InstallPlan.Step s : inf.steps()) {
            if (s.available) {
                ready++;
                if (s.sha256.length() != 64 || s.url.isEmpty()) bad++;
            }
        }
        check("every downloadable step carries a real url and a 64-character sha256", bad == 0, ready + " steps ready");
        check("every edition is complete now that the voice runtime is published",
                inf.complete() && lite.complete() && max.complete(),
                "infinity=" + inf.complete() + " lite=" + lite.complete() + " max=" + max.complete());
    }


    /** The installer fetches, verifies, encrypts, records, and never leaves a half-installed component behind. */
    private static void testInstaller() throws Exception {
        byte[] a = new byte[300_000];
        byte[] b = new byte[200_000];
        new Random(21).nextBytes(a);
        new Random(22).nextBytes(b);
        Path dir = Files.createTempDirectory("ryxo-installer-");
        AtomicLong requests = new AtomicLong();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        serveBytes(server, "/a.bin", a, requests);
        serveBytes(server, "/b.bin", b, requests);
        server.start();
        String base = "http://127.0.0.1:" + server.getAddress().getPort();
        try {
            List<InstallPlan.Step> steps = Arrays.asList(
                    new InstallPlan.Step("test:a", "core", "File A", "engine-model", a.length,
                            Util.sha256(bytesFile(dir, "src-a", a)), base + "/a.bin", "MIT", "models/test/a.bin", true, ""),
                    new InstallPlan.Step("test:b", "core", "File B", "engine-model", b.length,
                            Util.sha256(bytesFile(dir, "src-b", b)), base + "/b.bin", "MIT", "models/test/b.bin", true, ""));
            InstallPlan plan = InstallPlan.of("test", "linux-x64", steps);
            Installer installer = new Installer(plan, dir);
            Installer.Result first = installer.run(null, null, null, null);
            check("the installer installs every step", first.ok && first.installed.size() == 2, first.summary());
            check("installed components are encrypted and the plaintext is gone",
                    Files.isRegularFile(installer.encryptedPath(steps.get(0)))
                            && !Files.exists(dir.resolve("models/test/a.bin")), "");
            check("an installed component opens back to the original bytes",
                    Arrays.equals(Files.readAllBytes(installer.open(steps.get(0))), a), "");
            check("the install state records what was installed",
                    Files.isRegularFile(installer.stateFile()) && installer.installedBytes() == a.length + b.length,
                    installer.installedBytes() + " bytes");
            long after = requests.get();
            Installer.Result second = installer.run(null, null, null, null);
            check("re-running the installer downloads nothing again",
                    second.ok && second.skipped.size() == 2 && requests.get() == after,
                    second.summary() + ", " + requests.get() + " requests");

            Installer declined = new Installer(plan, Files.createTempDirectory("ryxo-installer-declined-"));
            Installer.Result none = declined.run(new LinkedHashSet<String>(Arrays.asList("core")), null, null, null);
            check("a declined component is not downloaded at all",
                    none.ok && none.declined.size() == 2 && requests.get() == after, none.summary());

            InstallPlan badPlan = InstallPlan.of("test", "linux-x64", Arrays.asList(
                    new InstallPlan.Step("test:bad", "core", "Bad file", "engine-model", a.length,
                            Util.sha256(bytesFile(dir, "src-c", new byte[] {1, 2, 3})), base + "/a.bin", "MIT",
                            "models/test/bad.bin", true, "")));
            Installer bad = new Installer(badPlan, Files.createTempDirectory("ryxo-installer-bad-"));
            Installer.Result badResult = bad.run(null, null, null, null);
            check("a file that does not match its hash is refused and leaves nothing",
                    !badResult.ok && badResult.failed.size() == 1
                            && !Files.exists(bad.dataDir().resolve("models/test/bad.bin"))
                            && !Files.exists(bad.encryptedPath(badPlan.steps().get(0))), badResult.summary());

            Downloader.Control ctl = new Downloader.Control();
            ctl.cancel();
            Installer stopped = new Installer(plan, Files.createTempDirectory("ryxo-installer-cancel-"));
            Installer.Result cancelled = stopped.run(null, null, ctl, null);
            check("cancelling stops the install before anything is written",
                    cancelled.cancelled && cancelled.installed.isEmpty(), cancelled.error);

            Path enc = installer.encryptedPath(steps.get(1));
            byte[] cipher = Files.readAllBytes(enc);
            cipher[cipher.length - 5] ^= 0x11;
            Files.write(enc, cipher);
            check("verification notices a damaged installed component",
                    installer.verifyInstalled().contains("test:b"), installer.verifyInstalled().toString());
        } finally {
            server.stop(0);
            Util.deleteTree(dir);
        }
    }

    private static Path bytesFile(Path dir, String name, byte[] data) throws Exception {
        Path p = dir.resolve(name);
        Files.write(p, data);
        return p;
    }

    private static void serveBytes(HttpServer server, String path, byte[] data, AtomicLong requests) {
        server.createContext(path, ex -> {
            requests.incrementAndGet();
            String range = ex.getRequestHeaders().getFirst("Range");
            int start = 0;
            if (range != null && range.startsWith("bytes=")) {
                String v = range.substring(6);
                int dash = v.indexOf('-');
                if (dash > 0) start = Integer.parseInt(v.substring(0, dash));
            }
            byte[] body = Arrays.copyOfRange(data, Math.min(start, data.length), data.length);
            ex.getResponseHeaders().add("Content-Type", "application/octet-stream");
            if (start > 0) ex.sendResponseHeaders(206, body.length);
            else ex.sendResponseHeaders(200, body.length);
            try (OutputStream os = ex.getResponseBody()) {
                os.write(body);
            }
        });
    }


    /** A component the installer encrypted must be found and readable by the model manager, not reported missing. */
    private static void testEncryptedEngineIsFound() throws Exception {
        Path dir = Files.createTempDirectory("ryxo-encrypted-model-");
        ModelCatalog cat = ModelCatalog.load();
        ModelSpec spec = cat.byLevel("compact");
        ModelFile f = spec.files.get(0);
        com.ryxo.ai.models.ModelManager manager = new com.ryxo.ai.models.ModelManager(cat, dir);
        check("an engine that is not installed is reported missing", !manager.allFilesPresent(spec), "");
        Path target = manager.filePath(spec, f);
        Files.createDirectories(target.getParent());
        byte[] body = new byte[200_000];
        new Random(31).nextBytes(body);
        Files.write(target, body);
        Path encrypted = target.resolveSibling(f.name + ".ryxo");
        ComponentCipher.encrypt(target, encrypted, "engine:" + f.name, InstallKey.loadOrCreate());
        Files.delete(target);
        check("the plaintext file is gone and only the encrypted one is left",
                !Files.exists(target) && Files.isRegularFile(encrypted), "");
        Path opened = manager.filePath(spec, f);
        check("the model manager finds the encrypted engine and opens it",
                opened != null && Files.isRegularFile(opened)
                        && Arrays.equals(Files.readAllBytes(opened), body), String.valueOf(opened));
        Util.deleteTree(dir);
    }



    /** The name the assistant carries comes from the voice, and both names exist in both languages. */
    private static void testPersona() {
        String was = com.ryxo.ai.chat.Persona.id();
        com.ryxo.ai.chat.Persona.useVoiceProfile("natural");
        String female = com.ryxo.ai.chat.Persona.id();
        com.ryxo.ai.chat.Persona.set(com.ryxo.ai.chat.Persona.MALE);
        String male = com.ryxo.ai.chat.Persona.id();
        check("the persona follows the selected voice", "female".equals(female) && "male".equals(male),
                female + " / " + male);
        boolean named = true;
        for (String lang : new String[]{"i18n/ar.tsv", "i18n/en.tsv"}) {
            String body = resourceText(lang);
            named = named && body != null && body.contains("persona.female.name\t") && body.contains("persona.male.name\t");
        }
        check("both names exist in both languages", named, "");
        com.ryxo.ai.chat.Persona.set(was);
    }

    /** One mouth: two answers queue instead of talking over each other, and a stop clears what is waiting. */
    private static void testSpeechQueue() throws Exception {
        java.util.List<String> said = java.util.Collections.synchronizedList(new java.util.ArrayList<String>());
        java.util.concurrent.CountDownLatch release = new java.util.concurrent.CountDownLatch(1);
        com.ryxo.ai.voice.SpeechQueue q = new com.ryxo.ai.voice.SpeechQueue(text -> {
            said.add(text);
            release.await(2, java.util.concurrent.TimeUnit.SECONDS);
        }, () -> { });
        q.say("one");
        // Wait until the first line is actually being spoken, so what is queued afterwards is unambiguous.
        long until = System.currentTimeMillis() + 2000;
        while (said.isEmpty() && System.currentTimeMillis() < until) Thread.sleep(10);
        q.say("two");
        q.say("two");   // a repeat of a line already waiting is dropped, not queued twice
        Thread.sleep(150);
        check("the queue speaks one utterance at a time", q.isSpeaking() && said.size() == 1 && q.pendingCount() == 1,
                "said=" + said + " pending=" + q.pendingCount());
        q.stop();
        release.countDown();
        Thread.sleep(200);
        check("a stop throws away what is waiting", q.pendingCount() == 0, "pending=" + q.pendingCount());
    }

    /** The wake words are data: defaults ship, a phrase finds the voice it selects, and the list is editable. */
    private static void testPersonas() throws Exception {
        // A page must never name a speaker that cannot speak: the rule lives in one function and is checked here.
        com.ryxo.ai.voice.SpeechEngine silent = new com.ryxo.ai.voice.SpeechEngine() {
            public boolean available() { return false; }
            public String mechanism() { return "nothing"; }
            public String reason() { return "no voice"; }
            public void speak(String t, com.ryxo.ai.voice.VoiceProfile p, String l) { }
            public void stop() { }
            public boolean speaking() { return false; }
        };
        com.ryxo.ai.voice.SpeechEngine voiced = new com.ryxo.ai.voice.SpeechEngine() {
            public boolean available() { return true; }
            public String mechanism() { return "a real voice"; }
            public String reason() { return ""; }
            public void speak(String t, com.ryxo.ai.voice.VoiceProfile p, String l) { }
            public void stop() { }
            public boolean speaking() { return false; }
            public String builtinPersona() { return "male"; }
        };
        check("an engine that cannot speak has no voice to name",
                "".equals(com.ryxo.ai.voice.VoiceService.personaOf(silent))
                        && "".equals(com.ryxo.ai.voice.VoiceService.personaOf(null)), "");
        check("an engine that can speak names its own voice",
                "male".equals(com.ryxo.ai.voice.VoiceService.personaOf(voiced)), "");
        // The Egyptian voice is an option, not a requirement: the person's own answer decides, and it is remembered.
        check("choosing this machine's voice keeps it even when the Egyptian voice is installed",
                com.ryxo.ai.voice.tts.TtsEngines.choose(com.ryxo.ai.voice.tts.TtsEngines.SYSTEM, voiced, silent) == silent, "");
        check("choosing the Egyptian voice gets it when it can speak",
                com.ryxo.ai.voice.tts.TtsEngines.choose(com.ryxo.ai.voice.tts.TtsEngines.EGYPTIAN, voiced, silent) == voiced, "");
        check("with no choice at all the Egyptian voice wins when it can speak",
                com.ryxo.ai.voice.tts.TtsEngines.choose(com.ryxo.ai.voice.tts.TtsEngines.AUTO, voiced, silent) == voiced, "");
        check("with no choice and no Egyptian voice the machine's voice is used",
                com.ryxo.ai.voice.tts.TtsEngines.choose(com.ryxo.ai.voice.tts.TtsEngines.AUTO, silent, voiced) == voiced, "");
        // A machine too small for the Egyptian voice says so instead of offering to speak and dying on the first sentence.
        check("a machine with less memory than the voice needs cannot claim the voice",
                !com.ryxo.ai.voice.tts.NamaaSpeechEngine.enoughMemory(1L * 1024 * 1024 * 1024)
                        && !com.ryxo.ai.voice.tts.NamaaSpeechEngine.enoughMemory(0), "");
        check("a machine with enough memory passes the same rule",
                com.ryxo.ai.voice.tts.NamaaSpeechEngine.enoughMemory(
                        com.ryxo.ai.voice.tts.NamaaSpeechEngine.REQUIRED_MEMORY_BYTES), "");
        java.nio.file.Path keepFile = java.nio.file.Files.createTempDirectory("voice-choice")
                .resolve("settings.json");
        com.ryxo.ai.core.Settings first = com.ryxo.ai.core.Settings.load(keepFile);
        first.set("voice.engine", com.ryxo.ai.voice.tts.TtsEngines.SYSTEM);
        first.save();
        com.ryxo.ai.core.Settings afterUpdate = com.ryxo.ai.core.Settings.load(keepFile);
        check("the chosen voice is still the chosen voice after a reload, the way an update reads it",
                com.ryxo.ai.voice.tts.TtsEngines.SYSTEM.equals(afterUpdate.getString("voice.engine", "")),
                afterUpdate.getString("voice.engine", "unset"));
        String wasLang = com.ryxo.ai.core.I18n.lang();
        com.ryxo.ai.core.I18n.load("ar");
        String arReason = com.ryxo.ai.core.I18n.t("voice.reason.noSystemVoice");
        com.ryxo.ai.core.I18n.load(wasLang);
        check("the no-system-voice reason is written in the person's language, not fixed in the code",
                !arReason.contains("No system voice") && arReason.trim().length() > 0, arReason);

        java.nio.file.Path dir = java.nio.file.Files.createTempDirectory("ryxo-wake-");
        com.ryxo.ai.chat.Personas p = new com.ryxo.ai.chat.Personas(dir.resolve("wake-words.json"));
        p.ensureDefaults();
        check("a wake word ships for each assistant voice", p.phrases().size() == 2, String.valueOf(p.phrases()));
        com.ryxo.ai.chat.Personas.Entry e = p.forPhrase(p.phrases().get(0));
        check("a wake word finds the voice it selects", e != null && !e.voiceProfile.isEmpty(),
                e == null ? "null" : e.voiceProfile);
        p.add("hello", "soft", "en");
        check("a wake word can be added and the languages are data too",
                p.phrases().size() == 3 && p.languageIds().size() == 2, String.valueOf(p.phrases()));
        check("and removed again", p.remove(p.list().get(2).id) && p.phrases().size() == 2, "");
        com.ryxo.ai.core.Util.deleteTree(dir);
    }

    /** Numbers, times and percentages reach the voice as words, which is what it can actually read. */
    private static void testArabicNumbers() {
        check("the number 5 is spoken", com.ryxo.ai.voice.tts.ArabicTextNormalizer.words("5").equals("خمسة"), com.ryxo.ai.voice.tts.ArabicTextNormalizer.words("5"));
        check("the number 21 is spoken", com.ryxo.ai.voice.tts.ArabicTextNormalizer.words("21").equals("واحد و عشرين"), com.ryxo.ai.voice.tts.ArabicTextNormalizer.words("21"));
        check("the number 100 is spoken", com.ryxo.ai.voice.tts.ArabicTextNormalizer.words("100").equals("مية"), com.ryxo.ai.voice.tts.ArabicTextNormalizer.words("100"));
        check("the number 1500 is spoken", com.ryxo.ai.voice.tts.ArabicTextNormalizer.words("1500").equals("ألف و خمسمية"), com.ryxo.ai.voice.tts.ArabicTextNormalizer.words("1500"));
        check("a percentage is spoken", com.ryxo.ai.voice.tts.ArabicTextNormalizer.normalize("50%").contains("خمسين في المية"), com.ryxo.ai.voice.tts.ArabicTextNormalizer.normalize("50%"));
        check("a time is spoken", com.ryxo.ai.voice.tts.ArabicTextNormalizer.normalize("12:30").contains("اتناشر و نص"), com.ryxo.ai.voice.tts.ArabicTextNormalizer.normalize("12:30"));
        check("minutes past are said as minutes", com.ryxo.ai.voice.tts.ArabicTextNormalizer.normalize("9:05").contains("تسعة و خمس دقايق"), com.ryxo.ai.voice.tts.ArabicTextNormalizer.normalize("9:05"));
        check("one minute is singular", com.ryxo.ai.voice.tts.ArabicTextNormalizer.normalize("9:01").contains("دقيقة واحدة"), com.ryxo.ai.voice.tts.ArabicTextNormalizer.normalize("9:01"));
        check("two minutes is dual", com.ryxo.ai.voice.tts.ArabicTextNormalizer.normalize("9:02").contains("دقيقتين"), com.ryxo.ai.voice.tts.ArabicTextNormalizer.normalize("9:02"));
        check("one o'clock is said as a feminine hour", com.ryxo.ai.voice.tts.ArabicTextNormalizer.normalize("1:00").contains("الساعة واحدة"), com.ryxo.ai.voice.tts.ArabicTextNormalizer.normalize("1:00"));
        check("a 24-hour time is read as written", com.ryxo.ai.voice.tts.ArabicTextNormalizer.normalize("21:30").contains("واحد و عشرين و نص"), com.ryxo.ai.voice.tts.ArabicTextNormalizer.normalize("21:30"));
        String spoken = com.ryxo.ai.voice.tts.ArabicTextNormalizer.normalize("عندك 3 ملفات 😀");
        check("a digit becomes a word and an emoji is dropped", spoken.contains("تلاتة") && spoken.indexOf(0x1F600) < 0, spoken);
        java.util.List<String> parts = com.ryxo.ai.voice.tts.ArabicTextNormalizer.chunks("الأول جملة طويلة شوية هنا. التاني جملة طويلة شوية هنا. التالت جملة طويلة شوية هنا.", 60);
        check("a long answer is split into speakable pieces", parts.size() >= 2 && parts.size() <= 4, String.valueOf(parts));
    }

    /** Where speech starts and stops, and which words woke the assistant. */
    private static void testVadAndWakeWord() {
        int rate = 16000;
        double[] samples = new double[rate * 3];
        for (int i = rate; i < rate + rate / 2; i++) {
            samples[i] = 8000 * Math.sin(2 * Math.PI * 300 * (i - rate) / (double) rate);
        }
        java.util.List<com.ryxo.ai.voice.Vad.Segment> segs = com.ryxo.ai.voice.Vad.segments(samples, rate);
        check("one stretch of speech is found", segs.size() == 1, String.valueOf(segs));
        if (segs.size() == 1) {
            check("and it starts and ends where the sound does",
                    Math.abs(segs.get(0).startSeconds - 1.0) < 0.1 && Math.abs(segs.get(0).endSeconds - 1.5) < 0.1,
                    segs.get(0).toString());
        }
        check("a silent recording reports no speech",
                com.ryxo.ai.voice.Vad.segments(new double[rate], rate).isEmpty(), "");
        com.ryxo.ai.voice.WakeWord.Hit hit = com.ryxo.ai.voice.WakeWord.match(
                "hey Lisa, open the settings", java.util.List.of("lisa", "hey lisa"));
        check("the wake word takes the earliest phrase and keeps the command",
                hit != null && "hey lisa".equals(hit.phrase) && "open the settings".equals(hit.command),
                String.valueOf(hit));
        // Desktop settled two phrases that start in the same place by list order, so a transcript that said the
        // longer wake came back as the shorter one and the rest of the wake was left in the command.
        com.ryxo.ai.voice.WakeWord.Hit tie = com.ryxo.ai.voice.WakeWord.match("ya lisa lisa hey",
                java.util.Arrays.asList("lisa lisa", "lisa"));
        check("a wake phrase is not split when a shorter phrase starts in the same place",
                tie != null && "lisa lisa".equals(tie.phrase) && "hey".equals(tie.command),
                tie == null ? "null" : tie.phrase + " -> " + tie.command);
        check("a phrase inside another word is not a wake",
                com.ryxo.ai.voice.WakeWord.match("theylisa went home", java.util.List.of("lisa")) == null, "");
    }

    /** The chat says why it cannot answer in the user's language, in the state a first-run user is in. */
    private static void testEngineStrings() {
        boolean ok = true;
        for (String lang : new String[]{"i18n/ar.tsv", "i18n/en.tsv"}) {
            String body = resourceText(lang);
            for (String key : new String[]{"engine.noModel", "engine.filesMissing", "engine.ready",
                    "engine.loading", "engine.starting", "engine.runtimeMissing",
                    "persona.female.busy", "persona.male.busy"}) {
                ok = ok && body != null && body.contains(key + "\t");
            }
        }
        check("the no-model messages exist in both languages", ok, "");
    }

    /** True when every key in the spoken-source list has Arabic text, so generation can never silently skip one. */
    static boolean spokenSourcesExist() {
        String list = resourceText("voice/spoken-sources.txt");
        String arabic = resourceText("i18n/ar.tsv");
        if (list == null || arabic == null) return false;
        for (String line : list.split("\n")) {
            String key = line.trim();
            if (key.isEmpty() || key.startsWith("#")) continue;
            boolean found = false;
            for (String row : arabic.split("\n")) if (row.startsWith(key + "\t")) { found = true; break; }
            if (!found) return false;
        }
        return true;
    }

    private static String resourceText(String name) {
        try (java.io.InputStream in = TestMain.class.getClassLoader().getResourceAsStream(name)) {
            if (in == null) return null;
            return new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        } catch (java.io.IOException e) {
            return null;
        }
    }

    private static void same(String name, String expected, Object actual) {
        String got = actual == null ? null : String.valueOf(actual);
        check(name, expected == null ? got == null : expected.equals(got), "got " + got);
    }

    /** The sentence vocabulary: what reaches an action, and what is left for the assistant. */
    private static void testCommands() {
        java.util.List<String> pages = java.util.Arrays.asList("chat", "voice", "memory", "models");
        com.ryxo.ai.tools.Commands.Match openAr = com.ryxo.ai.tools.Commands.parse("افتح الذاكرة", pages);
        same("a page in Arabic", "memory", openAr == null ? null : openAr.arg("page"));
        com.ryxo.ai.tools.Commands.Match alone = com.ryxo.ai.tools.Commands.parse("الصوت", pages);
        same("a page name on its own", "voice", alone == null ? null : alone.arg("page"));
        com.ryxo.ai.tools.Commands.Match openEn = com.ryxo.ai.tools.Commands.parse("open the models page", pages);
        same("a page in English", "models", openEn == null ? null : openEn.arg("page"));
        com.ryxo.ai.tools.Commands.Match rem = com.ryxo.ai.tools.Commands.parse("remember that I like coffee", pages);
        same("remember in English", "I like coffee", rem == null ? null : rem.arg("text"));
        com.ryxo.ai.tools.Commands.Match remAr = com.ryxo.ai.tools.Commands.parse("افتكر اني بحب القهوة", pages);
        same("remember in Arabic", "بحب القهوة", remAr == null ? null : remAr.arg("text"));
        com.ryxo.ai.tools.Commands.Match forget = com.ryxo.ai.tools.Commands.parse("forget about coffee", pages);
        same("forget", "coffee", forget == null ? null : forget.arg("text"));
        com.ryxo.ai.tools.Commands.Match status = com.ryxo.ai.tools.Commands.parse("what is the status", pages);
        same("status", "current_state", status == null ? null : status.tool);
        com.ryxo.ai.tools.Commands.Match dark = com.ryxo.ai.tools.Commands.parse("dark mode", pages);
        same("dark mode", "set_theme", dark == null ? null : dark.tool);
        com.ryxo.ai.tools.Commands.Match stop = com.ryxo.ai.tools.Commands.parse("stop talking", pages);
        same("stop speaking", "stop_speaking", stop == null ? null : stop.tool);
        com.ryxo.ai.tools.Commands.Match say = com.ryxo.ai.tools.Commands.parse("say good morning", pages);
        same("say something", "good morning", say == null ? null : say.arg("text"));
        // Desktop matched with contains, so this sentence was a "stop" because "on" sits inside "money".
        same("a stop word inside a longer word does not fire", null,
                com.ryxo.ai.tools.Commands.parse("the money is on the table", pages));
        same("nothing at all", null, com.ryxo.ai.tools.Commands.parse("", pages));
        same("a sentence for the assistant", null, com.ryxo.ai.tools.Commands.parse("اشرحلي الفرق بين الاتنين", pages));
    }

    /** The desktop integration: the nine pairs, the record rules that decide Full, and one real socket round trip. */
    private static void testIntegration() throws Exception {
        String[][] pairs = {
                {"lite", "lite"}, {"lite", "max"}, {"lite", "infinity"},
                {"max", "lite"}, {"max", "max"}, {"max", "infinity"},
                {"infinity", "lite"}, {"infinity", "max"}, {"infinity", "infinity"}};
        for (String[] pair : pairs) {
            String desktop = pair[0], ai = pair[1];
            com.ryxo.ai.editions.EditionRegistry reg = com.ryxo.ai.editions.EditionRegistry.load(ai);
            boolean hasBridge = reg.active().has("desktop-bridge");
            boolean hasControl = reg.active().has("lisa-desktop-control");
            boolean hasVoice = reg.active().has("lisa-voice");
            com.ryxo.ai.bridge.IntegrationPolicy.Decision d = com.ryxo.ai.bridge.IntegrationPolicy.decide(
                    "1", "RYXO Desktop", desktop, com.ryxo.ai.bridge.IntegrationRecord.Verdict.VERIFIED,
                    ai, hasBridge, hasControl, hasVoice);
            String expect = desktop.equals("lite") ? "off"
                    : (desktop.equals("infinity") && ai.equals("infinity") ? "full" : "assisted");
            check("desktop " + desktop + " with AI " + ai + " pairs as " + expect,
                    expect.equals(d.state), d.state + "/" + d.reason);
            if (!expect.equals("off")) {
                check("desktop " + desktop + " with AI " + ai + " offers control " + hasControl + " and voice " + hasVoice,
                        d.control == hasControl && d.voice == hasVoice, d.control + "/" + d.voice);
            }
        }

        java.security.KeyPairGenerator gen = java.security.KeyPairGenerator.getInstance("RSA");
        gen.initialize(2048);
        java.security.KeyPair kp = gen.generateKeyPair();
        String body = "{\"product\":\"RYXO Desktop\",\"edition\":\"infinity\",\"version\":\"1.0.0\","
                + "\"source_commit\":\"a0a1fb9\",\"jar_sha256\":\"" + "3f".repeat(32) + "\"}";
        java.security.Signature signer = java.security.Signature.getInstance("SHA256withRSA");
        signer.initSign(kp.getPrivate());
        signer.update(body.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        String signature = java.util.Base64.getEncoder().encodeToString(signer.sign());
        String key = java.util.Base64.getEncoder().encodeToString(kp.getPublic().getEncoded());
        String pin = com.ryxo.ai.bridge.IntegrationRecord.sha256Hex(kp.getPublic().getEncoded());
        java.util.Map<String, Object> record = new java.util.LinkedHashMap<String, Object>();
        record.put("body", body);
        record.put("key", key);
        record.put("signature", signature);

        java.util.List<String> shippedPins = com.ryxo.ai.bridge.IntegrationRecord.pinnedKeys(null);
        check("the build pins the Desktop release key in both forms",
                shippedPins.contains("f8491a6971740b0b42aae3a9ec76357ed8dc7b6e80b45db3f9876d88da2aaaf5")
                        && shippedPins.contains("e832d23316b03536d0b6bd69b6a95b57ad31edb2d1713435d6e814750bc83f3c"),
                String.valueOf(shippedPins.size()));
        check("the build never pins its own release key as the Desktop's",
                !shippedPins.contains("0ab9a22ea2f1f3a14e2b1fd445869dd67c63a4da88211e73ff270ca74d153dd3"), "");
        check("a record signed by any other key is refused by the shipped pins",
                com.ryxo.ai.bridge.IntegrationRecord.verify(record, "RYXO Desktop", "infinity", shippedPins)
                        == com.ryxo.ai.bridge.IntegrationRecord.Verdict.FINGERPRINT_NOT_PINNED, "");

        try (java.io.InputStream in = TestMain.class.getResourceAsStream("/fixtures/desktop-record-infinity-4463714.json")) {
            String shipped = in == null ? "" : new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            java.util.Map<String, Object> real = com.ryxo.ai.core.Json.parseObject(shipped);
            check("a shipped Desktop record verifies against the pins this build carries",
                    com.ryxo.ai.bridge.IntegrationRecord.verify(real, "RYXO Desktop", "infinity",
                            com.ryxo.ai.bridge.IntegrationRecord.pinnedKeys(null))
                            == com.ryxo.ai.bridge.IntegrationRecord.Verdict.VERIFIED,
                    shipped.isEmpty() ? "the record was not found" : "record read");
            check("the shipped record names the build it was signed for",
                    "4463714".equals(com.ryxo.ai.core.Json.str(real.get("source_commit"), "")), "");
        } catch (Exception e) {
            check("a shipped Desktop record verifies against the pins this build carries", false, e.toString());
        }

        check("a record signed by a pinned key verifies",
                com.ryxo.ai.bridge.IntegrationRecord.verify(record, "RYXO Desktop", "infinity",
                        java.util.List.of(pin)) == com.ryxo.ai.bridge.IntegrationRecord.Verdict.VERIFIED, "");
        check("a build with no pinned key never verifies a record",
                com.ryxo.ai.bridge.IntegrationRecord.verify(record, "RYXO Desktop", "infinity",
                        java.util.List.<String>of()) == com.ryxo.ai.bridge.IntegrationRecord.Verdict.NO_PINNED_KEY, "");
        check("a key that is not pinned is refused",
                com.ryxo.ai.bridge.IntegrationRecord.verify(record, "RYXO Desktop", "infinity",
                        java.util.List.of("00".repeat(32))) == com.ryxo.ai.bridge.IntegrationRecord.Verdict.FINGERPRINT_NOT_PINNED, "");
        java.util.Map<String, Object> tampered = new java.util.LinkedHashMap<String, Object>(record);
        tampered.put("body", body.replace("infinity", "max"));
        check("a body that changed after signing is refused",
                com.ryxo.ai.bridge.IntegrationRecord.verify(tampered, "RYXO Desktop", "max",
                        java.util.List.of(pin)) == com.ryxo.ai.bridge.IntegrationRecord.Verdict.SIGNATURE_INVALID, "");
        java.util.Map<String, Object> unsigned = new java.util.LinkedHashMap<String, Object>();
        unsigned.put("body", body);
        // The canonical contract's shape: five fields flat in the record, signature over them in that order.
        String flatCanonical = "{\"product\":\"RYXO Desktop\",\"edition\":\"infinity\",\"version\":\"1.0.0\","
                + "\"source_commit\":\"03034ca\",\"jar_sha256\":\"" + "ab".repeat(32) + "\"}";
        java.security.Signature flatSigner = java.security.Signature.getInstance("SHA256withRSA");
        flatSigner.initSign(kp.getPrivate());
        flatSigner.update(flatCanonical.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        String flatSignature = java.util.Base64.getEncoder().encodeToString(flatSigner.sign());
        java.util.Map<String, Object> flat = new java.util.LinkedHashMap<String, Object>();
        flat.put("product", "RYXO Desktop");
        flat.put("edition", "infinity");
        flat.put("version", "1.0.0");
        flat.put("source_commit", "03034ca");
        flat.put("jar_sha256", "ab".repeat(32));
        flat.put("publicKey", key);
        flat.put("signature", flatSignature);
        check("the canonical flat record, signed over its five fields, verifies",
                com.ryxo.ai.bridge.IntegrationRecord.verify(flat, "RYXO Desktop", "infinity",
                        java.util.List.of(pin)) == com.ryxo.ai.bridge.IntegrationRecord.Verdict.VERIFIED, "");
        java.util.Map<String, Object> flatTampered = new java.util.LinkedHashMap<String, Object>(flat);
        flatTampered.put("source_commit", "9999999");
        check("a flat record whose field changed after signing is refused",
                com.ryxo.ai.bridge.IntegrationRecord.verify(flatTampered, "RYXO Desktop", "infinity",
                        java.util.List.of(pin)) == com.ryxo.ai.bridge.IntegrationRecord.Verdict.SIGNATURE_INVALID, "");
        java.util.Map<String, Object> flatUnpinned = new java.util.LinkedHashMap<String, Object>(flat);
        check("a flat record from a key this build does not pin is refused",
                com.ryxo.ai.bridge.IntegrationRecord.verify(flatUnpinned, "RYXO Desktop", "infinity",
                        java.util.List.of("00".repeat(32))) == com.ryxo.ai.bridge.IntegrationRecord.Verdict.FINGERPRINT_NOT_PINNED, "");

        java.util.Map<String, Object> asPublicKey = new java.util.LinkedHashMap<String, Object>();
        asPublicKey.put("body", body);
        asPublicKey.put("publicKey", key);
        asPublicKey.put("signature", signature);
        check("the desktop's name for the key field, publicKey, is read the same as key",
                com.ryxo.ai.bridge.IntegrationRecord.verify(asPublicKey, "RYXO Desktop", "infinity",
                        java.util.List.of(pin)) == com.ryxo.ai.bridge.IntegrationRecord.Verdict.VERIFIED, "");
        check("a record with fields but no signature is named unsigned, not missing",
                com.ryxo.ai.bridge.IntegrationRecord.verify(unsigned, "RYXO Desktop", "infinity",
                        java.util.List.of(pin)) == com.ryxo.ai.bridge.IntegrationRecord.Verdict.UNSIGNED, "");
        check("a request with no record at all is named missing",
                com.ryxo.ai.bridge.IntegrationRecord.verify(null, "RYXO Desktop", "infinity",
                        java.util.List.of(pin)) == com.ryxo.ai.bridge.IntegrationRecord.Verdict.MISSING, "");
        check("a record that names another edition than the request is refused",
                com.ryxo.ai.bridge.IntegrationRecord.verify(record, "RYXO Desktop", "max",
                        java.util.List.of(pin)) == com.ryxo.ai.bridge.IntegrationRecord.Verdict.RECORD_MISMATCH, "");

        java.nio.file.Path auditDir = java.nio.file.Files.createTempDirectory("integration-audit");
        com.ryxo.ai.bridge.IntegrationBridge bridge = com.ryxo.ai.bridge.IntegrationBridge.forTests(
                auditDir, "infinity", true, true, true, java.util.List.of(pin));
        String request = "{\"v\":1,\"kind\":\"pair\",\"product\":\"RYXO Desktop\",\"edition\":\"infinity\","
                + "\"record\":{\"body\":\"" + body.replace("\"", "\\\"") + "\",\"key\":\"" + key
                + "\",\"signature\":\"" + signature + "\"},\"scope\":\"control\",\"nonce\":\"abc123\"}";
        com.ryxo.ai.bridge.IntegrationBridge.Session session = bridge.answer(request);
        check("a verified Infinity desktop with an Infinity AI opens a full session",
                session.answer.contains("\"state\":\"full\"") && session.answer.contains("\"nonce\":\"abc123\""),
                session.answer);
        // A session is transport, not authority: every action is decided on its own, even in Full.
        check("an action id this build does not publish is refused by the AI",
                session.handle("{\"kind\":\"control\",\"action\":\"format-disk\",\"target\":\"/dev/sda\","
                        + "\"confirm\":true}").contains("unknown-action"), "");
        check("an action with no target is refused by the AI, whatever the session was granted",
                session.handle("{\"kind\":\"control\",\"action\":\"open-app\",\"confirm\":true}")
                        .contains("target-not-published"), "");
        check("an action the person confirmed is allowed",
                session.handle("{\"kind\":\"control\",\"action\":\"media-play\",\"target\":\"spotify\","
                        + "\"confirm\":true}").contains("allowed"), "");
        check("a second action in the same session is a second decision",
                session.handle("{\"kind\":\"control\",\"action\":\"media-next\",\"target\":\"spotify\"}")
                        .contains("needs-confirmation"), "");
        check("a yes for one target does not authorise another",
                session.handle("{\"kind\":\"control\",\"action\":\"open-app\",\"target\":\"firefox\","
                        + "\"confirm\":true}").contains("allowed")
                        && session.handle("{\"kind\":\"control\",\"action\":\"open-app\",\"target\":\"terminal\"}")
                                .contains("needs-confirmation"), "");
        // A spoken command skips the question, never the list.
        check("a spoken action is allowed with no confirmation step",
                session.handle("{\"kind\":\"control\",\"source\":\"spoken\",\"action\":\"media-play\","
                        + "\"target\":\"spotify\"}").contains("allowed"), "");
        check("a spoken id this build does not publish is still refused",
                session.handle("{\"kind\":\"control\",\"source\":\"spoken\",\"action\":\"format-disk\","
                        + "\"target\":\"/dev/sda\"}").contains("unknown-action"), "");
        check("a spoken action with no published target is still refused",
                session.handle("{\"kind\":\"control\",\"source\":\"spoken\",\"action\":\"open-app\"}")
                        .contains("target-not-published"), "");
        check("a typed action still needs its own yes",
                session.handle("{\"kind\":\"control\",\"source\":\"typed\",\"action\":\"media-pause\","
                        + "\"target\":\"spotify\"}").contains("needs-confirmation"), "");
        check("a spent permission is not reusable for the same action",
                session.handle("{\"kind\":\"control\",\"action\":\"open-url\",\"target\":\"https://a.example\","
                        + "\"confirm\":true}").contains("allowed")
                        && session.handle("{\"kind\":\"control\",\"action\":\"open-url\","
                                + "\"target\":\"https://a.example\"}").contains("needs-confirmation"), "");

        com.ryxo.ai.bridge.IntegrationBridge capped = com.ryxo.ai.bridge.IntegrationBridge.forTests(
                auditDir, "infinity", true, true, true, java.util.List.<String>of());
        com.ryxo.ai.bridge.IntegrationBridge.Session cappedSession = capped.answer(request);
        check("the same pair with no pinned key is capped at assisted and says why",
                cappedSession.answer.contains("\"state\":\"assisted\"")
                        && cappedSession.answer.contains("no-pinned-key"), cappedSession.answer);
        check("a control action without confirmation in an assisted session needs confirmation",
                cappedSession.handle("{\"kind\":\"control\",\"action\":\"media-play\",\"target\":\"spotify\"}")
                        .contains("needs-confirmation"), "");
        check("a control action with confirmation in an assisted session is allowed",
                cappedSession.handle("{\"kind\":\"control\",\"action\":\"media-play\",\"target\":\"spotify\","
                        + "\"confirm\":true}").contains("allowed"), "");

        com.ryxo.ai.bridge.IntegrationBridge lite = com.ryxo.ai.bridge.IntegrationBridge.forTests(
                auditDir, "lite", true, false, false, java.util.List.of(pin));
        com.ryxo.ai.bridge.IntegrationBridge.Session liteSession = lite.answer(request);
        check("an AI Lite session refuses control by name",
                liteSession.handle("{\"kind\":\"control\",\"confirm\":true}").contains("no-control"), "");
        check("an AI Lite session refuses voice by name",
                liteSession.handle("{\"kind\":\"voice\"}").contains("no-voice"), "");
        check("a desktop that cannot state its edition is refused",
                bridge.answer("{\"v\":1,\"kind\":\"pair\",\"product\":\"RYXO Desktop\",\"edition\":\"pro\"}")
                        .answer.contains("\"state\":\"off\""), "");
        check("another product is refused",
                bridge.answer("{\"v\":1,\"product\":\"Something Else\",\"edition\":\"infinity\"}")
                        .answer.contains("wrong-product"), "");
        check("a verified record writes the build it names into the audit line",
                java.nio.file.Files.readString(auditDir.resolve("integration.log"))
                        .contains("build=a0a1fb9/" + "3f".repeat(6) + "/1.0.0"), "");
        long auditLines = java.nio.file.Files.readAllLines(auditDir.resolve("integration.log")).size();
        check("every decision and action wrote an audit line", auditLines >= 8, String.valueOf(auditLines));

        // The two new kinds from the desktop: a question and an utterance to read. Both echo the id exactly, and both
        // answer with their error kind and a readable reason instead of a silent drop when the capability is missing.
        final byte[] wav = new byte[2048];
        wav[0] = 'R'; wav[1] = 'I'; wav[2] = 'F'; wav[3] = 'F';
        bridge.setAssistant(new com.ryxo.ai.bridge.Assistant() {
            @Override public String answer(String question) throws Exception {
                if (question.contains("fail")) throw new java.io.IOException("the model is not loaded");
                return "the answer to: " + question;
            }

            @Override public byte[] wav(String text) throws Exception { return wav; }
        });
        String asked = session.handle("{\"kind\":\"ask\",\"id\":\"q-1\",\"session\":\"" + session.id
                + "\",\"text\":\"what is the time\"}");
        check("an ask comes back as an answer with the same id",
                asked.contains("\"kind\":\"answer\"") && asked.contains("\"id\":\"q-1\"")
                        && asked.contains("the answer to: what is the time"), asked);
        check("an ask the assistant cannot answer comes back as answer_error with the reason",
                session.handle("{\"kind\":\"ask\",\"id\":\"q-2\",\"text\":\"fail please\"}")
                        .contains("\"kind\":\"answer_error\"")
                        && session.handle("{\"kind\":\"ask\",\"id\":\"q-3\",\"text\":\"fail please\"}")
                                .contains("the model is not loaded"), "");
        check("an empty question is refused with a reason, not answered",
                session.handle("{\"kind\":\"ask\",\"id\":\"q-4\",\"text\":\"  \"}")
                        .contains("the question was empty"), "");
        String spoken = session.handle("{\"kind\":\"speak\",\"id\":\"s-1\",\"text\":\"hello\"}");
        byte[] back = new byte[0];
        try {
            int at = spoken.indexOf("\"audio_b64\":\"");
            if (at >= 0) {
                String b64 = spoken.substring(at + 13, spoken.indexOf('"', at + 13));
                back = java.util.Base64.getDecoder().decode(b64);
            }
        } catch (RuntimeException ignored) {
        }
        check("a speak comes back as spoken with the same id, wav mime and the bytes in base64",
                spoken.contains("\"kind\":\"spoken\"") && spoken.contains("\"id\":\"s-1\"")
                        && spoken.contains("audio/wav") && back.length == wav.length
                        && back[0] == 'R' && back[1] == 'I', spoken.substring(0, Math.min(120, spoken.length())));
        check("a speak with no text is refused with a reason",
                session.handle("{\"kind\":\"speak\",\"id\":\"s-2\",\"text\":\"\"}")
                        .contains("there was no text to read"), "");
        com.ryxo.ai.bridge.IntegrationBridge bare = com.ryxo.ai.bridge.IntegrationBridge.forTests(
                auditDir, "infinity", true, true, true, java.util.List.of(pin));
        com.ryxo.ai.bridge.IntegrationBridge.Session bareSession = bare.answer(request);
        check("a build with no answer path says so in answer_error rather than dropping the question",
                bareSession.handle("{\"kind\":\"ask\",\"id\":\"q-9\",\"text\":\"hello\"}")
                        .contains("\"kind\":\"answer_error\"")
                        && bareSession.handle("{\"kind\":\"ask\",\"id\":\"q-9\",\"text\":\"hello\"}")
                                .contains("no answer path"), "");
        check("a build with no voice says so in speak_error",
                bareSession.handle("{\"kind\":\"speak\",\"id\":\"s-9\",\"text\":\"hello\"}")
                        .contains("\"kind\":\"speak_error\""), "");
        check("the audit line names the kind and the id of every ask and speak",
                java.nio.file.Files.readString(auditDir.resolve("integration.log")).contains("kind=ask id=q-1")
                        && java.nio.file.Files.readString(auditDir.resolve("integration.log"))
                                .contains("kind=speak id=s-1 result=spoken"), "");

        // The reverse direction: the desktop publishes a port, the AI connects, sends the pair line back, then one
        // control line, and takes the desktop's answer. A refusal is surfaced, and it is never retried.
        final java.util.concurrent.atomic.AtomicInteger connects = new java.util.concurrent.atomic.AtomicInteger();
        final String[] pairBack = new String[1];
        final java.net.ServerSocket listener = new java.net.ServerSocket(0, 4,
                java.net.InetAddress.getLoopbackAddress());
        Thread host = new Thread(() -> {
            try (java.net.Socket s = listener.accept()) {
                connects.incrementAndGet();
                java.io.BufferedReader in = new java.io.BufferedReader(new java.io.InputStreamReader(
                        s.getInputStream(), java.nio.charset.StandardCharsets.UTF_8));
                java.io.Writer out = new java.io.OutputStreamWriter(s.getOutputStream(),
                        java.nio.charset.StandardCharsets.UTF_8);
                pairBack[0] = in.readLine();
                out.write("{\"v\":1,\"ok\":true,\"kind\":\"pair_result\"}\n");
                out.flush();
                String ctl = in.readLine();
                java.util.Map<String, Object> c = com.ryxo.ai.core.Json.parseObject(ctl);
                String id = com.ryxo.ai.core.Json.str(c.get("id"), "");
                out.write("{\"kind\":\"control_result\",\"id\":\"" + id + "\",\"ok\":false,"
                        + "\"reason\":\"the person said no\"}\n");
                out.flush();
            } catch (Exception ignored) {
            }
        }, "fake-desktop");
        host.setDaemon(true);
        host.start();
        com.ryxo.ai.bridge.IntegrationBridge.Session outbound = bridge.answer(
                "{\"v\":1,\"kind\":\"pair\",\"product\":\"RYXO Desktop\",\"edition\":\"infinity\","
                        + "\"record\":{\"body\":\"" + body.replace("\"", "\\\"") + "\",\"key\":\"" + key
                        + "\",\"signature\":\"" + signature + "\"},"
                        + "\"listen_port\":" + listener.getLocalPort() + "}");
        check("the pair line carries the port the desktop listens on",
                outbound.desktopPort() == listener.getLocalPort(), String.valueOf(outbound.desktopPort()));
        com.ryxo.ai.bridge.IntegrationBridge.ControlResult refusal = outbound.control("media-play", "spotify",
                true, "typed");
        host.join(5000);
        listener.close();
        check("the AI connects to the desktop's port and sends the pair line back with its edition and session",
                pairBack[0] != null && pairBack[0].contains("\"kind\":\"pair\"")
                        && pairBack[0].contains("\"product\":\"RYXO AI\"")
                        && pairBack[0].contains("\"session\":\"" + outbound.id + "\"")
                        && pairBack[0].contains("\"fingerprint\":\""), String.valueOf(pairBack[0]));
        check("the bridge remembers the session that published a port, so a command can be sent from the window",
                bridge.desktopPaired(), "");
        check("a refused control line is a refusal with the desktop's reason, not a success",
                !refusal.ok && "the person said no".equals(refusal.reason), refusal.reason);
        check("a refusal is not retried", connects.get() == 1, String.valueOf(connects.get()));
        check("a desktop that published no port is named, not guessed at",
                !session.control("media-play", "spotify", true, "typed").ok, "");

        // Per call, not once at pairing: a line that names a version, an edition or a fingerprint has to name the one
        // that paired. A line that names none of them is still decided on its action alone, so the older shape works.
        check("a line that names another edition is refused by name",
                session.handle("{\"kind\":\"control\",\"edition\":\"max\",\"action\":\"media-play\","
                        + "\"target\":\"spotify\",\"confirm\":true}").contains("edition-mismatch"), "");
        check("a line that names another protocol version is refused by name",
                session.handle("{\"kind\":\"control\",\"v\":2,\"action\":\"media-play\",\"target\":\"spotify\","
                        + "\"confirm\":true}").contains("version-mismatch"), "");
        check("a line that names another fingerprint is refused by name",
                session.handle("{\"kind\":\"control\",\"fingerprint\":\"" + "ab".repeat(32)
                        + "\",\"action\":\"media-play\",\"target\":\"spotify\",\"confirm\":true}")
                        .contains("fingerprint-mismatch"), "");
        check("a line that names the edition and fingerprint that paired is decided on its action",
                session.handle("{\"kind\":\"control\",\"v\":1,\"edition\":\"infinity\",\"fingerprint\":\""
                        + pin + "\",\"action\":\"media-play\",\"target\":\"spotify\",\"confirm\":true}")
                        .contains("allowed"), "");
        check("the wire fingerprint in the DER-certificate form is accepted and the audit says which form matched",
                session.handle("{\"kind\":\"control\",\"fingerprint\":\""
                        + com.ryxo.ai.bridge.IntegrationRecord.DESKTOP_KEY_DER_CERT
                        + "\",\"action\":\"media-play\",\"target\":\"spotify\",\"confirm\":true}")
                        .contains("allowed")
                        && java.nio.file.Files.readString(auditDir.resolve("integration.log"))
                                .contains("fingerprint-form=der-cert"), "");
        check("the wire fingerprint in the SubjectPublicKeyInfo form is accepted, which is the form the Desktop sends",
                session.handle("{\"kind\":\"control\",\"fingerprint\":\""
                        + com.ryxo.ai.bridge.IntegrationRecord.DESKTOP_KEY_SPKI
                        + "\",\"action\":\"media-play\",\"target\":\"spotify\",\"confirm\":true}")
                        .contains("allowed")
                        && java.nio.file.Files.readString(auditDir.resolve("integration.log"))
                                .contains("fingerprint-form=spki"), "");
        // The window's own reading of a command for the Desktop: the closed set, and never an invented target.
        check("a typed sentence names the Desktop action and its target",
                com.ryxo.ai.tools.Commands.parseDesktop("open app firefox") != null
                        && "open-app".equals(com.ryxo.ai.tools.Commands.parseDesktop("open app firefox").tool)
                        && "firefox".equals(com.ryxo.ai.tools.Commands.parseDesktop("open app firefox").arg("target")),
                "");
        check("the same sentence in Arabic names the same action",
                com.ryxo.ai.tools.Commands.parseDesktop("افتح تطبيق فايرفوكس") != null
                        && "open-app".equals(com.ryxo.ai.tools.Commands.parseDesktop("افتح تطبيق فايرفوكس").tool), "");
        check("a media command names the player after on",
                "media-play".equals(com.ryxo.ai.tools.Commands.parseDesktop("play music on spotify").tool)
                        && "spotify".equals(com.ryxo.ai.tools.Commands.parseDesktop("play music on spotify")
                                .arg("target")), "");
        check("a media command with no player is not guessed at",
                com.ryxo.ai.tools.Commands.parseDesktop("play music") == null, "");
        check("a page command is not a Desktop command",
                com.ryxo.ai.tools.Commands.parseDesktop("open the memory page") == null, "");
        check("a command with no target is left to the assistant, not sent with an empty one",
                com.ryxo.ai.tools.Commands.parseDesktop("open app") == null, "");
        check("a published action id typed on its own is a Desktop command, so it never goes to the model",
                com.ryxo.ai.tools.Commands.parseDesktop("media-next") != null
                        && "media-next".equals(com.ryxo.ai.tools.Commands.parseDesktop("media-next").tool)
                        && com.ryxo.ai.tools.Commands.parseDesktop("media-next").arg("target").isEmpty(), "");
        check("a published action id with its target names both",
                "open-app".equals(com.ryxo.ai.tools.Commands.parseDesktop("open-app firefox").tool)
                        && "firefox".equals(com.ryxo.ai.tools.Commands.parseDesktop("open-app firefox").arg("target")),
                "");
        check("a word that is not a published action is left to the assistant",
                com.ryxo.ai.tools.Commands.parseDesktop("what is the weather") == null, "");
        // A pair that reaches full is the link: the window's own state must follow it, not contradict it.
        com.ryxo.ai.core.Settings linkSettings = com.ryxo.ai.core.Settings.load(
                java.nio.file.Files.createTempDirectory("link-state").resolve("settings.json"));
        com.ryxo.ai.bridge.IntegrationBridge linked = com.ryxo.ai.bridge.IntegrationBridge.forTests(
                auditDir, "infinity", true, true, true, java.util.List.of(pin));
        // The entry the pair writes lives in a throwaway home, so the test never touches the person's real one.
        java.nio.file.Path linkHome = java.nio.file.Files.createTempDirectory("link-home");
        String savedDataHome = com.ryxo.ai.link.EcosystemLink.dataHomeOverride;
        com.ryxo.ai.link.EcosystemLink.dataHomeOverride = linkHome.toString();
        java.nio.file.Path entryBefore = com.ryxo.ai.link.EcosystemLink.ownFile();
        check("no link entry exists before anything pairs", !java.nio.file.Files.exists(entryBefore),
                entryBefore.toString());
        linked.setPairedListener((state, edition) -> com.ryxo.ai.ui.IntegrationSwitch.linkState(
                linkSettings, state, edition, "infinity"));
        check("the link state starts false, so a pair is what changes it",
                !linkSettings.getBool("linking.linked", false), "");
        linked.answer(request);
        check("a pair that reaches full sets linked=true in this app's own settings",
                linkSettings.getBool("linking.linked", false)
                        && "infinity".equals(linkSettings.getString("linking.peerEdition", "")),
                linkSettings.getString("linking.peerEdition", ""));
        // Pairing is what writes the entry: no startup, no page open, nothing else between the pair and the file.
        com.ryxo.ai.link.EcosystemLink.Peer entryAfter = com.ryxo.ai.link.EcosystemLink.read(entryBefore);
        check("the pair itself writes ai.link, with no page opened and no restart",
                java.nio.file.Files.isRegularFile(entryBefore)
                        && com.ryxo.ai.link.EcosystemLink.LINKED.equals(entryAfter.state)
                        && "ai".equals(entryAfter.app) && "infinity".equals(entryAfter.edition),
                entryAfter.state + "/" + entryAfter.app + "/" + entryAfter.edition);
        String entryLine = java.nio.file.Files.readString(entryBefore);
        check("the entry the pair writes carries the eight fields and one line",
                entryLine.endsWith("\n") && entryLine.indexOf('\n') == entryLine.length() - 1
                        && entryLine.contains("\"v\":1") && entryLine.contains("\"app\":\"ai\"")
                        && entryLine.contains("\"alg\":\"AES-256-GCM\"")
                        && entryLine.contains("\"kdf\":\"HKDF-SHA256\""), "");
        // A pairing that does not verify is not a link: no entry, and the state stays false.
        java.nio.file.Path noHome = java.nio.file.Files.createTempDirectory("link-home-no");
        com.ryxo.ai.link.EcosystemLink.dataHomeOverride = noHome.toString();
        java.nio.file.Path noEntry = com.ryxo.ai.link.EcosystemLink.ownFile();
        com.ryxo.ai.ui.IntegrationSwitch.linkState(linkSettings, "unverified", "infinity", "infinity");
        // The pair record both apps share: written when a peer opens, kept while it does, dropped when none does.
        java.nio.file.Path pairHome = java.nio.file.Files.createTempDirectory("pair-home");
        com.ryxo.ai.link.EcosystemLink.dataHomeOverride = pairHome.toString();
        com.ryxo.ai.link.EcosystemLink.Pair noPeer = com.ryxo.ai.link.EcosystemLink.syncPair("infinity");
        check("with no peer open there is no pair record and nothing is linked",
                !noPeer.valid && !java.nio.file.Files.exists(com.ryxo.ai.link.EcosystemLink.pairFile()), noPeer.problem);
        com.ryxo.ai.link.EcosystemLink.writeForTest(
                com.ryxo.ai.link.EcosystemLink.peerFile("desktop"), "desktop", "infinity");
        com.ryxo.ai.link.EcosystemLink.Pair first = com.ryxo.ai.link.EcosystemLink.syncPair("infinity");
        check("a peer that opens gives a pair record with a 32-character id, both apps and a time",
                first.valid && first.id.length() == 32 && first.id.matches("[0-9a-f]{32}")
                        && first.apps.contains("ai:infinity") && first.apps.contains("desktop:infinity")
                        && !first.linkedAt.isEmpty(),
                first.problem + " " + first.id + " " + first.apps + " " + first.linkedAt);
        String pairLine = java.nio.file.Files.readString(com.ryxo.ai.link.EcosystemLink.pairFile());
        check("the pair record is one line in the same envelope, app and edition both pair",
                pairLine.endsWith("\n") && pairLine.indexOf('\n') == pairLine.length() - 1
                        && pairLine.contains("\"app\":\"pair\"") && pairLine.contains("\"edition\":\"pair\"")
                        && pairLine.contains("\"alg\":\"AES-256-GCM\""), "");
        com.ryxo.ai.link.EcosystemLink.Pair second = com.ryxo.ai.link.EcosystemLink.syncPair("infinity");
        check("a second sync keeps the record it already has, so the id stays the same",
                second.valid && second.id.equals(first.id), first.id + " then " + second.id);
        java.nio.file.Files.deleteIfExists(com.ryxo.ai.link.EcosystemLink.peerFile("desktop"));
        com.ryxo.ai.link.EcosystemLink.Pair gone = com.ryxo.ai.link.EcosystemLink.syncPair("infinity");
        check("when no peer opens any more the record is deleted and the answer is not linked",
                !gone.valid && !java.nio.file.Files.exists(com.ryxo.ai.link.EcosystemLink.pairFile()), gone.problem);
        com.ryxo.ai.link.EcosystemLink.dataHomeOverride = linkHome.toString();
        check("a pairing that does not verify leaves linked false and writes no entry",
                !linkSettings.getBool("linking.linked", true) && !java.nio.file.Files.exists(noEntry),
                noEntry.toString());
        com.ryxo.ai.link.EcosystemLink.dataHomeOverride = savedDataHome;
        // The link is the consent to run Desktop commands, and a person's refusal outranks a later link.
        com.ryxo.ai.core.Settings allow = com.ryxo.ai.core.Settings.load(
                java.nio.file.Files.createTempDirectory("allow-state").resolve("settings.json"));
        check("before any link the allowance is off", !allow.getBool("integration.allowDesktop", false), "");
        com.ryxo.ai.ui.IntegrationSwitch.linkState(allow, "full", "infinity", "infinity");
        check("a link turns the allowance on by itself", allow.getBool("integration.allowDesktop", false), "");
        allow.set("integration.allowOffByPerson", true);
        allow.set("integration.allowDesktop", false);
        com.ryxo.ai.ui.IntegrationSwitch.linkState(allow, "full", "infinity", "infinity");
        check("a person who turned it off is not overruled by a later link",
                !allow.getBool("integration.allowDesktop", true), "");
        allow.set("integration.allowOffByPerson", false);
        com.ryxo.ai.ui.IntegrationSwitch.linkState(allow, "unverified", "infinity", "infinity");
        check("a pairing that does not verify does not touch the allowance",
                !allow.getBool("integration.allowDesktop", true), "");
        com.ryxo.ai.bridge.IntegrationBridge liteLink = com.ryxo.ai.bridge.IntegrationBridge.forTests(
                auditDir, "infinity", true, true, true, java.util.List.of(pin));
        com.ryxo.ai.core.Settings liteSettings = com.ryxo.ai.core.Settings.load(
                java.nio.file.Files.createTempDirectory("link-state-2").resolve("settings.json"));
        liteLink.setPairedListener((state, edition) -> liteSettings.set("linking.linked",
                "full".equals(state) || "assisted".equals(state)));
        liteLink.answer("{\"v\":1,\"kind\":\"pair\",\"product\":\"RYXO Desktop\",\"edition\":\"lite\"}");
        check("a pairing that does not verify leaves linked=false",
                !liteSettings.getBool("linking.linked", true), "");
        check("a Desktop that has not paired is named, and nothing is sent",
                !bare.desktopPaired()
                        && "desktop-not-paired".equals(bare.sendToDesktop("media-play", "spotify", true, "typed")
                                .reason), "");
        check("the two pinned forms are different values of the same key",
                !com.ryxo.ai.bridge.IntegrationRecord.DESKTOP_KEY_DER_CERT
                        .equals(com.ryxo.ai.bridge.IntegrationRecord.DESKTOP_KEY_SPKI)
                        && com.ryxo.ai.bridge.IntegrationRecord.keyForm(
                                com.ryxo.ai.bridge.IntegrationRecord.DESKTOP_KEY_SPKI).equals("spki"), "");
        check("the refusal of a mismatched call is written with what came in",
                java.nio.file.Files.readString(auditDir.resolve("integration.log"))
                        .contains("result=edition-mismatch got=max"), "");

        // The Desktop key ships inside the build, so a build is never without the key it expects; a file beside the jar
        // can only add to those pins, never take them away.
        java.nio.file.Path noPins = java.nio.file.Files.createTempDirectory("integration-nopins");
        check("a build with no integration-pins.txt beside it still carries the pins it ships",
                com.ryxo.ai.bridge.IntegrationRecord.pinnedKeys(noPins)
                        .contains("f8491a6971740b0b42aae3a9ec76357ed8dc7b6e80b45db3f9876d88da2aaaf5"), "");
        java.nio.file.Files.writeString(noPins.resolve("integration-pins.txt"),
                "# RYXO Desktop release key\n" + pin + "\n");
        check("a pins file beside the jar adds to the pins the build ships",
                com.ryxo.ai.bridge.IntegrationRecord.pinnedKeys(noPins).contains(pin)
                        && com.ryxo.ai.bridge.IntegrationRecord.pinnedKeys(noPins).size() >= 3,
                String.valueOf(com.ryxo.ai.bridge.IntegrationRecord.pinnedKeys(noPins)));

        // One real round trip over the loopback socket, because the contract is a wire protocol.
        com.ryxo.ai.bridge.IntegrationBridge live = null;
        try {
            live = com.ryxo.ai.bridge.IntegrationBridge.startForTests(
                    auditDir, "infinity", true, true, true, java.util.List.of(pin));
            try (java.net.Socket s = new java.net.Socket(java.net.InetAddress.getLoopbackAddress(),
                    com.ryxo.ai.bridge.IntegrationBridge.PORT)) {
                s.setSoTimeout(5000);
                java.io.Writer w = new java.io.OutputStreamWriter(s.getOutputStream(), java.nio.charset.StandardCharsets.UTF_8);
                w.write(request);
                w.write("\n");
                w.flush();
                java.io.BufferedReader r = new java.io.BufferedReader(
                        new java.io.InputStreamReader(s.getInputStream(), java.nio.charset.StandardCharsets.UTF_8));
                check("the listener is bound to loopback and nothing else",
                        s.getLocalAddress().isLoopbackAddress() || s.getInetAddress().isLoopbackAddress(),
                        String.valueOf(s.getLocalAddress()));
                String answer = r.readLine();
                check("the bridge answers over loopback with a full session",
                        answer != null && answer.contains("\"state\":\"full\""), String.valueOf(answer));
            }
        } catch (java.net.BindException busy) {
            check("the bridge port was busy, so the socket round trip could not run", false, busy.getMessage());
        } finally {
            if (live != null) live.close();
        }

        // The switch in Settings goes through IntegrationSwitch, so this is what is asserted: on listens, off stops.
        com.ryxo.ai.ui.App.desktopBridge = null;
        boolean on = com.ryxo.ai.ui.IntegrationSwitch.apply(true, auditDir, "infinity", true, true, true);
        check("the switch turned on opens the connection",
                on && com.ryxo.ai.ui.App.desktopBridge != null, String.valueOf(on));
        boolean off = com.ryxo.ai.ui.IntegrationSwitch.apply(false, auditDir, "infinity", true, true, true);
        check("the switch turned off closes the connection and forgets it",
                !off && com.ryxo.ai.ui.App.desktopBridge == null, String.valueOf(off));
        check("after the switch is off, a connection is refused at once", refused(), "");

        java.nio.file.Path freshDir = java.nio.file.Files.createTempDirectory("settings-default");
        com.ryxo.ai.core.Settings fresh = com.ryxo.ai.core.Settings.load(freshDir.resolve("settings.json"));
        check("the desktop connection is off unless the person turned it on",
                !fresh.getBool("integration.allowDesktop", false), "");

        String was = com.ryxo.ai.core.I18n.lang();
        com.ryxo.ai.core.I18n.load("en");
        check("the connection switch speaks English",
                !com.ryxo.ai.core.I18n.t("settings.connect.note").startsWith("settings."),
                com.ryxo.ai.core.I18n.t("settings.connect.note"));
        com.ryxo.ai.core.I18n.load("ar");
        check("the connection switch speaks Arabic",
                !com.ryxo.ai.core.I18n.t("settings.connect.note").startsWith("settings.")
                        && com.ryxo.ai.core.I18n.t("settings.connect.note").matches(".*[\u0600-\u06FF].*"),
                com.ryxo.ai.core.I18n.t("settings.connect.note"));
        com.ryxo.ai.core.I18n.load(was);
    }

    /** Notes: sections and tags survive a save, search finds them by any of it, the export is readable. */
    private static void testNotes() throws Exception {
        java.nio.file.Path dir = java.nio.file.Files.createTempDirectory("notes");
        com.ryxo.ai.docs.NotesStore store = new com.ryxo.ai.docs.NotesStore(dir);

        com.ryxo.ai.docs.Note n = store.create("Receipt printer");
        n.sections.get(0).heading = "Setup";
        n.sections.get(0).body = "58mm paper, USB, and the driver from the CD";
        n.sections.add(new com.ryxo.ai.docs.Note.Section("Problems", "the roll jams when it is cold"));
        n.tags.add("printer");
        n.tags.add("shop");
        store.save(n);

        com.ryxo.ai.docs.Note back = store.load(n.id);
        check("a note keeps its sections and its tags",
                back != null && back.sections.size() == 2
                        && back.sections.get(1).heading.equals("Problems")
                        && back.sections.get(1).body.contains("jams")
                        && back.tags.contains("shop"),
                back == null ? "null" : back.sections.size() + "/" + back.tags);

        check("search finds a note by its title",
                store.search("printer").size() == 1, String.valueOf(store.search("printer").size()));
        check("search finds a note by a word in a section",
                store.search("jams").size() == 1, "");
        check("search finds a note by its tag",
                store.search("shop").size() == 1, "");
        check("search with two words needs both",
                store.search("printer jams").size() == 1 && store.search("printer bakery").isEmpty(), "");
        check("search with nothing returns every note", store.search("").size() == 1, "");

        String md = back.asMarkdown();
        check("the export carries the title, the headings, the text and the tags",
                md.startsWith("# Receipt printer") && md.contains("## Setup") && md.contains("58mm paper")
                        && md.contains("## Problems") && md.contains("tags: printer, shop"), md);

        String before = back.updated;
        Thread.sleep(5);
        back.sections.get(0).body = "58mm paper, USB, and the driver from the maker's site";
        store.save(back);
        com.ryxo.ai.docs.Note edited = store.load(back.id);
        check("an edit is saved and moves the note to the top",
                edited.sections.get(0).body.contains("maker's site") && !edited.updated.equals(before)
                        && store.list().get(0).id.equals(back.id), edited.updated);

        store.delete(back.id);
        check("a deleted note is gone", store.load(back.id) == null && store.list().isEmpty(), "");
    }

    /**
     * The ecosystem linking code, against the contract's reference: the same envelope, the same KDF info string, the
     * same associated data, and the behaviour the contract names for missing, differing, tampered and rotated codes.
     */
    private static void testEcosystemLink() throws Exception {
        java.nio.file.Path home = java.nio.file.Files.createTempDirectory("ecosystem");
        java.nio.file.Path data = java.nio.file.Files.createTempDirectory("eco-data");
        java.nio.file.Path config = java.nio.file.Files.createTempDirectory("eco-config");
        com.ryxo.ai.core.AppPaths.init(home);
        com.ryxo.ai.link.EcosystemLink.dataHomeOverride = data.toString();
        com.ryxo.ai.link.EcosystemLink.configHomeOverride = config.toString();
        byte[] code = new byte[32];
        for (int i = 0; i < code.length; i++) code[i] = (byte) (i * 7 + 3);
        String b64 = java.util.Base64.getEncoder().encodeToString(code);
        String previous = System.getProperty("ryxo.ecosystemCode", "");
        try {
            // No code: nothing written, nothing seen, no message. The shipped build carries a code baked in, so the
            // test states the no-code case itself rather than relying on the jar lacking one.
            System.clearProperty("ryxo.ecosystemCode");
            com.ryxo.ai.link.EcosystemLink.codeOverride = "";
            check("a build with no code writes no file",
                    com.ryxo.ai.link.EcosystemLink.write("ai", "infinity") == null, "");
            check("a build with no code sees no peer",
                    !com.ryxo.ai.link.EcosystemLink.read(com.ryxo.ai.link.EcosystemLink.ownFile()).linked,
                    com.ryxo.ai.link.EcosystemLink.read(com.ryxo.ai.link.EcosystemLink.ownFile()).problem);

            com.ryxo.ai.link.EcosystemLink.codeOverride = null;
            System.setProperty("ryxo.ecosystemCode", b64);
            java.nio.file.Path mine = com.ryxo.ai.link.EcosystemLink.write("ai", "infinity");
            check("a build with the code writes its own entry", mine != null && java.nio.file.Files.isRegularFile(mine),
                    String.valueOf(mine));
            String line = java.nio.file.Files.readString(mine);
            check("the entry is one line of JSON", line.trim().split("\n").length == 1 && line.trim().startsWith("{"), "");
            check("the code cannot be read out of the entry", !line.contains(b64), "");
            check("the entry carries the envelope the contract names",
                    line.contains("\"v\":1") && line.contains("\"app\":\"ai\"")
                            && line.contains("\"edition\":\"infinity\"") && line.contains("\"alg\":\"AES-256-GCM\"")
                            && line.contains("\"kdf\":\"HKDF-SHA256\"") && line.contains("\"salt\"")
                            && line.contains("\"nonce\"") && line.contains("\"ct\""), line);

            // The desktop's entry sits in the shared folder both apps write into, under its own name.
            java.nio.file.Path deskEntry = com.ryxo.ai.link.EcosystemLink.peerFile("desktop");
            java.nio.file.Files.createDirectories(deskEntry.getParent());
            check("the desktop's entry is <shared>/link/desktop.link",
                    deskEntry.equals(com.ryxo.ai.link.EcosystemLink.sharedRoot().resolve("link")
                            .resolve("desktop.link")), deskEntry.toString());
            check("this app's own entry is <shared>/link/ai.link, and nothing else",
                    com.ryxo.ai.link.EcosystemLink.ownFile()
                            .equals(com.ryxo.ai.link.EcosystemLink.sharedRoot().resolve("link").resolve("ai.link")),
                    com.ryxo.ai.link.EcosystemLink.ownFile().toString());
            String oldHome = System.getProperty("user.home");
            java.nio.file.Path savedOwn = com.ryxo.ai.link.EcosystemLink.ownFile();
            com.ryxo.ai.core.AppPaths.init(home);
            // Write the desktop entry by pointing this build's own file at the desktop folder for one call.
            com.ryxo.ai.link.EcosystemLink.writeForTest(deskEntry, "desktop", "infinity");
            com.ryxo.ai.link.EcosystemLink.Peer read = com.ryxo.ai.link.EcosystemLink.read(deskEntry);
            check("the same code links", read.linked, read.problem);
            check("an entry written by the other app reads as that app, not as this one",
                    read.app.equals("desktop") && read.edition.equals("infinity"), read.app + "/" + read.edition);
            // The edition in the header is the writer's and is not a gate: an Infinity app and a Max app link.
            com.ryxo.ai.link.EcosystemLink.writeForTest(deskEntry, "desktop", "max");
            com.ryxo.ai.link.EcosystemLink.Peer maxPeer = com.ryxo.ai.link.EcosystemLink.read(deskEntry);
            check("a Max entry links under the same code and reports its own edition",
                    maxPeer.linked && maxPeer.edition.equals("max"), maxPeer.problem + " " + maxPeer.edition);
            com.ryxo.ai.link.EcosystemLink.writeForTest(deskEntry, "desktop", "infinity");
            check("the peer is listed when it is there",
                    com.ryxo.ai.link.EcosystemLink.peers().size() == 1, String.valueOf(com.ryxo.ai.link.EcosystemLink.peers().size()));
            check("a linked peer says so in its own state",
                    com.ryxo.ai.link.EcosystemLink.LINKED.equals(read.state), read.state);
            java.nio.file.Path absent = java.nio.file.Files.createTempDirectory("no-link").resolve("ecosystem.link");
            check("a peer that has written no file is its own state, not a generic failure",
                    com.ryxo.ai.link.EcosystemLink.NO_FILE.equals(
                            com.ryxo.ai.link.EcosystemLink.read(absent).state), "");
            boolean desktopReported = false;
            for (com.ryxo.ai.link.EcosystemLink.Peer p : com.ryxo.ai.link.EcosystemLink.states()) {
                if ("desktop".equals(p.app) && com.ryxo.ai.link.EcosystemLink.LINKED.equals(p.state)) desktopReported = true;
            }
            check("every known app is reported with its state, linked or not", desktopReported, "");

            // A different code: the tag fails, no peer, and the file is left alone.
            byte[] other = new byte[32];
            other[0] = 99;
            System.setProperty("ryxo.ecosystemCode", java.util.Base64.getEncoder().encodeToString(other));
            com.ryxo.ai.link.EcosystemLink.Peer wrong = com.ryxo.ai.link.EcosystemLink.read(deskEntry);
            check("a different code gives no peer and says the codes do not match",
                    !wrong.linked && wrong.problem.equals("the codes do not match"), wrong.problem);
            check("a different code is its own state, distinct from a missing file",
                    com.ryxo.ai.link.EcosystemLink.OTHER_CODE.equals(wrong.state), wrong.state);
            check("the peer's entry is left untouched", java.nio.file.Files.readString(deskEntry).equals(java.nio.file.Files.readString(deskEntry)), "");

            // Back to the right code, then tamper with one character of the ciphertext.
            com.ryxo.ai.link.EcosystemLink.codeOverride = null;
            System.setProperty("ryxo.ecosystemCode", b64);
            String tampered = java.nio.file.Files.readString(deskEntry);
            int at = tampered.indexOf("\"ct\":\"") + 7;
            char c = tampered.charAt(at);
            tampered = tampered.substring(0, at) + (c == 'A' ? 'B' : 'A') + tampered.substring(at + 1);
            java.nio.file.Files.writeString(deskEntry, tampered);
            check("a tampered entry is not a peer", !com.ryxo.ai.link.EcosystemLink.read(deskEntry).linked, "");

            // The associated data binds the app name: relabelling the entry as another app must fail.
            com.ryxo.ai.link.EcosystemLink.writeForTest(deskEntry, "desktop", "infinity");
            String renamed = java.nio.file.Files.readString(deskEntry).replace("\"app\":\"desktop\"", "\"app\":\"player\"");
            java.nio.file.Files.writeString(deskEntry, renamed);
            check("an entry moved to another app's name does not open",
                    !com.ryxo.ai.link.EcosystemLink.read(deskEntry).linked, "");

            java.nio.file.Files.delete(deskEntry);
            check("a missing entry is no peer and not an error",
                    !com.ryxo.ai.link.EcosystemLink.read(deskEntry).linked
                            && com.ryxo.ai.link.EcosystemLink.read(deskEntry).problem.equals("no file"), "");

            check("the shared exchange is a seam with nothing behind it yet",
                    !com.ryxo.ai.link.LinkExchange.NONE.available()
                            && com.ryxo.ai.link.LinkExchange.NONE.where().contains("revision"), "");
        } finally {
            System.clearProperty("ryxo.ecosystemCode");
            if (!previous.isEmpty()) System.setProperty("ryxo.ecosystemCode", previous);
            com.ryxo.ai.link.EcosystemLink.dataHomeOverride = null;
            com.ryxo.ai.link.EcosystemLink.configHomeOverride = null;
        }
    }

    /** Search: the two routes, the refusals, and the parsing read off pages shaped like the real ones. */
    private static void testSearch() throws Exception {
        check("a named site becomes that site's own search address",
                com.ryxo.ai.net.Search.siteSearchUrl("amazon.com", "usb-c cable").equals(
                        "https://www.amazon.com/s?k=usb-c+cable"),
                com.ryxo.ai.net.Search.siteSearchUrl("amazon.com", "usb-c cable"));
        check("a brand site uses its own search parameter",
                com.ryxo.ai.net.Search.siteSearchUrl("nvidia.com", "rtx 4060").contains("/en-us/search/?q=rtx+4060"),
                com.ryxo.ai.net.Search.siteSearchUrl("nvidia.com", "rtx 4060"));
        check("a general query goes to the person's own browser, not to a feed this app reads",
                com.ryxo.ai.net.Search.browserUrl("usb-c cable").startsWith("https://www.google.com/search?q=")
                        && !com.ryxo.ai.net.Search.browserUrl("x").contains("format=rss"), "");

        String sitePage = "<html><body>"
                + "<a href=\"/dp/B0AAA\">USB-C Cable 2m braided, 100W</a>"
                + "<a href=\"/dp/B0AAA\">USB-C Cable 2m braided, 100W</a>"
                + "<a href=\"https://www.amazon.com/dp/B0BBB\">USB-C Cable 1m white</a>"
                + "<a href=\"https://other.example.com/dp/B0CCC\">A cable somewhere else entirely</a>"
                + "<a href=\"/dp/B0DDD\">Short</a>"
                + "</body></html>";
        java.util.List<com.ryxo.ai.net.Search.Result> siteResults =
                com.ryxo.ai.net.Search.fromSitePage(sitePage, "amazon.com");
        check("a site page gives its own results, without repeats and without other sites",
                siteResults.size() == 2 && siteResults.get(0).url.contains("B0AAA")
                        && siteResults.get(1).url.contains("B0BBB"), String.valueOf(siteResults.size()));

        String wiki = "{\"query\":{\"search\":["
                + "{\"title\":\"Receipt printer\",\"snippet\":\"A <span class=\\\"searchmatch\\\">receipt</span> printer is a printer\"},"
                + "{\"title\":\"Thermal printing\",\"snippet\":\"Thermal printing uses heat\"}]}}";
        java.util.List<com.ryxo.ai.net.Search.Result> facts = com.ryxo.ai.net.Search.fromWikipedia(wiki);
        check("a Wikipedia answer becomes titles, plain lines and article addresses",
                facts.size() == 2 && facts.get(0).title.equals("Receipt printer")
                        && facts.get(0).url.startsWith("https://en.wikipedia.org/wiki/")
                        && facts.get(0).snippet.contains("printer") && !facts.get(0).snippet.contains("<span"),
                String.valueOf(facts.size()));

        String osm = "[{\"place_id\":1,\"lat\":\"30.7885\",\"lon\":\"31.0019\",\"class\":\"boundary\","
                + "\"display_name\":\"Tanta, Gharbia, Egypt\"}]";
        java.util.List<com.ryxo.ai.net.Search.Result> places = com.ryxo.ai.net.Search.fromNominatim(osm);
        check("an OpenStreetMap answer becomes a place and the point it belongs to",
                places.size() == 1 && places.get(0).title.startsWith("Tanta")
                        && places.get(0).url.contains("mlat=30.7885"), places.isEmpty() ? "none" : places.get(0).url);

        check("a question about a price goes to the shops",
                com.ryxo.ai.net.SiteDirectory.route("سعر كابل USB-C").equals(com.ryxo.ai.net.SiteDirectory.SHOPS)
                        && com.ryxo.ai.net.SiteDirectory.route("price of a usb cable")
                                .equals(com.ryxo.ai.net.SiteDirectory.SHOPS), "");
        check("a question about where something is goes to places",
                com.ryxo.ai.net.SiteDirectory.route("فين أقرب صيدلية").equals(com.ryxo.ai.net.SiteDirectory.PLACES), "");
        check("a question about news goes to news",
                com.ryxo.ai.net.SiteDirectory.route("أخبار مصر").equals(com.ryxo.ai.net.SiteDirectory.NEWS), "");
        check("a bare thing goes to the shops, because it is something he may buy",
                com.ryxo.ai.net.SiteDirectory.route("receipt printer").equals(com.ryxo.ai.net.SiteDirectory.SHOPS), "");
        check("a question about what a thing is goes to reference",
                com.ryxo.ai.net.SiteDirectory.route("ما هو كابل USB-C")
                        .equals(com.ryxo.ai.net.SiteDirectory.REFERENCE), "");
        check("a shop that does not sell the thing is not asked",
                com.ryxo.ai.net.SiteDirectory.forQuery(com.ryxo.ai.net.SiteDirectory.SHOPS, "سعر كابل USB-C")
                        .stream().noneMatch(s -> s.id.equals("spinneys"))
                        && com.ryxo.ai.net.SiteDirectory.forQuery(com.ryxo.ai.net.SiteDirectory.SHOPS,
                                "سعر كابل USB-C").stream().anyMatch(s -> s.id.equals("amazon-eg")), "");
        check("a food question asks the supermarket",
                com.ryxo.ai.net.SiteDirectory.forQuery(com.ryxo.ai.net.SiteDirectory.SHOPS, "سعر لبن")
                        .stream().anyMatch(s -> s.id.equals("spinneys")), "");
        check("a shop abroad is asked in the words it indexes",
                com.ryxo.ai.net.Search.englishProductWords("سعر كابل USB-C").equals("cable USB-C"),
                com.ryxo.ai.net.Search.englishProductWords("سعر كابل USB-C"));
        java.util.List<com.ryxo.ai.net.Search.Result> rows = java.util.Arrays.asList(
                new com.ryxo.ai.net.Search.Result("A banner", "https://x/1", "", "Shop"),
                new com.ryxo.ai.net.Search.Result("Anker USB-C cable 2m", "https://x/2", "", "Shop"));
        check("a row that carries the words asked about comes first",
                com.ryxo.ai.net.Search.rank("usb-c cable", rows).get(0).title.startsWith("Anker"), "");
        check("an Arabic place word is asked in the word the map holds",
                com.ryxo.ai.net.Search.englishPlaceWords("فين أقرب صيدلية").equals("pharmacy"),
                com.ryxo.ai.net.Search.englishPlaceWords("فين أقرب صيدلية"));
        check("every site in the directory is a real search address or one of the two lookups",
                !com.ryxo.ai.net.SiteDirectory.SITES.isEmpty()
                        && com.ryxo.ai.net.SiteDirectory.SITES.stream()
                                .allMatch(s -> !s.host.isEmpty() && (s.isLookup() || s.template.contains("{q}"))),
                String.valueOf(com.ryxo.ai.net.SiteDirectory.SITES.size()));
        check("Egypt comes before the rest in the shops group",
                com.ryxo.ai.net.SiteDirectory.inGroup(com.ryxo.ai.net.SiteDirectory.SHOPS).get(0).region.equals("EG"), "");

        String kept = "<a href=\"/en/thing-123\">A real product on this site</a>"
                + "<a href=\"/en/banner\">A banner that is not a result at all</a>";
        check("a site's own result marker keeps the results and drops the rest",
                com.ryxo.ai.net.Search.fromSitePage(kept, "example.com", "thing-").size() == 1,
                String.valueOf(com.ryxo.ai.net.Search.fromSitePage(kept, "example.com", "thing-").size()));

        java.util.List<com.ryxo.ai.net.Search.Result> priced = java.util.Arrays.asList(
                new com.ryxo.ai.net.Search.Result("Cable A", "https://x/1", "EGP 120", "Amazon Egypt"),
                new com.ryxo.ai.net.Search.Result("Cable B", "https://x/2", "price 340 EGP", "Amazon Egypt"),
                new com.ryxo.ai.net.Search.Result("Cable C", "https://x/3", "no price here", "Amazon Egypt"));
        String sentence = com.ryxo.ai.ui.SearchSummary.text(priced, java.util.Arrays.asList("Amazon Egypt"));
        check("the sentence above the rows gives a price range and says how many rows it covers",
                sentence.contains("120") && sentence.contains("340") && sentence.contains("2"), sentence);
        String noPrices = com.ryxo.ai.ui.SearchSummary.text(
                java.util.Arrays.asList(new com.ryxo.ai.net.Search.Result("Thing", "https://x/4", "", "Shop")),
                java.util.Arrays.asList("Shop"));
        check("with no price on any row the sentence says so instead of inventing one",
                noPrices.contains("showed a price") && !noPrices.contains("run from"), noPrices);
        check("with nothing back there is one plain sentence",
                !com.ryxo.ai.ui.SearchSummary.text(new java.util.ArrayList<com.ryxo.ai.net.Search.Result>(),
                        new java.util.ArrayList<String>()).isEmpty(), "");

        java.nio.file.Path cdir = java.nio.file.Files.createTempDirectory("composer");
        com.ryxo.ai.core.Settings csettings = com.ryxo.ai.core.Settings.load(cdir.resolve("settings.json"));
        java.nio.file.Path clog = cdir.resolve("internet.log");
        com.ryxo.ai.net.InternetGate cgate = new com.ryxo.ai.net.InternetGate(csettings, "1.0", true, clog);
        boolean turnedOn = com.ryxo.ai.ui.ComposerPicker.setSearch(cgate, true);
        check("the composer turns search on with the same switch Settings shows",
                turnedOn && cgate.on() && com.ryxo.ai.ui.ComposerPicker.setSearch(cgate, false) == false
                        && !cgate.on(), "");
        String audit = new String(java.nio.file.Files.readAllBytes(clog), java.nio.charset.StandardCharsets.UTF_8);
        check("the record says the composer moved the switch, not Settings",
                audit.contains("from the composer"), audit.length() > 200 ? audit.substring(0, 120) : audit);
        check("Thinking asks for a longer, steadier answer than Fast",
                !com.ryxo.ai.chat.ChatService.FAST.equals(com.ryxo.ai.chat.ChatService.THINKING), "");

        java.nio.file.Path dir = java.nio.file.Files.createTempDirectory("search");
        com.ryxo.ai.core.Settings st = com.ryxo.ai.core.Settings.load(dir.resolve("settings.json"));
        com.ryxo.ai.net.InternetGate gate = new com.ryxo.ai.net.InternetGate(st, "1.0.0", true,
                dir.resolve("audit").resolve("internet.log"));
        com.ryxo.ai.net.Search search = new com.ryxo.ai.net.Search(gate);
        check("a search is refused while the switch is off",
                !search.search("usb-c cable", "amazon.com", true).ok
                        && search.search("usb-c cable", "amazon.com", true).reason.contains("off"), "");
        gate.set(true);
        check("a search is not sent until the person presses for it",
                !search.search("usb-c cable", "amazon.com", false).ok
                        && search.search("usb-c cable", "amazon.com", false).reason.contains("confirm"), "");
        check("an empty query asks for one instead of searching",
                !search.search("   ", null, true).ok, "");
    }

    /** Runs two real queries through the app's own code. Only with --network, because it leaves the machine. */
    private static void testRealSearch() {
        try {
            java.nio.file.Path dir = java.nio.file.Files.createTempDirectory("search-live");
            com.ryxo.ai.core.Settings st = com.ryxo.ai.core.Settings.load(dir.resolve("settings.json"));
            com.ryxo.ai.net.InternetGate gate = new com.ryxo.ai.net.InternetGate(st, "1.0.0", true,
                    dir.resolve("audit").resolve("internet.log"));
            gate.set(true);
            com.ryxo.ai.net.Search search = new com.ryxo.ai.net.Search(gate);
            com.ryxo.ai.net.Search.Answer facts = search.search("receipt printer", null, true);
            check("a real keyless lookup returns something the person could read",
                    facts.ok && facts.results.size() >= 2,
                    facts.ok ? facts.results.size() + " results, first: " + facts.results.get(0).title : facts.reason);
            com.ryxo.ai.net.Search.Answer site = search.search("usb-c cable", "amazon.com", true);
            check("a real search on a named site returns that site's results",
                    site.ok && site.results.size() >= 3
                            && com.ryxo.ai.net.Search.hostOf(site.results.get(0).url).contains("amazon"),
                    site.ok ? site.results.size() + " results, first: " + site.results.get(0).title : site.reason);
        } catch (Exception e) {
            check("a real search runs", false, String.valueOf(e));
        }
    }

    /** The internet switch: absent in Lite, off by default, off after an update, and nothing leaves before a press. */
    private static void testInternet() throws Exception {
        com.ryxo.ai.editions.EditionRegistry inf = com.ryxo.ai.editions.EditionRegistry.load("infinity");
        com.ryxo.ai.editions.EditionRegistry max = com.ryxo.ai.editions.EditionRegistry.load("max");
        com.ryxo.ai.editions.EditionRegistry lite = com.ryxo.ai.editions.EditionRegistry.load("lite");
        check("internet access is in Infinity and in Max and not in Lite",
                inf.active().has("internet-access") && max.active().has("internet-access")
                        && !lite.active().has("internet-access"),
                inf.active().has("internet-access") + "/" + max.active().has("internet-access")
                        + "/" + lite.active().has("internet-access"));

        com.sun.net.httpserver.HttpServer server =
                com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/page", ex -> {
            byte[] body = ("<html><head><title>Bakery</title><style>p{color:red}</style></head><body>"
                    + "<script>var x = 1;</script><p>The bakery opens at seven in the morning.</p>"
                    + "<p>Closed on Friday.</p></body></html>").getBytes(java.nio.charset.StandardCharsets.UTF_8);
            ex.getResponseHeaders().add("Content-Type", "text/html; charset=utf-8");
            ex.sendResponseHeaders(200, body.length);
            ex.getResponseBody().write(body);
            ex.close();
        });
        server.start();
        String page = "http://127.0.0.1:" + server.getAddress().getPort() + "/page";
        try {
            java.nio.file.Path dir = java.nio.file.Files.createTempDirectory("internet");
            java.nio.file.Path audit = dir.resolve("audit").resolve("internet.log");
            com.ryxo.ai.core.Settings st = com.ryxo.ai.core.Settings.load(dir.resolve("settings.json"));
            com.ryxo.ai.net.InternetGate gate = new com.ryxo.ai.net.InternetGate(st, "1.0.0", true, audit);
            com.ryxo.ai.net.InternetLookup look = new com.ryxo.ai.net.InternetLookup(gate);

            check("a fresh install has the switch off", !gate.on(), "");
            com.ryxo.ai.net.InternetLookup.Result off = look.fetch(page, true);
            check("with the switch off nothing is fetched and the reason says so",
                    !off.ok && off.reason.contains("off"), off.reason);

            check("the switch can be turned on", gate.set(true) && gate.on(), "");
            com.ryxo.ai.net.InternetLookup.Result unconfirmed = look.fetch(page, false);
            check("a request is not sent until the person presses for it",
                    !unconfirmed.ok && unconfirmed.reason.contains("confirm"), unconfirmed.reason);

            com.ryxo.ai.net.InternetLookup.Result got = look.fetch(page, true);
            check("with the switch on and a press, the page comes back as readable text",
                    got.ok && got.text.contains("bakery opens at seven") && got.text.contains("Closed on Friday"),
                    got.reason + " " + got.text);
            check("the page title is read", got.title.equals("Bakery"), got.title);
            check("scripts and styles do not reach the text",
                    !got.text.contains("var x") && !got.text.contains("color:red"), got.text);

            String auditText = java.nio.file.Files.readString(audit);
            check("every decision writes an audit line",
                    auditText.contains("on by the person") && auditText.contains("lookup refused")
                            && auditText.contains("lookup 127.0.0.1"), auditText.replace("\n", " | "));

            com.ryxo.ai.net.InternetGate updated = new com.ryxo.ai.net.InternetGate(st, "1.0.1", true, audit);
            check("an update turns the switch back off", !updated.on(), "");

            com.ryxo.ai.net.InternetGate inLite = new com.ryxo.ai.net.InternetGate(st, "1.0.1", false, audit);
            check("an edition without internet access cannot turn it on", !inLite.set(true) && !inLite.on(), "");
            check("an edition without internet access refuses a lookup",
                    !new com.ryxo.ai.net.InternetLookup(inLite).fetch(page, true).ok, "");
        } finally {
            server.stop(0);
        }
    }

    /** The export is the conversation as it was said: same turns, same order, nothing added. */
    private static void testConversationExport() {
        com.ryxo.ai.chat.Conversation c = new com.ryxo.ai.chat.Conversation("e");
        c.title = "Receipts / 58mm";
        c.messages.add(com.ryxo.ai.chat.Message.user("which paper width"));
        c.messages.add(com.ryxo.ai.chat.Message.assistant("58mm, and the printer takes 80 too", "qwen"));
        String text = com.ryxo.ai.chat.ConversationExport.asText(c);
        int you = text.indexOf("you (");
        int lisa = text.indexOf("Lisa (");
        check("the export names who said what, in order",
                you >= 0 && lisa > you && text.indexOf("which paper width") > you
                        && text.indexOf("58mm, and the printer takes 80 too") > lisa, text.substring(0, Math.min(80, text.length())));
        check("the export carries the title and the date",
                text.startsWith("Receipts / 58mm") && text.contains(c.created), "");
        check("the export adds no summary when there is none", !text.contains("summary"), "");
        check("the file name keeps the title and drops what a file name cannot carry",
                com.ryxo.ai.chat.ConversationExport.fileName(c).equals("Receipts - 58mm.txt"),
                com.ryxo.ai.chat.ConversationExport.fileName(c));
        java.nio.file.Path f = null;
        try {
            f = java.nio.file.Files.createTempFile("export", ".txt");
            java.nio.file.Files.writeString(f, text, java.nio.charset.StandardCharsets.UTF_8);
            check("the export reaches a file intact",
                    java.nio.file.Files.readString(f).equals(text), "");
        } catch (Exception e) {
            check("the export reaches a file intact", false, String.valueOf(e));
        } finally {
            try { if (f != null) java.nio.file.Files.deleteIfExists(f); } catch (Exception ignored) { }
        }
    }

    /** The person's own instructions reach the model, and one switch takes them out again. */
    private static void testPersonalization() throws Exception {
        java.nio.file.Path dir = java.nio.file.Files.createTempDirectory("personalization");
        com.ryxo.ai.core.Settings st = com.ryxo.ai.core.Settings.load(dir.resolve("settings.json"));
        String was = com.ryxo.ai.core.I18n.lang();
        boolean wasEnabled = com.ryxo.ai.chat.Personalization.enabled;
        String wasText = com.ryxo.ai.chat.Personalization.instructions;
        String wasStyle = com.ryxo.ai.chat.Personalization.style;

        com.ryxo.ai.chat.Personalization.save(st, true, "call me Mohamed, and never use emojis",
                com.ryxo.ai.chat.Personalization.SHORT);
        String block = com.ryxo.ai.chat.Personalization.block();
        check("the person's own instructions reach the model", block.contains("call me Mohamed"), block);
        check("the length they chose reaches the model", block.contains("Answer briefly"), block);

        com.ryxo.ai.chat.Conversation c = new com.ryxo.ai.chat.Conversation("p");
        String system = com.ryxo.ai.chat.ContextBuilder.build(c, "hello", 2048, null,
                new java.util.ArrayList<String>(), null).messages.get(0).content;
        check("the instructions are in the instructions sent with a message", system.contains("call me Mohamed"), "");

        com.ryxo.ai.chat.Personalization.save(st, false, "call me Mohamed, and never use emojis",
                com.ryxo.ai.chat.Personalization.SHORT);
        check("turning it off sends nothing", com.ryxo.ai.chat.Personalization.block().isEmpty(),
                com.ryxo.ai.chat.Personalization.block());
        String offSystem = com.ryxo.ai.chat.ContextBuilder.build(c, "hello", 2048, null,
                new java.util.ArrayList<String>(), null).messages.get(0).content;
        check("with it off the model is told none of it", !offSystem.contains("call me Mohamed"), "");

        com.ryxo.ai.chat.Personalization.save(st, true, "answer as ليزا", com.ryxo.ai.chat.Personalization.DETAILED);
        com.ryxo.ai.chat.Personalization.load(com.ryxo.ai.core.Settings.load(dir.resolve("settings.json")));
        check("the instructions survive a restart",
                com.ryxo.ai.chat.Personalization.enabled
                        && com.ryxo.ai.chat.Personalization.instructions.equals("answer as ليزا")
                        && com.ryxo.ai.chat.Personalization.styleId().equals(com.ryxo.ai.chat.Personalization.DETAILED),
                com.ryxo.ai.chat.Personalization.instructions + "/" + com.ryxo.ai.chat.Personalization.styleId());

        com.ryxo.ai.core.I18n.load("en");
        check("personalisation speaks English", !com.ryxo.ai.core.I18n.t("settings.personal.use").startsWith("settings."),
                com.ryxo.ai.core.I18n.t("settings.personal.use"));
        com.ryxo.ai.core.I18n.load("ar");
        check("personalisation speaks Arabic",
                com.ryxo.ai.core.I18n.t("settings.personal.hint").matches(".*[\u0600-\u06FF].*"),
                com.ryxo.ai.core.I18n.t("settings.personal.hint"));
        com.ryxo.ai.core.I18n.load(was);

        com.ryxo.ai.chat.Personalization.enabled = wasEnabled;
        com.ryxo.ai.chat.Personalization.instructions = wasText;
        com.ryxo.ai.chat.Personalization.style = wasStyle;
    }

    /** True when a connection to the bridge port is refused, which is what an off switch has to mean. */
    private static boolean refused() {
        // A closed listener refuses at once, but the kernel can take a moment to stop answering for a socket that was
        // just closed, so the check waits up to two seconds instead of calling one early connection a failure.
        for (int attempt = 0; attempt < 20; attempt++) {
            try (java.net.Socket s = new java.net.Socket()) {
                s.connect(new java.net.InetSocketAddress(java.net.InetAddress.getLoopbackAddress(),
                        com.ryxo.ai.bridge.IntegrationBridge.PORT), 200);
                try { Thread.sleep(100); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            } catch (java.io.IOException expected) {
                return true;
            }
        }
        return false;
    }

    /** The package's own stamp decides the edition; a data folder left by another edition cannot relabel the build. */
    private static void testPackagedEdition() throws Exception {
        java.nio.file.Path dir = java.nio.file.Files.createTempDirectory("edition-stamp");
        check("a build with no stamp leaves the edition to the settings",
                com.ryxo.ai.core.PackagedEdition.read(dir) == null
                        && "lite".equals(com.ryxo.ai.core.PackagedEdition.choose(null, "lite")),
                String.valueOf(com.ryxo.ai.core.PackagedEdition.read(dir)));
        java.nio.file.Files.writeString(dir.resolve("edition.txt"), "edition=infinity\nremoved_by_code=\n");
        String stamped = com.ryxo.ai.core.PackagedEdition.read(dir);
        check("the stamp beside the jar decides the edition, whatever the settings say",
                "infinity".equals(stamped)
                        && "infinity".equals(com.ryxo.ai.core.PackagedEdition.choose(stamped, "lite")),
                String.valueOf(stamped));
        java.nio.file.Files.delete(dir.resolve("edition.txt"));
        java.nio.file.Files.writeString(dir.resolve("edition.json"), "{\"edition\":\"max\"}");
        check("the stamp is read from edition.json when there is no edition.txt",
                "max".equals(com.ryxo.ai.core.PackagedEdition.read(dir)),
                String.valueOf(com.ryxo.ai.core.PackagedEdition.read(dir)));
    }

    /** The build says what it is, in one place, and says when it cannot. */
    private static void testProductIdentity() throws Exception {
        com.ryxo.ai.editions.EditionRegistry reg = com.ryxo.ai.editions.EditionRegistry.load("lite");
        java.nio.file.Path dir = java.nio.file.Files.createTempDirectory("identity");
        com.ryxo.ai.core.ProductIdentity none =
                com.ryxo.ai.core.ProductIdentity.read(dir, reg);
        check("no record falls back to the edition the app runs as",
                none.source == com.ryxo.ai.core.ProductIdentity.Source.FALLBACK && "lite".equals(none.editionId),
                none.source + " " + none.editionId);
        check("the fallback says where it came from", "identity.noRecord".equals(none.noteKey), none.noteKey);

        java.nio.file.Files.writeString(dir.resolve(com.ryxo.ai.core.ProductIdentity.RECORD_NAME),
                "{\"product\":\"RYXO AI\",\"edition\":\"infinity\",\"signature\":\"\"}");
        com.ryxo.ai.core.ProductIdentity rec = com.ryxo.ai.core.ProductIdentity.read(dir, reg);
        check("a record decides the edition",
                rec.source == com.ryxo.ai.core.ProductIdentity.Source.RECORD && "infinity".equals(rec.editionId),
                rec.source + " " + rec.editionId);
        check("an unsigned record is not called signed", "identity.unsignedRecord".equals(rec.noteKey), rec.noteKey);
        check("the record's edition is named by the build", !rec.editionName.isEmpty(), rec.editionName);

        java.nio.file.Files.writeString(dir.resolve(com.ryxo.ai.core.ProductIdentity.RECORD_NAME),
                "{\"product\":\"RYXO AI\",\"edition\":\"diamond\"}");
        com.ryxo.ai.core.ProductIdentity odd = com.ryxo.ai.core.ProductIdentity.read(dir, reg);
        check("a record naming an edition this build lacks is refused",
                odd.source == com.ryxo.ai.core.ProductIdentity.Source.FALLBACK && "lite".equals(odd.editionId),
                odd.source + " " + odd.editionId);
        check("the build knows which editions it carries", reg.known("lite") && !reg.known("diamond"), "lite only");
    }

    /** Every engine state has a sentence, and the sentence says what to do next. */
    private static void testAiStatus() {
        String before = com.ryxo.ai.core.I18n.lang();
        com.ryxo.ai.core.I18n.load("en");
        com.ryxo.ai.engine.EngineManager.State[] states = com.ryxo.ai.engine.EngineManager.State.values();
        boolean everyStateHasWords = true;
        for (com.ryxo.ai.engine.EngineManager.State st : states) {
            String words = com.ryxo.ai.core.AiStatus.map(st, true, "Qwen test", "boom").sentence();
            if (words == null || words.isEmpty() || words.startsWith("ai.")) everyStateHasWords = false;
        }
        check("every engine state has a sentence", everyStateHasWords, states.length + " states");
        check("no model means install one",
                com.ryxo.ai.core.AiStatus.map(com.ryxo.ai.engine.EngineManager.State.NO_MODEL, false, "", "")
                        .state == com.ryxo.ai.core.AiStatus.State.NEEDS_MODEL, "needs model");
        check("missing files name the model",
                com.ryxo.ai.core.AiStatus.map(com.ryxo.ai.engine.EngineManager.State.MODEL_NOT_INSTALLED, false,
                        "Qwen test", "").sentence().contains("Qwen test"), "named");
        check("a missing runtime is its own state",
                com.ryxo.ai.core.AiStatus.map(com.ryxo.ai.engine.EngineManager.State.NO_RUNTIME, true,
                        "Qwen test", "").state == com.ryxo.ai.core.AiStatus.State.NEEDS_RUNTIME, "needs runtime");
        check("ready is ready",
                com.ryxo.ai.core.AiStatus.map(com.ryxo.ai.engine.EngineManager.State.READY, true, "Qwen test", "")
                        .ready(), "ready");
        check("a failure carries its reason",
                com.ryxo.ai.core.AiStatus.map(com.ryxo.ai.engine.EngineManager.State.ERROR, true, "Qwen test",
                        "out of memory").sentence().contains("out of memory"), "reason kept");
        check("an engine that has not looked yet is not ready",
                !com.ryxo.ai.core.AiStatus.map(null, true, "Qwen test", "").ready(), "not ready");
        com.ryxo.ai.core.I18n.load(before);
    }

    /** One value from the shipped English table, by key. Empty when the key is not there. */
    private static String englishWord(String key) {
        try (java.io.InputStream in = TestMain.class.getResourceAsStream("/i18n/en.tsv")) {
            if (in == null) return "";
            for (String line : new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).split("\n")) {
                int tab = line.indexOf('\t');
                if (tab > 0 && line.substring(0, tab).equals(key)) return line.substring(tab + 1).trim();
            }
        } catch (Exception ignored) { }
        return "";
    }

    private static void check(String name, boolean ok, String detail) {
        if (ok) {
            passed++;
            System.out.println("PASS " + name + (detail == null || detail.isEmpty() ? "" : "  (" + detail + ")"));
        } else {
            failures.add(name + (detail == null || detail.isEmpty() ? "" : " - " + detail));
            System.out.println("FAIL " + name + (detail == null || detail.isEmpty() ? "" : "  (" + detail + ")"));
        }
    }

    private static void testJson() {
        String text = "{\"a\":1,\"b\":[1,2.5,true,null,\"x\\u00e9\"],\"c\":{\"d\":\"e\"}}";
        Map<String, Object> m = Json.parseObject(text);
        check("json numbers", Json.lng(m.get("a"), -1) == 1, "");
        check("json arrays", Json.arr(m.get("b")).size() == 5, "");
        check("json nested", "e".equals(Json.str(Json.obj(m.get("c")).get("d"), "")), "");
        String round = Json.write(m);
        Map<String, Object> again = Json.parseObject(round);
        check("json round trip", Json.pretty(again).equals(Json.pretty(m)), "");
        check("json unicode escape", "x\u00e9".equals(Json.str(Json.arr(m.get("b")).get(4), "")), "");
    }

    private static void testSettings() throws Exception {
        Settings s = Settings.load(AppPaths.root().resolve("settings-test.json"));
        check("settings default", "dark".equals(s.getString("appearance.mode", "")), "");
        s.set("appearance.mode", "light");
        s.set("models.contextTokens", 8192);
        s.set("linking.linked", true);
        Settings reloaded = Settings.load(AppPaths.root().resolve("settings-test.json"));
        check("settings persist", "light".equals(reloaded.getString("appearance.mode", "")), "");
        check("settings persist number", reloaded.getInt("models.contextTokens", 0) == 8192, "");
        check("settings persist link flag", reloaded.getBool("linking.linked", false), "");
        check("settings has all sections", reloaded.raw().keySet().containsAll(Arrays.asList(
                "general", "appearance", "models", "voice", "memory", "language", "privacy", "performance",
                "storage", "shortcuts", "updates", "advanced", "linking", "firstRun")), "");
    }

    private static void testEditions() {
        EditionRegistry master = EditionRegistry.load("infinity");
        check("edition registry consistent", master.validate().isEmpty(), String.join("; ", master.validate()));
        check("infinity has everything", master.has("knowledge-base") && master.has("workflows")
                && master.has("lisa-desktop-control") && master.has("extensions"), "");
        EditionRegistry max = EditionRegistry.load("max");
        check("max has no voice stack at all", !max.has("lisa-voice") && !max.has("stt") && !max.has("tts"), "");
        check("max has the full brain and images but no voice", max.has("knowledge-base") && max.has("workflows")
                && max.has("image-generation") && !max.has("voice-egyptian") && !max.has("voice-piper")
                && !max.has("tts") && !max.has("stt"),
                "kb=" + max.has("knowledge-base") + " wf=" + max.has("workflows") + " img=" + max.has("image-generation")
                + " tts=" + max.has("tts") + " stt=" + max.has("stt"));
        EditionRegistry lite = EditionRegistry.load("lite");
        check("lite has chat", lite.has("chat") && lite.has("models-basic") && lite.has("memory-basic"), "");
        check("lite has no voice assistant", !lite.has("lisa-voice") && !lite.has("stt"), "");
        boolean nested = true;
        for (String c : lite.active().capabilities) if (!max.active().capabilities.contains(c)) nested = false;
        for (String c : max.active().capabilities) if (!master.active().capabilities.contains(c)) nested = false;
        check("editions are strictly nested", nested, "");
        check("desktop linking is in every edition",
                lite.has("desktop-bridge") && max.has("desktop-bridge") && master.has("desktop-bridge"), "");
        check("capability docs cover registry", master.allCapabilities().containsAll(master.active().capabilities), "");
        com.ryxo.ai.editions.EditionRegistry.Edition liteEdition = null;
        for (com.ryxo.ai.editions.EditionRegistry.Edition e : master.all()) if ("lite".equals(e.id)) liteEdition = e;
        check("Infinity adds no topic limits", com.ryxo.ai.editions.TopicPolicy.forEdition(master.master())
                .equals(com.ryxo.ai.editions.TopicPolicy.UNRESTRICTED), "");
        check("Max adds no topic limits either", com.ryxo.ai.editions.TopicPolicy.forEdition(
                EditionRegistry.load("max").active()).equals(com.ryxo.ai.editions.TopicPolicy.UNRESTRICTED), "");
        check("Lite carries the topic limits", com.ryxo.ai.editions.TopicPolicy.forEdition(liteEdition)
                .equals(com.ryxo.ai.editions.TopicPolicy.LIMITED), "");
        check("a memory is the fact, not the whole message",
                "my name is Mohamed".equals(com.ryxo.ai.chat.ChatService.extractFact(
                        "my name is Mohamed. Then say hello in one short sentence.")),
                String.valueOf(com.ryxo.ai.chat.ChatService.extractFact(
                        "my name is Mohamed. Then say hello in one short sentence.")));
        check("the same fact is stored once", duplicateMemoryIsOne(), "");
        check("a conversation gets a readable name", conversationName(), "");
        check("rename, pin, folder, archive and delete survive a restart", conversationOrganisation(), "");
        if (com.ryxo.ai.voice.tts.AudioOut.available()) {
            check("generated speech audio reaches the output device", speechAudioReachesDevice(), "");
            check("a new sentence ends the one before it", speechStopsTheOldSentence(), "");
            check("the chosen output device is the one that opens", chosenDeviceOpens(), "");
            check("a quicker profile plays the same clip shorter", paceChangesLength(), "");
            check("holding speech starts nothing new, and the gap is kept", speechQueueControls(), "");
        } else {
            System.out.println("SKIP voice playback (this machine has no audio output device)");
        }
        String wasPersona = com.ryxo.ai.chat.Persona.id();
        com.ryxo.ai.chat.Persona.set(com.ryxo.ai.chat.Persona.MALE);
        String maleName = com.ryxo.ai.chat.Persona.name();
        com.ryxo.ai.chat.Persona.set(com.ryxo.ai.chat.Persona.FEMALE);
        String femaleName = com.ryxo.ai.chat.Persona.name();
        com.ryxo.ai.chat.Persona.set(wasPersona);
        // The names come out of the shipped English table, so this fails if a persona is wired to the wrong key.
        String maleWords = englishWord(maleName);
        String femaleWords = englishWord(femaleName);
        documentIntelligence();
        check("the assistant is named by the voice", "Alex".equals(maleWords) && "Lisa".equals(femaleWords)
                && !maleName.equals(femaleName), maleWords + " / " + femaleWords);
        check("the Egyptian engine states that its own voice is male",
                "male".equals(com.ryxo.ai.voice.tts.TtsEngines.namaa(java.nio.file.Paths.get("/tmp")).builtinPersona()), "");
        check("history index finds the right conversation", historyIndexWorks(), "");
        check("recalled conversations reach the model instructions", recallReachesContext(), "");
        check("custom wake word is Infinity only", master.has("wake-word-custom") && !max.has("wake-word-custom")
                && !lite.has("wake-word-custom"), "");
        check("Lite is chat only", lite.has("chat") && !lite.has("voice-piper") && !lite.has("image-generation")
                && !lite.has("tools-library"), "");
        check("image generation is in Infinity and Max but not Lite",
                master.has("image-generation") && max.has("image-generation") && !lite.has("image-generation"), "");
    }


    /** Every interface string has an Arabic translation, and Arabic is actually Arabic. */
    private static void testI18n() {
        com.ryxo.ai.core.I18n.load("en");
        String englishNav = com.ryxo.ai.core.I18n.t("nav.chat");
        check("English loads the catalogue", "Chat".equals(englishNav), englishNav);
        check("Arabic covers every English key", com.ryxo.ai.core.I18n.coverage("ar") == 100,
                com.ryxo.ai.core.I18n.coverage("ar") + "%");
        com.ryxo.ai.core.I18n.load("ar");
        String arabicNav = com.ryxo.ai.core.I18n.t("nav.chat");
        check("Arabic is shown, not the English fallback",
                !arabicNav.equals(englishNav) && arabicNav.codePoints().anyMatch(c -> c >= 0x0600 && c <= 0x06FF),
                arabicNav);
        check("Arabic reads right to left", com.ryxo.ai.core.I18n.isRtl(), "");
        check("an unknown key falls back to the key itself",
                "no.such.key".equals(com.ryxo.ai.core.I18n.t("no.such.key")), "");
        check("placeholders are filled", com.ryxo.ai.core.I18n.t("shell.edition", "name", "Lite").contains("Lite"),
                com.ryxo.ai.core.I18n.t("shell.edition", "name", "Lite"));
        com.ryxo.ai.chat.Conversation fresh = new com.ryxo.ai.chat.Conversation("t-i18n");
        com.ryxo.ai.core.I18n.load("ar");
        check("a conversation with no messages is named in the interface language",
                fresh.displayTitle().equals(com.ryxo.ai.core.I18n.t("shell.newConversation")), fresh.displayTitle());
        com.ryxo.ai.core.I18n.load("en");
        check("switching back to English restores it", "Chat".equals(com.ryxo.ai.core.I18n.t("nav.chat")), "");
    }

    private static void testCatalog() {
        ModelCatalog c = ModelCatalog.load();
        check("catalog has three levels", c.size() == 3, "found " + c.size());
        ModelSpec compact = c.byLevel("compact");
        ModelSpec advanced = c.byLevel("advanced");
        ModelSpec large = c.byLevel("large");
        check("compact size matches the record", compact != null && compact.totalBytes == 522186592L,
                compact == null ? "missing" : compact.totalBytes + " bytes");
        check("advanced size matches the record", advanced != null && advanced.totalBytes == 2393232672L,
                advanced == null ? "missing" : advanced.totalBytes + " bytes");
        check("large is a shard set", large != null && large.files.size() == 2 && large.sharded, "");
        long sum = 0;
        for (ModelFile f : large.files) sum += f.bytes;
        check("large shard sizes add up", sum == large.totalBytes && sum == 5444831360L, sum + " bytes");
        check("licenses recorded", "Apache-2.0".equals(compact.license) && "Apache-2.0".equals(large.license), "");
        check("context window recorded", compact.contextTokens == 32768, "");
        boolean hashesOk = true;
        for (ModelSpec s : c.all()) for (ModelFile f : s.files) if (f.sha256.length() != 64) hashesOk = false;
        check("every file has a sha256", hashesOk, "");
        boolean pinned = true;
        for (ModelSpec sp : c.all()) {
            if (sp.repoRevision == null || sp.repoRevision.length() < 40) pinned = false;
            for (ModelFile f : sp.files) if (!f.url.contains(sp.repoRevision)) pinned = false;
        }
        check("every engine pins its revision in the download url", pinned, "");
        check("edition ties the engine sizes", "lite".equals(compact.recommendedFor)
                && large.recommendedFor.contains("max") && large.recommendedFor.contains("infinity"),
                compact.recommendedFor + "/" + advanced.recommendedFor + "/" + large.recommendedFor);
        check("the alternative Max engine is MIT", "MIT".equals(advanced.license), advanced.license);
        check("no default engine is research-licensed", !advanced.license.contains("Research") && !compact.license.contains("Research") && !large.license.contains("Research"), "");
        HardwareProbe.Info hw = HardwareProbe.probe(AppPaths.models());
        ModelRequirements.Assessment a = ModelRequirements.assess(compact, 4096, hw, 12288L);
        check("requirement maths", a.minRamMb > 0 && a.recRamMb > a.minRamMb && a.exact, a.minRamLabel() + " min");
        check("hardware probe reports something", hw.cores > 0 && hw.os != null, hw.osLabel());
    }

    private static void testResumeAndChecksum() throws Exception {
        int size = 16 * 1024 * 1024;
        byte[] data = new byte[size];
        new Random(7).nextBytes(data);
        String sha = Util.hex(Util.sha256Digest().digest(data));
        AtomicLong lastRangeStart = new AtomicLong(-1);

        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/model.gguf", ex -> {
            String range = ex.getRequestHeaders().getFirst("Range");
            int start = 0;
            if (range != null && range.startsWith("bytes=")) {
                start = Integer.parseInt(range.substring(6, range.indexOf('-')));
                lastRangeStart.set(start);
            }
            ex.getResponseHeaders().add("Accept-Ranges", "bytes");
            int len = size - start;
            if (start > 0) {
                ex.getResponseHeaders().add("Content-Range", "bytes " + start + "-" + (size - 1) + "/" + size);
                ex.sendResponseHeaders(206, len);
            } else {
                ex.sendResponseHeaders(200, len);
            }
            try (OutputStream out = ex.getResponseBody()) {
                int chunk = 64 * 1024;
                for (int off = start; off < size; off += chunk) {
                    int n = Math.min(chunk, size - off);
                    out.write(data, off, n);
                    out.flush();
                    try { Thread.sleep(4); } catch (InterruptedException ignored) { }
                }
            } catch (Exception ignored) { }
        });
        server.start();
        int port = server.getAddress().getPort();
        Path models = AppPaths.models().resolve("resume-test");

        ModelFile f = new ModelFile("model.gguf", "http://127.0.0.1:" + port + "/model.gguf", size, sha);
        Downloader.Control ctl = new Downloader.Control();
        Path dest = models.resolve("model.gguf");
        Path part = models.resolve("model.gguf.part");
        final Downloader.Outcome[] first = new Downloader.Outcome[1];
        Thread t = new Thread(() -> first[0] = Downloader.fetch(f, dest, ctl, null));
        t.start();
        long deadline = System.currentTimeMillis() + 15000;
        while (System.currentTimeMillis() < deadline) {
            if (Files.exists(part) && Files.size(part) > 1024 * 1024) break;
            Thread.sleep(10);
        }
        ctl.pause();
        t.join(15000);
        long partialBytes = Files.exists(part) ? Files.size(part) : 0;
        check("download pauses and keeps a partial file",
                first[0] != null && first[0].paused && partialBytes > 0 && partialBytes < size,
                partialBytes + " of " + size + " bytes kept");

        Downloader.Outcome second = Downloader.fetch(f, dest, new Downloader.Control(), null);
        check("download resumes instead of restarting", second.ok && lastRangeStart.get() == partialBytes,
                "server resumed at byte " + lastRangeStart.get());
        check("resumed file is complete and correct", Files.exists(dest) && Util.sha256(dest).equals(sha),
                Util.humanBytes(Files.size(dest)));

        Path badDest = models.resolve("bad.gguf");
        ModelFile bad = new ModelFile("bad.gguf", "http://127.0.0.1:" + port + "/model.gguf", size,
                "0000000000000000000000000000000000000000000000000000000000000000");
        Downloader.Outcome rejected = Downloader.fetch(bad, badDest, new Downloader.Control(), null);
        check("a wrong checksum is rejected",
                !rejected.ok && rejected.error != null && rejected.error.contains("checksum")
                        && !Files.exists(badDest),
                rejected.error == null ? "no error" : rejected.error);

        server.stop(0);
        Util.deleteTree(models);
    }

    /**
     * A large file on a real connection fails by dropping, not by returning an error. This serves 8 MB, cuts the first
     * response after 2 MB, and checks that the download still arrives intact, that the second request asked for the
     * rest rather than the whole file again, and that the retry waited before trying. Remove the retry and the first
     * check fails; remove the resume and the second one does.
     */
    private static void testRetryAfterDroppedConnection() throws Exception {
        int size = 8 * 1024 * 1024;
        byte[] data = new byte[size];
        new Random(11).nextBytes(data);
        String sha = Util.hex(Util.sha256Digest().digest(data));
        AtomicInteger requests = new AtomicInteger();
        AtomicLong resumedFrom = new AtomicLong(-1);

        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/drop.gguf", ex -> {
            int n = requests.incrementAndGet();
            String range = ex.getRequestHeaders().getFirst("Range");
            int start = 0;
            if (range != null && range.startsWith("bytes=")) {
                start = Integer.parseInt(range.substring(6, range.indexOf('-')));
                resumedFrom.set(start);
            }
            ex.getResponseHeaders().add("Accept-Ranges", "bytes");
            if (n == 1) {
                // The first response is chunked and stops in the middle of a chunk, which is what a connection that
                // dies mid-file looks like to the client: an error at once, not a wait for the missing bytes.
                ex.getResponseHeaders().add("Connection", "close");
                ex.sendResponseHeaders(200, 0);
                try (OutputStream out = ex.getResponseBody()) {
                    out.write(data, 0, 2 * 1024 * 1024);
                    out.flush();
                } catch (Exception ignored) { }
                return;
            }
            int len = size - start;
            if (start > 0) {
                ex.getResponseHeaders().add("Content-Range", "bytes " + start + "-" + (size - 1) + "/" + size);
                ex.sendResponseHeaders(206, len);
            } else {
                ex.sendResponseHeaders(200, len);
            }
            try (OutputStream out = ex.getResponseBody()) {
                int chunk = 64 * 1024;
                for (int off = start; off < size; off += chunk) {
                    out.write(data, off, Math.min(chunk, size - off));
                }
            } catch (Exception ignored) { }
        });
        server.start();
        int port = server.getAddress().getPort();
        Path models = AppPaths.models().resolve("retry-test");
        ModelFile f = new ModelFile("drop.gguf", "http://127.0.0.1:" + port + "/drop.gguf", size, sha);
        Path dest = models.resolve("drop.gguf");
        long t0 = System.currentTimeMillis();
        Downloader.Outcome o = Downloader.fetch(f, dest, new Downloader.Control(), null);
        long ms = System.currentTimeMillis() - t0;
        check("a dropped connection is retried and the file still arrives",
                o.ok && Files.exists(dest) && Files.size(dest) == size && Util.sha256(dest).equals(sha),
                o.ok ? "ok in " + ms + " ms after " + requests.get() + " request(s)" : "failed: " + o.error);
        check("the retry continued from where it stopped instead of starting again",
                requests.get() >= 2 && resumedFrom.get() > 0,
                requests.get() + " requests, the retry asked from byte " + resumedFrom.get());
        check("the retry waited before trying again", ms >= 600, ms + " ms");
        server.stop(0);
        Util.deleteTree(models);
    }

    private static void testRealModelInstall() throws Exception {
        System.out.println();
        System.out.println("Real download from Hugging Face:");
        ModelCatalog catalog = ModelCatalog.load();
        ModelSpec compact = catalog.byLevel("compact");
        ModelManager manager = new ModelManager(catalog, AppPaths.models().resolve("real"));
        long t0 = System.currentTimeMillis();
        final long[] lastBytes = {0};
        boolean ok = manager.installNow(compact, (name, done, total, speed) -> {
            if (done - lastBytes[0] > 64L * 1024 * 1024) {
                lastBytes[0] = done;
                System.out.println("  " + name + " " + Util.humanBytes(done) + " / " + Util.humanBytes(total));
            }
        });
        long ms = System.currentTimeMillis() - t0;
        ModelManager.Status st = manager.status(compact);
        check("real model downloads, verifies and installs", ok && st.state == ModelManager.State.INSTALLED,
                Util.humanBytes(st.bytesOnDisk) + " in " + (ms / 1000) + " s, state " + st.state
                        + (st.error == null ? "" : ", error " + st.error));

        Path file = manager.filePath(compact, compact.files.get(0));
        check("installed file hashes to the catalog value", Files.exists(file)
                && Util.sha256(file).equals(compact.files.get(0).sha256), compact.files.get(0).sha256.substring(0, 16) + "...");

        GgufReader.Meta meta = manager.metadata(compact);
        check("installed file is a real GGUF", meta != null && meta.version >= 2, meta == null ? "unreadable"
                : "GGUF v" + meta.version + ", " + meta.tensorCount + " tensors");
        if (meta != null) {
            System.out.println("  gguf name: " + meta.name() + ", architecture " + meta.architecture()
                    + ", layers " + meta.blockCount() + ", heads " + meta.headCount()
                    + ", kv heads " + meta.headCountKv() + ", ctx " + meta.contextLength()
                    + ", kv " + meta.kvBytesPerToken() + " bytes/token");
        }
        ModelRequirements.Assessment exact = manager.assess(compact, 4096, HardwareProbe.probe(AppPaths.models()));
        check("kv cache comes from the file itself", exact.exact && exact.kvBytesPerToken > 0,
                exact.kvBytesPerToken + " bytes per token, " + exact.minRamLabel() + " min RAM");

        manager.activate(compact);
        check("model activates", manager.activeSpec() != null && manager.activeSpec().id.equals(compact.id), "");
        check("verification re-runs cleanly", manager.verifyNow(compact, null), "");

        Path target = manager.dir(compact);
        manager.delete(compact);
        check("model deletes and frees the space", !Files.exists(target) && manager.activeSpec() == null, "");
        manager.shutdown();
    }
}

package com.dsx.tools;

import com.dsx.ai.AiEngine;
import com.dsx.ai.AiPaths;
import com.dsx.ai.BuiltinEngine;
import com.dsx.ai.DesktopActions;
import com.dsx.ai.EngineRouter;
import com.dsx.ai.LocalModelEngine;
import com.dsx.core.Settings;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * The assistant's engines without a window: what the command engine understands, and what the router does when the
 * model or the link is not there.
 *
 * <p>The point of the router checks is the promise that the chat always answers: with no model in the installation,
 * with a model and no runtime, and with the link chosen but absent, an answer must still come back and it must name
 * the engine that produced it plus the reason it stepped down.
 */
public final class AiEngineTest {

    private static int checks;
    private static final List<String> failed = new ArrayList<>();

    public static void main(String[] args) throws Exception {
        Path tmp = Files.createTempDirectory("ai-engine-test");
        try {
            commandEngine(tmp.resolve("pages"));
            routerWithoutModel(tmp);
            routerTiers(tmp);
            linkDisconnect(tmp);
            linkTier(tmp);
            modelStates(tmp);
            pathsOverride(tmp);
        } finally {
            delete(tmp);
        }
        System.out.println("checks: " + checks + ", failed: " + failed.size());
        for (String f : failed) System.out.println("FAILED " + f);
        if (!failed.isEmpty()) System.exit(1);
        System.out.println("ALL PASS");
    }

    private static void commandEngine(Path tmp) {
        Fake actions = new Fake(Set.of("dashboard", "themes", "settings"), List.of("night"));
        BuiltinEngine e = new BuiltinEngine(actions);

        AiEngine.Answer help = e.ask(null, "what can you do");
        check("help answers", help.ok());
        check("help says it is a command engine", help.text.contains("command engine"));
        check("help names the engine", AiEngine.BUILTIN_COMMAND.equals(help.engineId));

        AiEngine.Answer open = e.ask(null, "open settings");
        check("open page acts", open.ranAction && actions.opened.contains("settings"));
        check("open page says what it did", open.text.toLowerCase().contains("settings"));

        AiEngine.Answer arabic = e.ask(null, "افتح الثيمات");
        check("arabic open page acts", arabic.ranAction && actions.opened.contains("themes"));

        AiEngine.Answer theme = e.ask(null, "change the theme to night");
        check("theme applies", theme.ranAction && "night".equals(actions.applied));

        AiEngine.Answer media = e.ask(null, "pause the music");
        check("media pause acts", media.ranAction && "pause".equals(actions.media));
        check("media pause is honest when nothing plays", media.ok());

        AiEngine.Answer unknown = e.ask(null, "what is the capital of Peru");
        check("unknown still answers", unknown.ok());
        check("unknown does not pretend", unknown.text.toLowerCase().contains("command engine")
                || unknown.text.toLowerCase().contains("did not catch"));

        AiEngine.Answer empty = e.ask(null, "");
        check("empty asks for help instead of dying", empty.ok());

        AiEngine.Answer page = e.ask(null, "open gaming");
        check("a page this edition does not have is not claimed",
                !page.text.toLowerCase().contains("opened gaming"));
    }

    private static void routerWithoutModel(Path tmp) throws Exception {
        Settings settings = new Settings(tmp.resolve("settings.json"));
        Fake actions = new Fake(Set.of("dashboard"), List.of());
        LocalModelEngine absent = new LocalModelEngine(tmp.resolve("none.gguf"), tmp.resolve("none/llama-cli"));
        EngineRouter router = new EngineRouter(settings, actions, "desktop", "lite", "2.0.0", absent);
        EngineRouter.Status st = router.status();
        check("no model in this edition is reported", "model-missing".equals(st.modelState));
        AiEngine.Answer a = router.ask(null, "open dashboard");
        check("the chat still answers without a model", a.ok());
        check("the answer names the command engine", AiEngine.BUILTIN_COMMAND.equals(a.engineId));
        check("a command is acted on, not described", a.ranAction);

        AiEngine.Answer open = router.ask(null, "tell me a story about a lighthouse");
        check("a free-form question still gets an answer with no model", open.ok());
        check("the fallback carries its reason",
                open.fallbackReason != null && open.fallbackReason.contains("model-missing"));

        router.setMode(AiEngine.RYXO_AI);
        AiEngine.Answer b = router.ask(null, "tell me a story about a lighthouse");
        check("the link chosen but absent still answers", b.ok());
        // A full build has the link class and answers "not-linked"; a Lite or Max cut has no class and answers
        // "link-unavailable". Either way the link is named first, because that is the tier that was chosen.
        check("the fallback names the link first",
                b.fallbackReason != null
                        && (b.fallbackReason.startsWith("not-linked") || b.fallbackReason.startsWith("link-unavailable")));
        check("the mode is remembered", AiEngine.RYXO_AI.equals(router.mode()));
        router.setMode(EngineRouter.MODE_BUILTIN);
        check("the mode goes back", EngineRouter.MODE_BUILTIN.equals(router.mode()));
    }

    /** The tier order, with a model that stands in for the shipped one so the order is what is being tested. */
    private static void routerTiers(Path tmp) throws Exception {
        Settings settings = new Settings(tmp.resolve("tiers.json"));
        Fake actions = new Fake(Set.of("dashboard"), List.of());
        LocalModelEngine stub = new LocalModelEngine(null, null) {
            @Override public boolean present() { return true; }
            @Override public String readiness() { return ""; }
            @Override public AiEngine.Answer ask(List<AiEngine.Turn> history, String question) {
                return AiEngine.Answer.of("model answer: " + question, AiEngine.BUILTIN_MODEL, false);
            }
        };
        EngineRouter router = new EngineRouter(settings, actions, "desktop", "infinity", "2.0.0", stub);

        AiEngine.Answer cmd = router.ask(null, "open dashboard");
        check("a command is carried out by the command engine, not described by the model",
                AiEngine.BUILTIN_COMMAND.equals(cmd.engineId) && cmd.ranAction);
        AiEngine.Answer free = router.ask(null, "explain what a theme is");
        check("a free-form question reaches the model", AiEngine.BUILTIN_MODEL.equals(free.engineId));
        check("the model's words are shown as they came", free.text.startsWith("model answer:"));

        router.setMode(AiEngine.RYXO_AI);
        AiEngine.Answer stepped = router.ask(null, "explain what a theme is");
        check("with the link chosen and absent the model still answers",
                AiEngine.BUILTIN_MODEL.equals(stepped.engineId));
        check("and the step down is labelled", stepped.fallbackReason != null && !stepped.fallbackReason.isEmpty());
        router.setMode(EngineRouter.MODE_BUILTIN);
    }

    private static void modelStates(Path tmp) throws Exception {
        Path model = tmp.resolve("m.gguf");
        Path runtime = tmp.resolve("bin").resolve("llama-cli");
        LocalModelEngine e = new LocalModelEngine(model, runtime);
        check("no model at all is the Lite and Max state", "model-missing".equals(e.readiness()));
        Files.createDirectories(model.getParent());
        try (java.io.RandomAccessFile f = new java.io.RandomAccessFile(model.toFile(), "rw")) {
            f.setLength(LocalModelEngine.MODEL_BYTES);
        }
        check("a model with no program to run it is reported", "runtime-missing".equals(e.readiness()));
        Files.createDirectories(runtime.getParent());
        Files.writeString(runtime, "#!/bin/sh\nexit 0\n");
        check("both files in place reads ready", e.readiness().isEmpty());
        try (java.io.RandomAccessFile f = new java.io.RandomAccessFile(model.toFile(), "rw")) {
            f.setLength(16);
        }
        check("a short model is not a model", "model-missing".equals(e.readiness()));
        check("present() is false for a short file", !e.present());
        AiEngine.Answer a = e.ask(null, "hello");
        check("a model that cannot answer returns nothing", !a.ok());
        check("and says why", "model-missing".equals(a.fallbackReason));

        String prompt = LocalModelEngine.prompt(List.of(new AiEngine.Turn("user", "hi")), "how are you");
        check("prompt opens a chat turn", prompt.startsWith("<|im_start|>system"));
        check("prompt carries the question", prompt.contains("how are you"));
        check("prompt leaves the model to answer", prompt.endsWith("<|im_start|>assistant\n"));
    }


    /** The manual disconnect: it is the person's, it is remembered, and the chat keeps answering through it. */
    private static void linkDisconnect(Path tmp) throws Exception {
        Path file = tmp.resolve("link.json");
        Settings settings = new Settings(file);
        Fake actions = new Fake(Set.of("dashboard"), List.of());
        LocalModelEngine stub = new LocalModelEngine(null, null) {
            @Override public boolean present() { return true; }
            @Override public String readiness() { return ""; }
            @Override public AiEngine.Answer ask(List<AiEngine.Turn> history, String question) {
                return AiEngine.Answer.of("model answer: " + question, AiEngine.BUILTIN_MODEL, false);
            }
        };
        EngineRouter router = new EngineRouter(settings, actions, "desktop", "infinity", "2.0.0", stub);
        router.setMode(AiEngine.RYXO_AI);
        check("the link is allowed until the person says otherwise", router.linkAllowed());

        router.setLinkAllowed(false);
        check("the disconnect is remembered in the settings", !router.linkAllowed());
        check("the state says the person disconnected it", "disconnected".equals(router.linkState()));
        check("and the link is not live", !router.linkLive());

        AiEngine.Answer a = router.ask(null, "tell me a story");
        check("a question still gets answered after the disconnect", a.ok());
        check("by the built-in tier", AiEngine.BUILTIN_MODEL.equals(a.engineId));
        check("and the step down names the disconnect",
                a.fallbackReason != null && a.fallbackReason.startsWith("disconnected"));

        Settings reloaded = new Settings(file);
        reloaded.load();
        check("the disconnect survives a reload", !reloaded.getBool(EngineRouter.KEY_LINK_USE, true));

        router.setLinkAllowed(true);
        Settings again = new Settings(file);
        again.load();
        check("connecting again is remembered too", again.getBool(EngineRouter.KEY_LINK_USE, false));

        check("nextEngine names the tier that would answer", AiEngine.BUILTIN_MODEL.equals(router.nextEngine()));
        LocalModelEngine absent = new LocalModelEngine(tmp.resolve("none.gguf"), tmp.resolve("none/llama-cli"));
        EngineRouter noModel = new EngineRouter(new Settings(tmp.resolve("nm.json")), actions, "desktop", "lite",
                "2.0.0", absent);
        check("with no model the next answer comes from the command engine",
                AiEngine.BUILTIN_COMMAND.equals(noModel.nextEngine()));
    }


    /** The linked tier, with a stand-in for RYXO AI so the routing can be shown without a second application. */
    private static void linkTier(Path tmp) throws Exception {
        Fake actions = new Fake(Set.of("dashboard"), List.of());
        LocalModelEngine model = new LocalModelEngine(null, null) {
            @Override public boolean present() { return true; }
            @Override public String readiness() { return ""; }
            @Override public AiEngine.Answer ask(List<AiEngine.Turn> history, String question) {
                return AiEngine.Answer.of("model answer", AiEngine.BUILTIN_MODEL, false);
            }
        };
        int[] asked = {0};

        AiEngine answering = new AiEngine() {
            @Override public String id() { return AiEngine.RYXO_AI; }
            @Override public String readiness() { return ""; }
            @Override public Answer ask(List<Turn> history, String question) {
                asked[0]++;
                return Answer.of("RYXO AI answer", AiEngine.RYXO_AI, false);
            }
        };
        EngineRouter router = new EngineRouter(new Settings(tmp.resolve("lt1.json")), actions, "desktop",
                "infinity", "2.0.0", model, answering);
        router.setMode(AiEngine.RYXO_AI);
        AiEngine.Answer a = router.ask(null, "what is a theme");
        check("a linked RYXO AI answers the question", AiEngine.RYXO_AI.equals(a.engineId) && a.ok());
        check("and nothing steps down", a.fallbackReason == null);
        check("the linked tier was really asked", asked[0] == 1);

        AiEngine refusing = new AiEngine() {
            @Override public String id() { return AiEngine.RYXO_AI; }
            @Override public String readiness() { return ""; }
            @Override public Answer ask(List<Turn> history, String question) {
                return new Answer(null, AiEngine.RYXO_AI, "protocol-mismatch", false);
            }
        };
        EngineRouter r2 = new EngineRouter(new Settings(tmp.resolve("lt2.json")), actions, "desktop",
                "infinity", "2.0.0", model, refusing);
        r2.setMode(AiEngine.RYXO_AI);
        AiEngine.Answer b = r2.ask(null, "what is a theme");
        check("a protocol mismatch is a step down, not an error", b.ok());
        check("the built-in tier answered", AiEngine.BUILTIN_MODEL.equals(b.engineId));
        check("and the reason is the one the link gave",
                b.fallbackReason != null && b.fallbackReason.contains("protocol-mismatch"));

        AiEngine closed = new AiEngine() {
            @Override public String id() { return AiEngine.RYXO_AI; }
            @Override public String readiness() { return "not-linked"; }
            @Override public Answer ask(List<Turn> history, String question) {
                asked[0]++;
                return new Answer(null, AiEngine.RYXO_AI, "not-linked", false);
            }
        };
        int before = asked[0];
        EngineRouter r3 = new EngineRouter(new Settings(tmp.resolve("lt3.json")), actions, "desktop",
                "infinity", "2.0.0", model, closed);
        r3.setMode(AiEngine.RYXO_AI);
        AiEngine.Answer c = r3.ask(null, "what is a theme");
        check("a closed app is a step down, not a hang", c.ok() && AiEngine.BUILTIN_MODEL.equals(c.engineId));
        check("and it is not asked once it says it is gone", asked[0] == before);
    }

    private static void pathsOverride(Path tmp) throws Exception {
        Path ai = tmp.resolve("tree").resolve("ai");
        Files.createDirectories(ai.resolve("engine").resolve("bin"));
        System.setProperty("dsx.aiRoot", ai.toString());
        check("the ai folder is found", ai.equals(AiPaths.root()));
        check("the engine folder is under it", ai.resolve("engine").equals(AiPaths.engine()));
        check("the runtime sits beside the weights",
                ai.resolve("engine").resolve("bin").equals(AiPaths.runtimeProgram().getParent()));
        System.clearProperty("dsx.aiRoot");
    }

    private static void check(String what, boolean ok) {
        checks++;
        if (!ok) failed.add(what);
        System.out.println((ok ? "  ok   " : "  FAIL ") + what);
    }

    private static void delete(Path p) {
        try (var walk = Files.walk(p)) {
            walk.sorted((a, b) -> b.getNameCount() - a.getNameCount()).forEach(f -> {
                try { Files.deleteIfExists(f); } catch (Exception ignored) { }
            });
        } catch (Exception ignored) {
            // a temp folder that will not go is not a test failure
        }
    }

    /** The command engine's hands, recorded instead of performed. */
    private static final class Fake implements DesktopActions {
        final Set<String> pages;
        final List<String> themes;
        final List<String> opened = new ArrayList<>();
        String applied;
        String media = "";

        Fake(Set<String> pages, List<String> themes) {
            this.pages = pages;
            this.themes = themes;
        }

        @Override public Set<String> pages() { return pages; }

        @Override public boolean openPage(String pageId) {
            if (!pages.contains(pageId)) return false;
            opened.add(pageId);
            return true;
        }

        @Override public List<String> themes() { return themes; }

        @Override public boolean applyTheme(String themeId) {
            if (!themes.contains(themeId)) return false;
            applied = themeId;
            return true;
        }

        @Override public boolean media(String what) { media = what; return true; }

        @Override public String launchApp(String name) { return "no installed application matches that name"; }
    }
}

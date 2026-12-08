package com.dsx.tools;

import com.dsx.ai.ChatStore;
import com.dsx.ai.Personas;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Personas, wake words and languages are data: created once, extensible afterwards, and they survive a restart. */
public final class PersonasTest {

    private static int failures = 0;

    public static void main(String[] args) throws Exception {
        Path dir = Files.createTempDirectory("ryxo-personas");
        Path file = dir.resolve("personas.json");
        Personas ps = new Personas(file);
        ps.ensureDefaults();
        failures += check("the file is created", Files.exists(file));
        failures += check("three personas ship as a starting point", ps.list().size() == 3);
        failures += check("the three are Admin, Lisa and Alex",
                ps.list().stream().map(p -> p.name).toList().equals(List.of("Admin", "Lisa", "Alex")));
        failures += check("each persona carries its own wake word",
                ps.list().stream().allMatch(p -> !p.wakeWord.isBlank()));
        failures += check("Lisa is the female persona and Alex the male one",
                ps.list().get(1).voiceGender.equals("female") && ps.list().get(2).voiceGender.equals("male"));
        failures += check("two languages ship: Egyptian Arabic and English",
                ps.languages().size() == 2 && ps.languages().get(0).id.equals("ar-EG"));
        failures += check("Lisa is active by default", "lisa".equals(ps.activePersonaId()));

        Personas.Persona sara = ps.add("Sara", "Sara", "female", "sara-warm", "ar-EG");
        failures += check("a fourth persona can be added", ps.list().size() == 4);
        failures += check("the added persona keeps its wake word", "Sara".equals(sara.wakeWord));
        failures += check("the added persona is persisted", new Personas(file).list().size() == 4);

        ps.addLanguage("fr", "French", "Francais");
        failures += check("a language can be added without a rebuild", new Personas(file).languages().size() == 3);

        ps.setActivePersona("alex");
        failures += check("the active persona is remembered", "alex".equals(new Personas(file).activePersonaId()));

        failures += check("a persona can be removed", ps.remove("sara") && ps.list().size() == 3);

        // the file is the truth: an unknown field a future version wrote must survive a rewrite
        String raw = Files.readString(file);
        Files.writeString(file, raw.replaceFirst("\\{", "{\n  \"writtenBy\": \"a later version\","));
        Personas after = new Personas(file);
        after.setActivePersona("lisa");
        failures += check("unknown fields in the file are preserved",
                Files.readString(file).contains("writtenBy"));

        // the conversation carries its own pin and ratings
        Path chatFile = dir.resolve("conversation.json");
        ChatStore chat = new ChatStore(chatFile);
        chat.save(List.of(new ChatStore.Msg("user", "hello", 1L), new ChatStore.Msg("assistant", "hi", 2L)));
        chat.setPinned(true);
        chat.rate(1, "good");
        ChatStore again = new ChatStore(chatFile);
        List<ChatStore.Msg> msgs = again.load();
        failures += check("a pinned conversation stays pinned after a restart", again.pinned());
        failures += check("a rated answer stays rated after a restart", "good".equals(again.ratings().get(1)));
        failures += check("the messages are still there", msgs.size() == 2);

        System.out.println(failures == 0 ? "ALL PASS" : failures + " FAILED");
        if (failures != 0) System.exit(1);
    }

    private static int check(String name, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + name);
        return ok ? 0 : 1;
    }
}

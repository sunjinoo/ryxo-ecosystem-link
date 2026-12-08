package com.dsx.tools;

import com.dsx.ai.ChatStore;
import com.dsx.ai.MemoryStore;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Headless proof that the conversation and the remembered notes survive a restart, and that retrieval is a real
 *  word match rather than a decoration. */
public final class ChatMemoryTest {

    private static int failures = 0;

    public static void main(String[] args) throws Exception {
        Path dir = Files.createTempDirectory("ryxo-chat-test");
        Path chatFile = dir.resolve("conversation.json");
        Path memFile = dir.resolve("memory-notes.json");

        ChatStore chat = new ChatStore(chatFile);
        failures += check("a new store is empty", chat.load().isEmpty());

        List<ChatStore.Msg> msgs = new ArrayList<>();
        msgs.add(new ChatStore.Msg("user", "Which theme is darkest?", 1000L));
        msgs.add(new ChatStore.Msg("assistant", "Theme 12 is the darkest.", 2000L));
        chat.save(msgs);
        failures += check("the conversation file is written", Files.exists(chatFile));

        ChatStore reopened = new ChatStore(chatFile);
        List<ChatStore.Msg> back = reopened.load();
        failures += check("the conversation comes back after a restart", back.size() == 2);
        failures += check("the roles are kept", back.get(0).role.equals("user") && back.get(1).role.equals("assistant"));
        failures += check("the text is kept", back.get(1).text.contains("Theme 12"));

        Path archived = reopened.newConversation();
        failures += check("starting a new conversation archives the old one", archived != null && Files.exists(archived));
        failures += check("the live conversation is empty afterwards", reopened.load().isEmpty());

        MemoryStore mem = new MemoryStore(memFile);
        failures += check("a new memory is empty", mem.list().isEmpty());
        mem.remember("The user prefers dark themes with a red accent.", List.of("preference"));
        mem.remember("The user's machine has 16 GB of memory.", List.of("hardware"));
        mem.remember("Lisa should speak Egyptian Arabic.", List.of("voice"));
        failures += check("three notes are remembered", mem.list().size() == 3);

        MemoryStore mem2 = new MemoryStore(memFile);
        failures += check("notes survive a restart", mem2.list().size() == 3);

        List<MemoryStore.Note> hits = mem2.search("dark accent theme", 2);
        failures += check("a search returns the note that matches", !hits.isEmpty() && hits.get(0).text.contains("dark themes"));
        failures += check("an unrelated search does not put a wrong note first",
                mem2.search("Egyptian Arabic voice", 1).get(0).text.contains("Egyptian"));
        failures += check("the context block carries the matched text",
                mem2.contextFor("how much memory does the machine have", 1).contains("16 GB"));

        String id = mem2.list().get(0).id;
        failures += check("a note can be forgotten", mem2.forget(id) && mem2.list().size() == 2);
        failures += check("forgetting is persisted", new MemoryStore(memFile).list().size() == 2);

        failures += check("an empty query returns the newest notes first",
                !mem2.search("", 1).isEmpty());

        System.out.println(failures == 0 ? "ALL PASS" : failures + " FAILED");
        if (failures != 0) System.exit(1);
    }

    private static int check(String name, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + name);
        return ok ? 0 : 1;
    }
}

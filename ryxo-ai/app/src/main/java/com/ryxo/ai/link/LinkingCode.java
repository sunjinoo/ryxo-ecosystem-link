package com.ryxo.ai.link;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

/**
 * The AI side of the ecosystem linking code: the one swappable module the rest of the app talks to.
 *
 * <p>What is settled: every Infinity edition and selected Max editions carry one code, stored encrypted in a file in
 * the settings folder; each app reads the other app's copy and links; an app without the code sees nothing.
 *
 * <p>What is not settled, and is deliberately not guessed here: the file's name, the settings-folder path it sits in,
 * the encryption scheme and its key, what "links" means on the wire (a file both read, or a handshake over the local
 * socket the bridge already uses), and what an app does when the two copies differ. Those come from the contract.
 * Until they do, the installed source is {@link Absent}, so the app carries no code and therefore sees nothing, which
 * is the correct behaviour for an app without one.
 */
public final class LinkingCode {

    /**
     * The facts this module needs from the linking-code section of the contract before it can be finished. Kept in
     * code so the answer cannot drift from the implementation.
     */
    public static final String[] NEEDS = {
            "the file's name and the settings-folder path it sits in, per platform",
            "the file's format and the encryption scheme, including how the key is derived and where it lives",
            "whether the code is the same value in every edition or issued per app, and what identifies an app",
            "how the other app's copy is read: by path, or through the local socket the bridge already uses",
            "what a successful link grants, and what an app does when the two copies differ or one is missing",
            "whether the code is revocable, and what revoking it must erase"
    };

    private LinkingCode() { }

    /** A source that carries no code, with the reason it has none. */
    public static final class Absent implements LinkCodeSource {
        private final String reason;

        public Absent(String reason) {
            this.reason = reason == null || reason.isEmpty() ? "no linking code" : reason;
        }

        @Override public Optional<byte[]> read() { return Optional.empty(); }

        @Override public String where() { return reason; }
    }

    /** A source that reads the stored bytes from one file. The path is passed in: this class knows no default path. */
    public static final class FromFile implements LinkCodeSource {
        private final Path file;

        public FromFile(Path file) {
            this.file = file;
        }

        @Override public Optional<byte[]> read() {
            try {
                if (file == null || !Files.isRegularFile(file)) return Optional.empty();
                byte[] bytes = Files.readAllBytes(file);
                return bytes.length == 0 ? Optional.empty() : Optional.of(bytes);
            } catch (Exception e) {
                return Optional.empty();
            }
        }

        @Override public String where() {
            return "the linking code file " + (file == null ? "(no path)" : file.getFileName());
        }
    }

    private static volatile LinkCodeSource source =
            new Absent("no linking code: the contract's linking-code section has not arrived");

    /** Replaces the source. Called once at start-up, and by tests. */
    public static void install(LinkCodeSource next) {
        source = next == null ? new Absent("no linking code") : next;
    }

    public static LinkCodeSource source() { return source; }

    /** The code as stored, or empty. Never throws. */
    public static Optional<byte[]> code() { return source.read(); }

    /** Whether this app carries a usable code at all. */
    public static boolean present() { return source.read().isPresent(); }

    /** Where the app looked, for the Settings line and the audit log. */
    public static String where() { return source.where(); }
}

package com.dsx.voice.tts;

import com.dsx.core.AppPaths;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * Keeps the speech model as an optional component: it says what is installed and what is missing, verifies every
 * file against the publisher's checksum, downloads only when the owner asks for it, and removes the model without
 * touching anything else.
 */
public final class NamaaModelManager {

    /** Called as a download moves, so the interface can show real progress rather than a spinner. */
    public interface Progress {
        void update(String what, long done, long total);
    }

    private final TtsModelManifest manifest;

    public NamaaModelManager(TtsModelManifest manifest) {
        this.manifest = manifest;
    }

    public TtsModelManifest manifest() {
        return manifest;
    }

    public Path folder() {
        return AppPaths.root().resolve("models").resolve(manifest.id);
    }

    /** Every file the model needs is present with the publisher's size and checksum. */
    public boolean installed() {
        return verify().isEmpty();
    }

    /** What is wrong with the installed copy, in plain words. Empty means it is complete and verified. */
    public List<String> verify() {
        List<String> problems = new ArrayList<>();
        Path dir = folder();
        if (!Files.isDirectory(dir)) {
            problems.add("the model is not downloaded");
            return problems;
        }
        for (TtsComponent c : manifest.components) {
            Path f = dir.resolve(c.name);
            if (!Files.isRegularFile(f)) {
                if (c.required) problems.add(c.name + " is missing");
                continue;
            }
            try {
                long size = Files.size(f);
                if (size != c.bytes) {
                    if (c.required) problems.add(c.name + " is " + size + " bytes, the publisher's file is " + c.bytes);
                    continue;
                }
                if (!c.sha256.isEmpty() && !c.sha256.equalsIgnoreCase(sha256(f))) {
                    if (c.required) problems.add(c.name + " does not match its published checksum");
                }
            } catch (IOException e) {
                if (c.required) problems.add(c.name + " cannot be read: " + e.getMessage());
            }
        }
        return problems;
    }

    /** One line for the interface: installed and verified, or exactly what is missing. */
    public String state() {
        List<String> problems = verify();
        if (problems.isEmpty()) {
            return manifest.name + " is installed and every file matches its published checksum (" + manifest.humanTotal() + ").";
        }
        return manifest.name + ": " + String.join("; ", problems) + ".";
    }

    /** Deletes the model files. Nothing else in the app is touched, and Lisa keeps working without them. */
    public void remove() throws IOException {
        Path dir = folder();
        if (!Files.exists(dir)) return;
        try (Stream<Path> s = Files.walk(dir)) {
            List<Path> all = s.sorted(java.util.Comparator.reverseOrder()).toList();
            for (Path p : all) Files.deleteIfExists(p);
        }
    }

    /**
     * Downloads the files the manifest lists, verifying each against its checksum before it is kept. Files already
     * present and correct are skipped, so an interrupted download resumes where it stopped.
     */
    public void download(Progress progress) throws Exception {
        Path dir = folder();
        Files.createDirectories(dir);
        long total = manifest.requiredBytes();
        long done = 0;
        HttpClient client = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(Duration.ofSeconds(30)).build();
        for (TtsComponent c : manifest.components) {
            Path target = dir.resolve(c.name);
            if (Files.isRegularFile(target) && Files.size(target) == c.bytes
                    && (c.sha256.isEmpty() || c.sha256.equalsIgnoreCase(sha256(target)))) {
                done += c.bytes;
                if (progress != null) progress.update(c.name + " already here", done, total);
                continue;
            }
            URI uri = URI.create(manifest.sourceUrl + "/resolve/" + manifest.revision + "/" + c.name);
            HttpRequest request = HttpRequest.newBuilder(uri).timeout(Duration.ofMinutes(30)).GET().build();
            Path part = dir.resolve(c.name + ".part");
            HttpResponse<InputStream> response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
            if (response.statusCode() != 200) {
                throw new IOException("the download of " + c.name + " answered " + response.statusCode());
            }
            try (InputStream in = response.body(); OutputStream out = Files.newOutputStream(part)) {
                byte[] buf = new byte[1 << 20];
                long got = 0;
                int n;
                while ((n = in.read(buf)) > 0) {
                    out.write(buf, 0, n);
                    got += n;
                    if (progress != null) progress.update(c.name, done + got, total);
                }
            }
            long size = Files.size(part);
            if (size != c.bytes) {
                Files.deleteIfExists(part);
                throw new IOException(c.name + " arrived as " + size + " bytes instead of " + c.bytes);
            }
            if (!c.sha256.isEmpty()) {
                String hash = sha256(part);
                if (!c.sha256.equalsIgnoreCase(hash)) {
                    Files.deleteIfExists(part);
                    throw new IOException(c.name + " did not match its published checksum, so it was deleted");
                }
            }
            Files.move(part, target, StandardCopyOption.REPLACE_EXISTING);
            done += c.bytes;
            if (progress != null) progress.update(c.name + " verified", done, total);
        }
    }

    public static String sha256(Path file) throws IOException {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            try (InputStream in = Files.newInputStream(file)) {
                byte[] buf = new byte[1 << 20];
                int n;
                while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
            }
            StringBuilder b = new StringBuilder();
            for (byte x : md.digest()) b.append(String.format("%02x", x));
            return b.toString();
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IOException("SHA-256 is not available in this Java runtime", e);
        }
    }
}

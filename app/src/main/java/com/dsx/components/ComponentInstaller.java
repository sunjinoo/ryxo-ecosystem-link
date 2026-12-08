package com.dsx.components;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Fetches a component's files, checks each one against the checksum its publisher declares, packs them into a single
 * payload and hands it to the store. A file that fails its checksum stops the whole install: a half-verified
 * component is worse than no component.
 */
public final class ComponentInstaller {

    /** One file a component needs, as its publisher serves it. */
    public record RemoteFile(String name, String url, long bytes, String sha256) {
    }

    public interface Progress {
        void update(String what, long done, long total);
    }

    public static final class Result {
        public final boolean ok;
        public final String message;
        public final List<String> files = new ArrayList<>();

        Result(boolean ok, String message) {
            this.ok = ok;
            this.message = message;
        }
    }

    private final ComponentStore store;

    public ComponentInstaller(ComponentStore store) {
        this.store = store;
    }

    /** Downloads every file, verifies it, packs the component and installs it. */
    public Result install(Component c, List<RemoteFile> files, Progress progress) {
        if (files.isEmpty()) return new Result(false, c.name + " has no files listed, so nothing was downloaded");
        long total = 0;
        for (RemoteFile f : files) total += f.bytes;
        List<Path> got = new ArrayList<>();
        Path work = null;
        try {
            work = Files.createTempDirectory("ryxo-component-" + c.id + "-");
            HttpClient client = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL)
                    .connectTimeout(Duration.ofSeconds(30)).build();
            long done = 0;
            for (RemoteFile f : files) {
                Path target = work.resolve(f.name);
                HttpRequest request = HttpRequest.newBuilder(URI.create(f.url)).timeout(Duration.ofMinutes(30)).GET().build();
                HttpResponse<InputStream> response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
                if (response.statusCode() != 200) {
                    return new Result(false, f.name + " answered " + response.statusCode() + ", so nothing was installed");
                }
                try (InputStream in = response.body(); OutputStream out = Files.newOutputStream(target)) {
                    byte[] buf = new byte[1 << 20];
                    long gotBytes = 0;
                    int n;
                    while ((n = in.read(buf)) > 0) {
                        out.write(buf, 0, n);
                        gotBytes += n;
                        if (progress != null) progress.update(f.name, done + gotBytes, total);
                    }
                }
                long size = Files.size(target);
                if (f.bytes > 0 && size != f.bytes) {
                    return new Result(false, f.name + " arrived as " + size + " bytes instead of " + f.bytes + ", so nothing was installed");
                }
                if (!f.sha256.isEmpty() && !f.sha256.equalsIgnoreCase(ComponentStore.sha256(target))) {
                    return new Result(false, f.name + " did not match its published checksum, so nothing was installed");
                }
                got.add(target);
                done += f.bytes;
            }
            Result packed = packAndInstall(c, got);
            return packed;
        } catch (Exception e) {
            return new Result(false, "the download failed: " + e.getMessage());
        } finally {
            deleteTree(work);
        }
    }

    /** Packs files that are already on disk - a bundled payload, or files a download just produced. */
    public Result packAndInstall(Component c, List<Path> files) {
        if (files.isEmpty()) return new Result(false, c.name + " has no files, so nothing was installed");
        Path zip = null;
        try {
            zip = Files.createTempFile("ryxo-" + c.id + "-", ".payload");
            try (ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(zip))) {
                for (Path f : files) {
                    out.putNextEntry(new ZipEntry(f.getFileName().toString()));
                    Files.copy(f, out);
                    out.closeEntry();
                }
            }
            store.install(c, zip);
            Result r = new Result(true, c.name + " is installed and encrypted at rest");
            for (Path f : files) r.files.add(f.getFileName().toString());
            return r;
        } catch (IOException e) {
            return new Result(false, "the component could not be installed: " + e.getMessage());
        } finally {
            if (zip != null) {
                try { Files.deleteIfExists(zip); } catch (IOException ignored) { }
            }
        }
    }

    private static void deleteTree(Path dir) {
        if (dir == null || !Files.exists(dir)) return;
        try (var s = Files.walk(dir)) {
            List<Path> all = s.sorted(java.util.Comparator.reverseOrder()).toList();
            for (Path p : all) Files.deleteIfExists(p);
        } catch (IOException ignored) {
        }
    }
}

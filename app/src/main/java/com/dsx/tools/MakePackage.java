package com.dsx.tools;

import com.dsx.core.Json;
import com.dsx.pkg.RyxoPackage;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Build-time packager. Not shipped in the application: it is run by the publisher, with the publisher's own
 * private key, to turn a manifest plus a folder of files into a signed .ryxotheme package.
 *
 *   MakePackage <out.ryxotheme> <manifest.json> <files-dir> <publisher-key.pk8> <install-key-file>
 *
 * The private key never enters the source tree and is never read by the application.
 */
public final class MakePackage {

    public static void main(String[] args) throws Exception {
        if (args.length < 5) {
            System.out.println("usage: MakePackage <out.ryxotheme> <manifest.json> <files-dir> <publisher-key.pk8> <install-key>");
            System.exit(2);
        }
        Path out = Paths.get(args[0]);
        Path manifestFile = Paths.get(args[1]);
        Path filesDir = Paths.get(args[2]);
        Path privateKey = Paths.get(args[3]);
        Path installKey = Paths.get(args[4]);

        Map<String, Object> manifest = Json.parseObject(Files.readString(manifestFile, StandardCharsets.UTF_8));
        // the files are never read into memory here: a 491 MB payload would not fit
        Map<String, Path> onDisk = new LinkedHashMap<>();
        long total = 0;
        for (Object o : Json.list(manifest, "components")) {
            @SuppressWarnings("unchecked") Map<String, Object> c = (Map<String, Object>) o;
            String id = Json.str(c, "id", "");
            Path src = filesDir.resolve(id);
            if (!Files.isRegularFile(src)) {
                System.out.println("missing component file: " + src);
                System.exit(1);
            }
            onDisk.put(id, src);
            total += Files.size(src);
        }

        PrivateKey key = KeyFactory.getInstance("Ed25519")
                .generatePrivate(new PKCS8EncodedKeySpec(Files.readAllBytes(privateKey)));
        com.dsx.pkg.LocalKeyProvider install = new com.dsx.pkg.LocalKeyProvider(installKey);
        if (total > 64L * 1024 * 1024) {
            RyxoPackage.writeStreaming(out, manifest, onDisk, install.key(), key);
        } else {
            Map<String, byte[]> inMemory = new LinkedHashMap<>();
            for (Map.Entry<String, Path> e : onDisk.entrySet()) inMemory.put(e.getKey(), Files.readAllBytes(e.getValue()));
            RyxoPackage.write(out, manifest, inMemory, install.key(), key);
        }

        System.out.println("wrote " + out + "  " + Files.size(out) + " bytes  " + onDisk.size() + " components");
        System.out.println("sha256 " + RyxoPackage.sha256File(out));
    }

    private MakePackage() { }
}

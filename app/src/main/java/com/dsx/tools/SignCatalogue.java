package com.dsx.tools;

import com.dsx.core.Json;
import com.dsx.pkg.OfficialCatalogue;
import com.dsx.pkg.PackageSignature;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.util.Base64;
import java.util.List;
import java.util.Map;

/** Publisher tool: make a key, sign the official catalogue, and check a catalogue the way the app does. */
public final class SignCatalogue {

    public static void main(String[] args) throws Exception {
        String mode = args.length > 0 ? args[0] : "help";
        switch (mode) {
            case "keygen": {
                Path dir = Path.of(args.length > 1 ? args[1] : ".");
                Files.createDirectories(dir);
                KeyPair kp = PackageSignature.generate();
                Files.writeString(dir.resolve("publisher-private.key"), PackageSignature.encode(kp.getPrivate()));
                Files.writeString(dir.resolve("publisher-public.key"), PackageSignature.encode(kp.getPublic()));
                System.out.println("private key: " + dir.resolve("publisher-private.key"));
                System.out.println("public key:  " + dir.resolve("publisher-public.key"));
                break;
            }
            case "sign": {
                Path cat = Path.of(args[1]);
                Path keyFile = Path.of(args[2]);
                Map<String, Object> root = Json.parseObject(Files.readString(cat));
                List<Object> entries = Json.list(root, "entries");
                String canonical = OfficialCatalogue.canonical(entries == null ? List.of() : entries);
                String sig = PackageSignature.sign(canonical, PackageSignature.privateKey(Files.readString(keyFile)));
                root.put("signature", sig);
                Files.writeString(cat, Json.write(root), StandardCharsets.UTF_8);
                System.out.println("signed " + cat + " (" + (entries == null ? 0 : entries.size()) + " entries)");
                break;
            }
            case "check": {
                Path cat = Path.of(args[1]);
                Path pub = Path.of(args[2]);
                var key = PackageSignature.publicKey(Files.readString(pub));
                OfficialCatalogue c = OfficialCatalogue.load(cat, key);
                System.out.println("status: " + c.status + " - " + c.detail);
                for (OfficialCatalogue.Entry e : c.entries) System.out.println("  " + e);
                break;
            }
            default:
                System.out.println("usage: keygen <dir> | sign <catalogue.json> <private.key> | check <catalogue.json> <public.key>");
        }
    }
}

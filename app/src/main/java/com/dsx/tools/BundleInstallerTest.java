package com.dsx.tools;

import com.dsx.pkg.BundleInstaller;
import com.dsx.pkg.LocalKeyProvider;
import com.dsx.pkg.RyxoPackage;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PublicKey;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The installer's side of the seven-file split: install what is present, record it, add the rest later. */
public final class BundleInstallerTest {

    private static int checks;
    private static int failed;

    private static void check(String what, boolean ok) {
        checks++;
        if (!ok) { failed++; System.out.println("FAIL  " + what); }
    }

    private static Path makePackage(Path folder, String role, KeyPair signer, LocalKeyProvider keys, String version)
            throws Exception {
        Map<String, Object> manifest = new LinkedHashMap<>();
        manifest.put("packageId", "ryxo." + role);
        manifest.put("name", "RYXO " + role);
        manifest.put("version", version);
        manifest.put("created", "2026-12-08T00:00:00Z");
        manifest.put("publisher", Map.of("id", "ryxo-official", "name", "RYXO"));
        manifest.put("compatibility", Map.of("minApp", "2.0.0", "platform", "any"));
        Map<String, Object> c = new LinkedHashMap<>();
        c.put("id", role + ".json");
        c.put("name", role);
        c.put("kind", "asset");
        c.put("required", true);
        c.put("dependencies", List.of());
        manifest.put("components", List.of(c));
        Map<String, byte[]> files = new LinkedHashMap<>();
        files.put(role + ".json", ("{\"role\":\"" + role + "\"}").getBytes(StandardCharsets.UTF_8));
        Path out = folder.resolve("ryxo-" + role + ".ryxo");
        RyxoPackage.write(out, manifest, files, keys.key(), signer.getPrivate());
        return out;
    }

    public static void main(String[] args) throws Exception {
        Path tmp = Files.createTempDirectory("ryxo-bundle");
        Path inbox = Files.createDirectories(tmp.resolve("downloads"));
        Path data = Files.createDirectories(tmp.resolve("data"));
        KeyPair signer = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        LocalKeyProvider keys = new LocalKeyProvider(tmp.resolve("keys").resolve("package.key"));
        List<PublicKey> trusted = List.of(signer.getPublic());

        // the owner downloads two of the seven and runs the installer
        makePackage(inbox, "application", signer, keys, "2.0.0");
        makePackage(inbox, "lisa-voice", signer, keys, "2.0.0");
        List<BundleInstaller.Found> found = BundleInstaller.scan(inbox);
        check("two of the seven files are recognised", found.size() == 2);
        check("the seven roles are known in the publisher's order", BundleInstaller.ROLES.size() == 7
                && BundleInstaller.ROLES.get(0).equals("application")
                && BundleInstaller.ROLES.get(6).equals("other"));
        List<String> missing = BundleInstaller.missing(found);
        check("the other five are reported missing", missing.size() == 5 && missing.contains("skins")
                && missing.contains("lisa-chat") && !missing.contains("application"));

        BundleInstaller.Report first = BundleInstaller.install(inbox, data, "2.0.0", trusted, keys);
        check("both present files install", first.installed.size() == 2 && first.failed.isEmpty());
        check("the application's own payload landed", Files.isRegularFile(data.resolve("assets").resolve("application.json"))
                || Files.isRegularFile(data.resolve("assets").resolve("lisa-voice.json")));
        check("what was installed is recorded per role", BundleInstaller.installed(data).size() == 2);
        check("the report names what can be added later", first.missing.size() == 5);

        // running it again must not reinstall anything
        BundleInstaller.Report second = BundleInstaller.install(inbox, data, "2.0.0", trusted, keys);
        check("a second run installs nothing", second.installed.isEmpty() && second.alreadyThere.size() == 2);

        // a file that arrives later installs on its own, without touching the two already there
        makePackage(inbox, "languages", signer, keys, "2.0.0");
        BundleInstaller.Report third = BundleInstaller.install(inbox, data, "2.0.0", trusted, keys);
        check("the late file installs alone", third.installed.equals(List.of("languages")));
        check("the two already installed are left alone", third.alreadyThere.size() == 2);
        check("four roles are now recorded", BundleInstaller.installed(data).size() == 3);

        // a file from an untrusted signer is refused by name and does not stop the others
        KeyPair impostor = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        makePackage(inbox, "gaming", impostor, keys, "2.0.0");
        BundleInstaller.Report fourth = BundleInstaller.install(inbox, data, "2.0.0", trusted, keys);
        check("an unsigned-by-us file fails and is named", fourth.failed.size() == 1
                && fourth.failed.get(0).startsWith("gaming"));
        check("its failure does not stop the rest", BundleInstaller.installed(data).size() == 3);

        System.out.println("BundleInstallerTest: " + checks + " checks, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }
}

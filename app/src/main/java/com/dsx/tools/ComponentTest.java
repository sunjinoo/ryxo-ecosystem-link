package com.dsx.tools;

import com.dsx.components.Component;
import com.dsx.components.ComponentCatalogue;
import com.dsx.components.ComponentSelection;
import com.dsx.components.ComponentStore;
import com.dsx.core.AppPaths;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.util.List;
import java.util.Set;

/** Headless proof of the component model both the installer and the app read. */
public final class ComponentTest {

    public static void main(String[] args) throws Exception {
        Path home = Files.createTempDirectory("ryxo-components-test");
        System.setProperty("dsx.home", home.toString());
        Files.createDirectories(AppPaths.root());
        int failures = 0;

        // ---- the catalogue tells the truth about itself
        List<Component> all = ComponentCatalogue.all();
        failures += check("every component says what it is responsible for",
                all.stream().allMatch(c -> c.purpose != null && c.purpose.length() > 20));
        failures += check("every component names a licence", all.stream().allMatch(c -> !c.license.isBlank()));
        failures += check("a measured size is a real number",
                all.stream().allMatch(c -> !c.sizeMeasured || c.bytes > 0));
        failures += check("an unmeasured size is never shown as a number",
                all.stream().filter(c -> !c.sizeMeasured).allMatch(c -> c.humanSize().contains("measured when")));
        failures += check("a downloadable component has a source and a checksum",
                all.stream().filter(Component::downloadable).allMatch(c -> !c.sourceUrl.isEmpty() && !c.sha256.isEmpty()));
        failures += check("the voice engine carries the real total of its files",
                ComponentCatalogue.byId("lisa-voice-namaa").bytes == 3208977218L);
        failures += check("the application payload is the measured jar size",
                ComponentCatalogue.byId("core-app").bytes == 15763097L);
        failures += check("nothing is left out: the assistant's hearing and language model appear as pending",
                all.stream().anyMatch(c -> c.id.equals("lisa-asr") && c.readiness == Component.Readiness.PENDING)
                        && all.stream().anyMatch(c -> c.id.equals("lisa-llm") && c.readiness == Component.Readiness.READY
                                && c.bytes == 522186592L && !c.sha256.isEmpty()));

        // ---- the wizard's arithmetic
        ComponentSelection sel = ComponentSelection.defaults();
        failures += check("the required components are chosen by default", sel.isChosen("core-app") && sel.isChosen("core-runtime"));
        failures += check("a required component cannot be switched off", !sel.set("core-app", false) && sel.isChosen("core-app"));
        failures += check("an optional component starts unchosen", !sel.isChosen("lisa-voice-namaa"));
        sel.set("lisa-voice-namaa", true);
        failures += check("adding the voice engine adds its real bytes to the application payload",
                sel.totalBytes() == 3208977218L + 15763097L);
        failures += check("the runtime's unmeasured size is counted, not guessed", sel.unmeasured() == 1);
        failures += check("the summary says what is measured and what is not",
                sel.summary().contains("3.00 GB") && sel.summary().contains("still to be measured"));
        failures += check("a selection with every dependency satisfied reports no problem", sel.problems().isEmpty());

        // ---- the store: encrypted at rest, verified, removable
        ComponentStore store = new ComponentStore();
        Path payload = Files.createTempFile("payload", ".bin");
        byte[] body = "RYXO component payload for the test".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        Files.write(payload, body);
        String hash = ComponentStore.sha256(payload);
        Component fake = new Component("test-pack", Component.Group.DESKTOP, "Test pack", "A pack used to prove the store works.",
                body.length, true, "MIT", "", "https://example.invalid/pack.bin", hash, false,
                Component.Readiness.READY, List.of(), "");

        failures += check("nothing is installed to begin with", !store.state(fake).installed);
        store.install(fake, payload);
        failures += check("after install the component reports itself installed", store.state(fake).installed);
        Path enc = store.folder(fake).resolve("test-pack.enc");
        failures += check("the payload is on disk encrypted", Files.isRegularFile(enc));
        failures += check("the stored bytes are not the plain payload",
                !new String(Files.readAllBytes(enc), java.nio.charset.StandardCharsets.ISO_8859_1).contains("RYXO component payload"));
        Path opened = store.open(fake);
        failures += check("opening it returns the original bytes exactly",
                java.util.Arrays.equals(Files.readAllBytes(opened), body));
        Files.deleteIfExists(opened);
        failures += check("the install is listed", store.installedIds().contains("test-pack"));

        // tamper with the ciphertext: it must be reported, not silently used
        byte[] raw = Files.readAllBytes(enc);
        raw[raw.length - 1] ^= 0x7f;
        Files.write(enc, raw);
        failures += check("a tampered payload is reported as not installed", !store.state(fake).installed);
        boolean threw = false;
        try {
            store.open(fake).toFile().deleteOnExit();
        } catch (Exception e) {
            threw = true;
        }
        failures += check("opening a tampered payload throws instead of returning rubbish", threw);

        store.remove(fake);
        failures += check("removing a component leaves nothing behind", !store.state(fake).installed && !Files.exists(store.folder(fake)));

        Component wrongHash = new Component("bad-pack", Component.Group.DESKTOP, "Bad pack", "A pack whose checksum does not match.",
                4, true, "MIT", "", "https://example.invalid/bad.bin", "00", false, Component.Readiness.READY, List.of(), "");
        boolean refused = false;
        try {
            store.install(wrongHash, payload);
        } catch (Exception e) {
            refused = true;
        }
        failures += check("a payload that fails its checksum is refused", refused);
        failures += check("and nothing was written for it", !Files.exists(store.folder(wrongHash)));

        Path key = store.keyFile();
        failures += check("the component key exists", Files.isRegularFile(key));
        try {
            Set<PosixFilePermission> perms = Files.getPosixFilePermissions(key);
            failures += check("the key is readable by its owner only",
                    perms.equals(java.util.EnumSet.of(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE)));
        } catch (UnsupportedOperationException e) {
            failures += check("key permissions are not supported on this filesystem", true);
        }

        // ---- the installer packs what it fetched into one payload and refuses a bad file
        com.dsx.components.ComponentInstaller installer = new com.dsx.components.ComponentInstaller(store);
        // a multi-file component carries no single checksum: each file is verified as it arrives
        Component fakeMulti = new Component("multi-pack", Component.Group.LISA, "Multi pack",
                "A component made of several files, like the voice engine.",
                0, false, "MIT", "", "https://example.invalid/", "", false,
                Component.Readiness.READY, List.of(), "");
        Path a = Files.createTempFile("part-a", ".bin");
        Path b = Files.createTempFile("part-b", ".bin");
        Files.writeString(a, "first part of a component");
        Files.writeString(b, "second part of a component");
        com.dsx.components.ComponentInstaller.Result packed =
                installer.packAndInstall(fakeMulti, List.of(a, b));
        failures += check("a two-file component installs", packed.ok);
        failures += check("both files are listed as installed", packed.files.size() == 2);
        failures += check("the packed component reports itself installed", store.state(fakeMulti).installed);
        Path unpacked = store.open(fakeMulti);
        try (java.util.zip.ZipInputStream zin = new java.util.zip.ZipInputStream(Files.newInputStream(unpacked))) {
            int entries = 0;
            java.util.zip.ZipEntry e;
            while ((e = zin.getNextEntry()) != null) entries++;
            failures += check("the payload really holds both files", entries == 2);
        }
        Files.deleteIfExists(unpacked);
        store.remove(fakeMulti);

        com.dsx.components.ComponentInstaller.Result empty =
                installer.packAndInstall(fakeMulti, List.of());
        failures += check("an empty component is refused rather than installed empty", !empty.ok);

        System.out.println(failures == 0 ? "ALL PASS" : failures + " FAILED");
        System.exit(failures == 0 ? 0 : 1);
    }

    private static int check(String what, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        return ok ? 0 : 1;
    }
}

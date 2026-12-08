package com.dsx.tools;

import com.dsx.core.AppPaths;
import com.dsx.recovery.Backup;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Headless proof of the backup and restore path, run against a scratch data folder. */
public final class BackupTest {

    public static void main(String[] args) throws Exception {
        Path home = Files.createTempDirectory("ryxo-backup-test");
        System.setProperty("dsx.home", home.toString());
        int failures = 0;

        Files.createDirectories(AppPaths.root());
        Files.writeString(AppPaths.root().resolve("settings.properties"), "ui.language=en\nui.theme=01\n");
        Files.createDirectories(AppPaths.root().resolve("profiles"));
        Files.writeString(AppPaths.root().resolve("profiles/work.properties"), "name=Work\n");
        Files.writeString(AppPaths.root().resolve("ai.key"), "sk-secret-value");
        Files.writeString(AppPaths.root().resolve("ryxo.log"), "log line\n");

        Backup.Summary made = Backup.create("1.0");
        List<String> names = made.entries.stream().map(e -> e.name).toList();
        failures += check("backup holds the settings file", names.contains("settings.properties"));
        failures += check("backup holds the profile", names.contains("profiles/work.properties"));
        failures += check("backup leaves the model key out", !names.contains("ai.key"));
        failures += check("backup leaves the log out", !names.contains("ryxo.log"));

        Backup.Summary read = Backup.inspect(made.file);
        failures += check("an intact backup verifies", read.verified());
        failures += check("the manifest keeps the app version", "1.0".equals(read.version));

        // change the data folder, then restore and see the old values come back
        Files.writeString(AppPaths.root().resolve("settings.properties"), "ui.language=ar\n");
        Files.delete(AppPaths.root().resolve("profiles/work.properties"));
        List<String> written = Backup.restore(made.file, "1.0");
        failures += check("restore reports what it wrote", written.contains("settings.properties"));
        failures += check("restore brings the settings back",
                Files.readString(AppPaths.root().resolve("settings.properties")).contains("ui.language=en"));
        failures += check("restore brings the deleted profile back",
                Files.isRegularFile(AppPaths.root().resolve("profiles/work.properties")));
        failures += check("restore keeps the model key untouched",
                Files.isRegularFile(AppPaths.root().resolve("ai.key")));
        failures += check("restore leaves a before-restore copy behind",
                Backup.history().stream().anyMatch(p -> p.getFileName().toString().startsWith("before-restore-")));

        // a damaged backup must be refused, not half applied
        Path damaged = Files.createTempFile("damaged", ".ryxobackup");
        Files.writeString(damaged, "not a zip at all");
        boolean refused = false;
        try {
            Backup.restore(damaged, "1.0");
        } catch (Exception e) {
            refused = true;
        }
        failures += check("a damaged file is refused", refused);

        System.out.println(failures == 0 ? "ALL PASS" : failures + " FAILED");
        System.exit(failures == 0 ? 0 : 1);
    }

    private static int check(String what, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        return ok ? 0 : 1;
    }
}

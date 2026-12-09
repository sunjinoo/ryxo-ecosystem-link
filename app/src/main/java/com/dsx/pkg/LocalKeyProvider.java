package com.dsx.pkg;

import com.dsx.core.AppPaths;
import com.dsx.core.Log;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.SecureRandom;
import java.util.Set;

/**
 * The key provider used when the operating system offers no keystore this build can reach.
 *
 * The key is 32 random bytes generated once on this installation and kept in a file only the account that runs
 * RYXO can read. That stops another local account and anything that reads the data folder casually. It does not
 * stop code already running as this user, and this class says so instead of implying otherwise.
 */
public final class LocalKeyProvider implements KeyProvider {

    private final Path keyFile;
    private SecretKey cached;

    public LocalKeyProvider() { this(AppPaths.root().resolve("keys").resolve("package.key")); }

    public LocalKeyProvider(Path keyFile) { this.keyFile = keyFile; }

    public Path keyFile() { return keyFile; }

    @Override
    public synchronized SecretKey key() throws PackageException {
        if (cached != null) return cached;
        try {
            if (Files.exists(keyFile) && Files.size(keyFile) == 32) {
                cached = new SecretKeySpec(Files.readAllBytes(keyFile), "AES");
                return cached;
            }
            Files.createDirectories(keyFile.getParent());
            byte[] raw = new byte[32];
            new SecureRandom().nextBytes(raw);
            Files.write(keyFile, raw);
            restrict(keyFile);
            cached = new SecretKeySpec(raw, "AES");
            Log.info("package key created at " + keyFile);
            return cached;
        } catch (Exception e) {
            throw new PackageException(PackageException.Reason.IO, e);
        }
    }

    private static void restrict(Path f) {
        try {
            Set<PosixFilePermission> perms = PosixFilePermissions.fromString("rw-------");
            Files.setPosixFilePermissions(f, perms);
        } catch (UnsupportedOperationException e) {
            // no POSIX permissions on this filesystem; the file is still inside the user's own data folder
            Log.warn("this filesystem cannot restrict the package key file to its owner");
        } catch (Exception e) {
            Log.warn("could not restrict the package key file: " + e.getMessage());
        }
    }

    @Override
    public String description() {
        return "The package key is generated on this installation and kept in " + keyFile
                + ", readable only by your account. No operating-system keystore was available, so this protects"
                + " the file from other accounts, not from code already running as you.";
    }
}

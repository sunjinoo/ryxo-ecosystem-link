package com.dsx.platform;

import com.dsx.core.Log;
import com.dsx.core.PlatformInfo;
import com.sun.jna.platform.win32.Advapi32Util;
import com.sun.jna.platform.win32.WinReg;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;

/**
 * The uninstall entry the old Setup.cmd installer wrote, and only that one.
 *
 * <p>Up to 2.5.5 the Windows package installed through a batch script: it copied the app into
 * {@code %LOCALAPPDATA%\Ryxo} and wrote {@code HKCU\Software\Microsoft\Windows\CurrentVersion\Uninstall\Ryxo}, whose
 * uninstall string runs {@code %APPDATA%\Ryxo\ryxo-uninstall.cmd}. The installer that replaces it is a real Windows
 * setup: it puts the app in the same folder and registers its own entry elsewhere, and it knows nothing about the
 * older one. On a machine that had a Setup.cmd build, that older entry therefore stays behind - a second RYXO in Add
 * or remove programs, pointing at a script the new install does not ship.
 *
 * <p>So the app removes it, once, at startup, and only when every part of it says it is that entry: the name is
 * {@code Ryxo <version> (<edition>)}, the uninstall string names {@code ryxo-uninstall}, and the file it names is not
 * there. Anything that does not match all three is left exactly as it is, because a key under a name this app likes
 * is not proof that this app wrote it.
 */
public final class LegacyInstallEntry {

    static final String KEY = "Software\\Microsoft\\Windows\\CurrentVersion\\Uninstall\\Ryxo";

    private LegacyInstallEntry() {
    }

    /** True when a stale entry was found and removed. Never throws: a cleanup that fails must not stop a start. */
    public static boolean removeIfStale() {
        if (!PlatformInfo.WINDOWS) return false;
        try {
            if (!Advapi32Util.registryKeyExists(WinReg.HKEY_CURRENT_USER, KEY)) return false;
            String display = stringValue("DisplayName");
            String uninstall = stringValue("UninstallString");
            if (display == null || !display.startsWith("Ryxo ")) {
                Log.info("uninstall entry " + KEY + " is not the old installer's; left alone");
                return false;
            }
            if (uninstall == null || !uninstall.toLowerCase(Locale.ROOT).contains("ryxo-uninstall")) {
                Log.info("uninstall entry " + KEY + " does not point at ryxo-uninstall.cmd; left alone");
                return false;
            }
            Path script = pathIn(uninstall);
            if (script == null) {
                Log.info("uninstall entry " + KEY + " names no path that can be read; left alone");
                return false;
            }
            if (Files.exists(script)) {
                // The old uninstaller is still on disk, so the old install is still a real install. Not ours to touch.
                Log.info("uninstall entry " + KEY + " still has its uninstaller at " + script + "; left alone");
                return false;
            }
            Advapi32Util.registryDeleteKey(WinReg.HKEY_CURRENT_USER, KEY);
            boolean gone = !Advapi32Util.registryKeyExists(WinReg.HKEY_CURRENT_USER, KEY);
            Log.info("removed the stale uninstall entry " + KEY + " left by the old Setup.cmd install"
                    + (gone ? "" : " (it is still there after the delete)"));
            return gone;
        } catch (Throwable t) {
            Log.warn("could not check the old uninstall entry: " + t);
            return false;
        }
    }

    private static String stringValue(String name) {
        try {
            if (!Advapi32Util.registryValueExists(WinReg.HKEY_CURRENT_USER, KEY, name)) return null;
            return Advapi32Util.registryGetStringValue(WinReg.HKEY_CURRENT_USER, KEY, name);
        } catch (Throwable t) {
            return null;
        }
    }

    /** The first path in an uninstall string: quoted, or the first token when it is not. */
    static Path pathIn(String uninstall) {
        String s = uninstall.trim();
        String path;
        if (s.startsWith("\"")) {
            int close = s.indexOf('"', 1);
            if (close < 0) return null;
            path = s.substring(1, close);
        } else {
            path = s.split("\\s+")[0];
        }
        if (path.isBlank()) return null;
        try {
            return Paths.get(path);
        } catch (Throwable t) {
            return null;
        }
    }
}

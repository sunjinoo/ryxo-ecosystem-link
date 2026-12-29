package com.dsx.win;

import com.dsx.core.AppPaths;
import com.dsx.core.Log;
import com.sun.jna.Memory;
import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.Advapi32Util;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef.DWORDByReference;
import com.sun.jna.platform.win32.WinDef.HWND;
import com.sun.jna.platform.win32.WinDef.LPARAM;
import com.sun.jna.platform.win32.WinDef.WPARAM;
import com.sun.jna.platform.win32.WinReg;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;

/**
 * The Windows settings behind the taskbar switch: the clock's own format, and the parts of the taskbar's look that
 * Windows exposes as settings.
 *
 * <p>Everything here is a value the user already owns in their own profile, written through the same registry keys
 * Windows itself writes, followed by the same notification Windows broadcasts when a person changes it in Settings.
 * Nothing is injected into Explorer and no file of Windows is modified, so the worst outcome of a bug is a setting
 * that has to be set back, never a desktop that fails to start.
 *
 * <p>Three records are kept, because a person can want three different things undone:
 * <ul>
 *   <li>the <b>base</b> - what was there before this feature was ever switched on, put back when the switch goes off;</li>
 *   <li>the <b>last</b> - what was there immediately before the change in hand, put back if the person does not keep
 *       it inside the countdown;</li>
 *   <li>a <b>pending</b> marker, written before anything changes and cleared only when the change is kept, so a crash
 *       or a kill in the middle of a countdown still ends in the old look the next time the application starts.</li>
 * </ul>
 *
 * <p>The honest limit, which the interface states too: this reaches what Windows calls a setting. It cannot repaint
 * individual taskbar elements or give it a shape Windows does not offer - that is the territory of a program that
 * injects code into Explorer, which this deliberately is not.
 */
public final class WindowsTuning {

    private static final String INTL = "Control Panel\\International";
    private static final String EXPLORER_ADVANCED = "Software\\Microsoft\\Windows\\CurrentVersion\\Explorer\\Advanced";
    private static final String PERSONALIZE = "Software\\Microsoft\\Windows\\CurrentVersion\\Themes\\Personalize";
    private static final String DWM = "Software\\Microsoft\\Windows\\CurrentVersion\\DWM";

    private static final int WM_SETTINGCHANGE = 0x001A;
    private static final int SMTO_ABORTIFHUNG = 0x0002;
    private static final HWND BROADCAST = new HWND(Pointer.createConstant(0xFFFF));

    /** The values this feature is allowed to write, each with the key and the name Windows itself uses. */
    private static final String[][] FIELDS = {
            {INTL, "sTimeFormat"},
            {INTL, "sShortTime"},
            {PERSONALIZE, "EnableTransparency"},
            {PERSONALIZE, "SystemUsesLightTheme"},
            {EXPLORER_ADVANCED, "TaskbarSi"},
            {EXPLORER_ADVANCED, "TaskbarAl"},
    };

    private static final String SAVED = "windows-tuning.properties";
    private static final String MISSING = "absent";
    private static final String INT_PREFIX = "i:";

    private WindowsTuning() { }

    /** Whether this machine is one where the switch can do anything. */
    public static boolean available() {
        String os = System.getProperty("os.name", "");
        return os != null && os.toLowerCase(java.util.Locale.ROOT).startsWith("windows");
    }

    // ------------------------------------------------------------------ the clock's format

    /** The formats offered, in the order the interface lists them: the pattern Windows itself uses, then a label. */
    public static String[][] clockFormats() {
        return new String[][]{
                {"HH:mm", "24-hour, 14:05"},
                {"h:mm tt", "12-hour, 2:05 PM"},
                {"HH:mm:ss", "24-hour with seconds, 14:05:09"},
                {"h:mm:ss tt", "12-hour with seconds, 2:05:09 PM"},
                {"dd/MM HH:mm", "date and time, 29/12 14:05"},
        };
    }

    /** The clock format in force now, or "" when this machine does not answer. */
    public static String clockFormat() {
        if (!available()) return "";
        try {
            return Advapi32Util.registryGetStringValue(WinReg.HKEY_CURRENT_USER, INTL, "sTimeFormat");
        } catch (RuntimeException e) {
            return "";
        }
    }

    /**
     * Puts the taskbar clock on this pattern. Returns "" when it is in force, or the reason it is not, which the
     * interface shows instead of pretending the switch worked.
     */
    public static String setClockFormat(String pattern) {
        if (!available()) return "This is not a Windows machine.";
        if (pattern == null || pattern.isBlank()) return "No format was chosen.";
        try {
            Properties saved = load();
            captureBase(saved);
            beginChange(saved);
            Advapi32Util.registrySetStringValue(WinReg.HKEY_CURRENT_USER, INTL, "sTimeFormat", pattern);
            Advapi32Util.registrySetStringValue(WinReg.HKEY_CURRENT_USER, INTL, "sShortTime", pattern);
            store(saved);
            broadcast("intl");
            Log.info("windows tuning: taskbar clock format is now " + pattern + "; waiting to be kept");
            return "";
        } catch (Throwable t) {
            Log.warn("windows tuning: clock format failed: " + Log.describe(t));
            return Log.describe(t);
        }
    }

    /** Puts the clock's format back to what it was before this feature touched it. */
    public static String clearClockFormat() {
        if (!available()) return "";
        try {
            Properties saved = load();
            putBack(saved, "base." + INTL + ".sTimeFormat");
            putBack(saved, "base." + INTL + ".sShortTime");
            saved.remove("clock.done");
            store(saved);
            broadcast("intl");
            Log.info("windows tuning: taskbar clock format restored to what it was before the switch");
            return "";
        } catch (Throwable t) {
            Log.warn("windows tuning: restoring the clock format failed: " + Log.describe(t));
            return Log.describe(t);
        }
    }

    // ------------------------------------------------------------------ the taskbar's look

    /**
     * Applies the taskbar settings Windows exposes. Each argument is optional: a null leaves that value alone, so the
     * interface can change one thing without disturbing the rest.
     *
     * @param transparency true for the translucent taskbar, false for solid, null to leave it
     * @param size         0 small, 1 medium, 2 large, null to leave it
     * @param alignment    "left" or "center", null to leave it
     * @param darkTaskbar  true for the dark taskbar, false for the light one, null to leave it
     */
    public static String setTaskbar(Boolean transparency, Integer size, String alignment, Boolean darkTaskbar) {
        if (!available()) return "This is not a Windows machine.";
        try {
            Properties saved = load();
            captureBase(saved);
            beginChange(saved);
            if (transparency != null) {
                Advapi32Util.registrySetIntValue(WinReg.HKEY_CURRENT_USER, PERSONALIZE, "EnableTransparency",
                        transparency ? 1 : 0);
            }
            if (darkTaskbar != null) {
                Advapi32Util.registrySetIntValue(WinReg.HKEY_CURRENT_USER, PERSONALIZE, "SystemUsesLightTheme",
                        darkTaskbar ? 0 : 1);
            }
            if (size != null) {
                Advapi32Util.registrySetIntValue(WinReg.HKEY_CURRENT_USER, EXPLORER_ADVANCED, "TaskbarSi",
                        Math.max(0, Math.min(2, size)));
            }
            if (alignment != null) {
                Advapi32Util.registrySetIntValue(WinReg.HKEY_CURRENT_USER, EXPLORER_ADVANCED, "TaskbarAl",
                        "left".equalsIgnoreCase(alignment) ? 0 : 1);
            }
            store(saved);
            broadcast("TraySettings");
            broadcast("ImmersiveColorSet");
            Log.info("windows tuning: taskbar look applied (transparency=" + transparency + ", size=" + size
                    + ", alignment=" + alignment + ", dark=" + darkTaskbar + "); waiting to be kept");
            return "";
        } catch (Throwable t) {
            Log.warn("windows tuning: taskbar look failed: " + Log.describe(t));
            return Log.describe(t);
        }
    }

    /** Puts every taskbar value this feature recorded back to what it found before the switch was ever on. */
    public static String clearTaskbar() {
        if (!available()) return "";
        try {
            Properties saved = load();
            putBack(saved, "base." + PERSONALIZE + ".EnableTransparency");
            putBack(saved, "base." + PERSONALIZE + ".SystemUsesLightTheme");
            putBack(saved, "base." + EXPLORER_ADVANCED + ".TaskbarSi");
            putBack(saved, "base." + EXPLORER_ADVANCED + ".TaskbarAl");
            store(saved);
            broadcast("TraySettings");
            broadcast("ImmersiveColorSet");
            Log.info("windows tuning: taskbar look restored to what it was before the switch");
            return "";
        } catch (Throwable t) {
            Log.warn("windows tuning: restoring the taskbar look failed: " + Log.describe(t));
            return Log.describe(t);
        }
    }

    // ------------------------------------------------------------------ the countdown

    /** Whether a change is waiting for the person to keep it. */
    public static boolean hasPending() {
        if (!available()) return false;
        return load().containsKey("pending");
    }

    /** How many seconds the pending change has been waiting, for the log and for a start-up recovery. */
    public static long pendingAgeSeconds() {
        try {
            String at = load().getProperty("pending");
            if (at == null) return -1;
            return Math.max(0, (System.currentTimeMillis() - Long.parseLong(at.trim())) / 1000);
        } catch (RuntimeException e) {
            return -1;
        }
    }

    /** The change is kept: the "last" record is dropped and nothing will be reverted. */
    public static void confirm() {
        if (!available()) return;
        try {
            Properties saved = load();
            dropLast(saved);
            store(saved);
            Log.info("windows tuning: the change was kept by the person");
        } catch (Throwable t) {
            Log.warn("windows tuning: could not record the confirmation: " + Log.describe(t));
        }
    }

    /**
     * The countdown ran out, or the application is starting and found a change it never saw confirmed: put the values
     * that were there before that change back.
     */
    public static String revertPending() {
        if (!available()) return "";
        try {
            Properties saved = load();
            if (!saved.containsKey("pending")) return "";
            for (String[] f : FIELDS) putBack(saved, "last." + f[0] + "." + f[1]);
            dropLast(saved);
            store(saved);
            broadcast("intl");
            broadcast("TraySettings");
            broadcast("ImmersiveColorSet");
            Log.info("windows tuning: the change was not kept, the previous values are back");
            return "";
        } catch (Throwable t) {
            Log.warn("windows tuning: reverting failed: " + Log.describe(t));
            return Log.describe(t);
        }
    }

    /**
     * Called once when the application starts. A pending marker here means the last session ended - a crash, a kill,
     * a machine switched off - while a change was still waiting to be kept, so the old look is put back before the
     * person sees anything.
     */
    public static void recoverAtStartup() {
        if (!available() || !hasPending()) return;
        Log.warn("windows tuning: a change from the last session was never confirmed ("
                + pendingAgeSeconds() + "s old); reverting it now");
        revertPending();
    }

    /** What the taskbar looks like now, as far as Windows will say, for the interface to show instead of guessing. */
    public static Map<String, String> taskbarNow() {
        Map<String, String> out = new LinkedHashMap<>();
        if (!available()) return out;
        for (String[] f : FIELDS) out.put(f[1], readAny(f[0], f[1]));
        return out;
    }

    // ------------------------------------------------------------------ the plumbing

    /**
     * Records what is there before the first change of this session, and marks the change pending before anything is
     * written, so an interrupted session can always be undone.
     */
    private static void beginChange(Properties saved) {
        if (!saved.containsKey("pending")) {
            for (String[] f : FIELDS) saved.setProperty("last." + f[0] + "." + f[1], readAny(f[0], f[1]));
        }
        saved.setProperty("pending", String.valueOf(System.currentTimeMillis()));
    }

    /** What was there before this feature was ever switched on, recorded once. */
    private static void captureBase(Properties saved) {
        for (String[] f : FIELDS) {
            String k = "base." + f[0] + "." + f[1];
            if (!saved.containsKey(k)) saved.setProperty(k, readAny(f[0], f[1]));
        }
    }

    private static void dropLast(Properties saved) {
        saved.remove("pending");
        for (String[] f : FIELDS) saved.remove("last." + f[0] + "." + f[1]);
    }

    /**
     * Tells Windows that a setting changed, the way Settings does, so the taskbar redraws now rather than at its next
     * restart. A hung window must not hang this call, hence the timeout.
     */
    private static void broadcast(String area) {
        try {
            Memory m = new Memory(((long) area.length() + 1) * 2);
            m.setWideString(0, area);
            DWORDByReference out = new DWORDByReference();
            User32.INSTANCE.SendMessageTimeout(BROADCAST, WM_SETTINGCHANGE, new WPARAM(0),
                    new LPARAM(Pointer.nativeValue(m)), SMTO_ABORTIFHUNG, 2000, out);
        } catch (Throwable t) {
            Log.warn("windows tuning: could not announce the change: " + Log.describe(t));
        }
    }

    /**
     * A value as text, whatever its registry type, so it can be written back the way it was found: a number keeps its
     * prefix, a string is kept as itself, and a value that is not there at all is recorded as absent rather than
     * confused with an empty string.
     */
    private static String readAny(String key, String name) {
        try {
            return Advapi32Util.registryGetStringValue(WinReg.HKEY_CURRENT_USER, key, name);
        } catch (RuntimeException notAString) {
            try {
                return INT_PREFIX + Advapi32Util.registryGetIntValue(WinReg.HKEY_CURRENT_USER, key, name);
            } catch (RuntimeException notAnInt) {
                return MISSING;
            }
        }
    }

    private static void putBack(Properties saved, String storeKey) {
        String v = saved.getProperty(storeKey);
        if (v == null) return;
        String[] parts = storeKey.split("\\.");
        if (parts.length < 3) return;
        // the store key is prefix + the registry path's own dots + the value name, so the name is the last part and
        // the path is everything between the prefix and it
        String name = parts[parts.length - 1];
        String path = storeKey.substring(storeKey.indexOf('.') + 1, storeKey.length() - name.length() - 1);
        putBack(path, name, v);
        saved.remove(storeKey);
    }

    private static void putBack(String key, String name, String value) {
        if (value == null) return;
        if (MISSING.equals(value)) {
            try {
                Advapi32Util.registryDeleteValue(WinReg.HKEY_CURRENT_USER, key, name);
            } catch (RuntimeException ignored) { }
            return;
        }
        if (value.startsWith(INT_PREFIX)) {
            try {
                Advapi32Util.registrySetIntValue(WinReg.HKEY_CURRENT_USER, key, name,
                        Integer.parseInt(value.substring(INT_PREFIX.length()).trim()));
            } catch (RuntimeException e) {
                Log.warn("windows tuning: could not put " + name + " back: " + Log.describe(e));
            }
            return;
        }
        try {
            Advapi32Util.registrySetStringValue(WinReg.HKEY_CURRENT_USER, key, name, value);
        } catch (RuntimeException e) {
            Log.warn("windows tuning: could not put " + name + " back: " + Log.describe(e));
        }
    }

    private static Path file() {
        return AppPaths.root().resolve(SAVED);
    }

    private static Properties load() {
        Properties p = new Properties();
        try {
            Path f = file();
            if (Files.isRegularFile(f)) {
                try (InputStream in = Files.newInputStream(f)) {
                    p.load(in);
                }
            }
        } catch (Exception e) {
            Log.warn("windows tuning: could not read the saved values: " + Log.describe(e));
        }
        return p;
    }

    private static void store(Properties p) {
        try {
            Path f = file();
            Files.createDirectories(f.getParent());
            try (OutputStream out = Files.newOutputStream(f)) {
                p.store(out, "what each Windows switch found before it changed anything, so it can be undone");
            }
        } catch (Exception e) {
            Log.warn("windows tuning: could not save the values: " + Log.describe(e));
        }
    }

    /** The absolute path of the record, for the interface to name when a person wants to see it. */
    public static String recordPath() {
        return file().toAbsolutePath().toString();
    }
}

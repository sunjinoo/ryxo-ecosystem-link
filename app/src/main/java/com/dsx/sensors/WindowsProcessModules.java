package com.dsx.sensors;

import com.dsx.core.Log;
import com.dsx.core.PlatformInfo;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * The modules a running process has loaded, read through the Windows process interface. Read only: nothing is
 * injected, nothing is hooked, and the process is opened for query and read and closed again.
 *
 * <p>This is how {@link GfxApi} narrows PresentMon's "DXGI" to the Direct3D version the program actually loaded, and
 * how it can name Vulkan or OpenGL at all. Anything that goes wrong - the process has ended, access is denied, the
 * call fails - returns an empty set rather than a guess, and the caller then reports only what PresentMon said.
 */
public final class WindowsProcessModules {

    /** The module file names of one process, lower case, or empty when they cannot be read. */
    public static Set<String> loadedModules(long pid) {
        Set<String> out = new LinkedHashSet<>();
        if (!PlatformInfo.WINDOWS || pid <= 0) return out;
        com.sun.jna.platform.win32.WinNT.HANDLE handle = null;
        try {
            handle = com.sun.jna.platform.win32.Kernel32.INSTANCE.OpenProcess(
                    com.sun.jna.platform.win32.WinNT.PROCESS_QUERY_INFORMATION
                            | com.sun.jna.platform.win32.WinNT.PROCESS_VM_READ,
                    false, (int) pid);
            if (handle == null) return out;
            int max = 2048;
            com.sun.jna.platform.win32.WinDef.HMODULE[] modules = new com.sun.jna.platform.win32.WinDef.HMODULE[max];
            com.sun.jna.ptr.IntByReference needed = new com.sun.jna.ptr.IntByReference();
            int bytes = max * com.sun.jna.Native.POINTER_SIZE;
            if (!com.sun.jna.platform.win32.Psapi.INSTANCE.EnumProcessModules(handle, modules, bytes, needed)) return out;
            int count = needed.getValue() / com.sun.jna.Native.POINTER_SIZE;
            for (int i = 0; i < count && i < max; i++) {
                char[] path = new char[1024];
                int len = com.sun.jna.platform.win32.Psapi.INSTANCE.GetModuleFileNameExW(handle, modules[i], path,
                        path.length);
                if (len <= 0) continue;
                String full = new String(path, 0, len);
                int slash = Math.max(full.lastIndexOf('\\'), full.lastIndexOf('/'));
                out.add((slash >= 0 ? full.substring(slash + 1) : full).toLowerCase(java.util.Locale.ROOT));
            }
        } catch (Throwable t) {
            Log.warn("could not read the modules of process " + pid + ": " + t.getMessage());
            out.clear();
        } finally {
            if (handle != null) {
                try { com.sun.jna.platform.win32.Kernel32.INSTANCE.CloseHandle(handle); } catch (Throwable ignored) { }
            }
        }
        return out;
    }

    private WindowsProcessModules() { }
}

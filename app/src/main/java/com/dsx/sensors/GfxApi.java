package com.dsx.sensors;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Which graphics API the targeted program is presenting through, from the two sources that can answer it.
 *
 * <p>PresentMon is the authoritative one where it speaks, and it speaks in two words: it reports the runtime a frame
 * was presented through, "D3D9" or "DXGI", and DXGI covers Direct3D 10, 10.1, 11 and 12 together. It does not trace
 * Vulkan or OpenGL at all. So the second source is what the process has loaded: a program presenting through Direct3D
 * 12 has d3d12.dll in it, one presenting through Vulkan has vulkan-1.dll, and so on. That is an inference from what is
 * loaded, not a measurement of the present call, and it is labelled as such wherever it is shown.
 *
 * <p>Where the two agree the exact answer is given. Where the modules name more than one API - a game that loads
 * Direct3D 11 for its launcher and Direct3D 12 for the game, or ships both renderers - the answer says so rather than
 * picking one. Where they disagree, the loaded set is reported and the disagreement is carried into the reason, because
 * a reader is better served by "both were seen, here they are" than by a confident wrong word.
 */
public final class GfxApi {

    /** Module file names, lower case, and the API each one means. */
    private static final String[][] MODULES = {
            {"d3d9.dll", "DirectX 9"},
            {"d3d10_1.dll", "DirectX 10.1"},
            {"d3d11.dll", "DirectX 11"},
            {"d3d12.dll", "DirectX 12"},
            {"vulkan-1.dll", "Vulkan"},
            {"opengl32.dll", "OpenGL"},
    };

    /** What PresentMon's runtime column means, or null when it says something this build cannot name. */
    public static String fromPresentRuntime(String runtime) {
        if (runtime == null) return null;
        switch (runtime.trim().toUpperCase(Locale.ROOT)) {
            case "D3D9": return "DirectX 9";
            case "DXGI": return com.dsx.i18n.T.t("DirectX 10 or later");
            default: return null;
        }
    }

    /** The API the loaded modules name: one when they agree, all of them when they do not. Null when none match. */
    public static String fromModules(Collection<String> loadedModules) {
        if (loadedModules == null || loadedModules.isEmpty()) return null;
        Set<String> found = new LinkedHashSet<>();
        for (String module : loadedModules) {
            if (module == null) continue;
            String name = module.trim().toLowerCase(Locale.ROOT);
            int slash = Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\'));
            if (slash >= 0) name = name.substring(slash + 1);
            for (String[] pair : MODULES) {
                if (pair[0].equals(name)) found.add(pair[1]);
            }
        }
        if (found.isEmpty()) return null;
        List<String> list = new ArrayList<>(found);
        if (list.size() == 1) return list.get(0);
        if (list.size() == 2) return list.get(0) + " or " + list.get(1) + " (both loaded)";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) sb.append(i == list.size() - 1 ? " or " : ", ");
            sb.append(list.get(i));
        }
        return sb.append(" (all loaded)").toString();
    }

    /** The answer to show: the exact one when the two sources agree, the loaded set when they do not. */
    public static String reconcile(String fromPresentMon, String fromModules) {
        if (fromPresentMon == null) return fromModules;
        if (fromModules == null) return fromPresentMon;
        if (fromModules.equals(fromPresentMon)) return fromModules;
        // "DirectX 10 or later" is PresentMon's whole family; a module that names a member of it refines it.
        if (fromPresentMon.equals("DirectX 10 or later") && !fromModules.equals("DirectX 9")) return fromModules;
        if (fromModules.equals("DirectX 9") && fromPresentMon.equals("DirectX 9")) return fromModules;
        // They disagree: report what is loaded, and never pick one quietly.
        return fromModules;
    }

    /** True when the answer came from the loaded modules rather than from PresentMon's own column. */
    public static boolean inferredFromModules(String fromPresentMon, String fromModules) {
        return fromModules != null && (fromPresentMon == null || !fromModules.equals(fromPresentMon));
    }

    /** The source line the page shows next to the value, saying which of the two answered and how. */
    public static String source(String fromPresentMon, String fromModules) {
        if (fromModules == null) return "presentmon PresentRuntime";
        if (fromPresentMon == null) return com.dsx.i18n.T.t("inferred from the modules the program has loaded, not measured");
        if (fromPresentMon.equals(fromModules)) return com.dsx.i18n.T.t("presentmon PresentRuntime, and the loaded modules agree");
        return "inferred from the modules the program has loaded (" + fromModules
                + "), while PresentMon reported " + fromPresentMon + "; not measured";
    }

    private GfxApi() { }
}

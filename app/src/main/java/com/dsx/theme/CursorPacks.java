package com.dsx.theme;

import com.dsx.core.BundleAssets;
import com.dsx.core.Log;
import javafx.scene.Cursor;
import javafx.scene.ImageCursor;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.image.Image;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

/**
 * Cursor packs, drawn by this project and shipped beside the application, applied to the application's own windows.
 *
 * <p>Nothing here touches the Windows cursor scheme: no registry value is read or written and no system cursor file is
 * replaced. A pack is a folder of PNGs plus a manifest naming each role's hotspot, and it is applied by giving the
 * application's nodes the image cursor for the role they already use, so turning the pack off puts the standard
 * cursors back exactly.
 *
 * <p>A node keeps its own cursor, so the pack is applied by walking the scene graph and replacing the standard cursor a
 * node asked for with the pack's version of that same role. The original is remembered on the node, which is what
 * makes the revert exact.
 */
public final class CursorPacks {

    private static final String ORIGINAL = "dsx.cursor.original";

    /** Standard role name to the standard cursor it replaces. */
    private static final Map<Cursor, String> ROLES = new java.util.LinkedHashMap<>();

    static {
        ROLES.put(Cursor.DEFAULT, "normal");
        ROLES.put(Cursor.HAND, "link");
        ROLES.put(Cursor.WAIT, "busy");
        ROLES.put(Cursor.TEXT, "text");
        ROLES.put(Cursor.CROSSHAIR, "precision");
        ROLES.put(Cursor.MOVE, "move");
        ROLES.put(Cursor.H_RESIZE, "resize-h");
        ROLES.put(Cursor.V_RESIZE, "resize-v");
    }

    private static final Map<String, ImageCursor> CACHE = new ConcurrentHashMap<>();

    private CursorPacks() {
    }

    /** The packs this installation actually carries, by folder name. Empty when it carries none. */
    public static List<String> packs() {
        List<String> out = new ArrayList<>();
        Path root = root();
        if (root == null || !Files.isDirectory(root)) return out;
        try (Stream<Path> s = Files.list(root)) {
            s.filter(Files::isDirectory)
                    .filter(p -> Files.exists(p.resolve("manifest.json")))
                    .map(p -> p.getFileName().toString())
                    .sorted()
                    .forEach(out::add);
        } catch (Exception e) {
            Log.warn("cursor packs: could not list the packs: " + Log.describe(e));
        }
        return out;
    }

    private static Path root() {
        Path assets = BundleAssets.root();
        return assets == null ? null : assets.resolve("cursors");
    }

    public static boolean exists(String pack) {
        return pack != null && !pack.isBlank() && packs().contains(pack);
    }

    /** The image cursor for one role, or null when the pack or the role is not there. */
    public static ImageCursor cursor(String pack, String role) {
        if (!exists(pack)) return null;
        String key = pack + "/" + role;
        ImageCursor cached = CACHE.get(key);
        if (cached != null) return cached;
        Path dir = root().resolve(pack);
        Path file = dir.resolve(role + ".png");
        if (!Files.isRegularFile(file)) return null;
        double[] hotspot = hotspot(dir.resolve("manifest.json"), role);
        Image img = new Image(file.toUri().toString());
        if (img.isError() || img.getWidth() <= 0) {
            Log.warn("cursor packs: " + file + " did not load");
            return null;
        }
        // A hotspot outside the image makes JavaFX reject the cursor, so it is clamped rather than left to fail.
        double x = Math.max(0, Math.min(img.getWidth() - 1, hotspot[0]));
        double y = Math.max(0, Math.min(img.getHeight() - 1, hotspot[1]));
        ImageCursor made = new ImageCursor(img, x, y);
        CACHE.put(key, made);
        return made;
    }

    /** Reads one role's hotspot out of the pack's manifest, falling back to the top-left corner. */
    private static double[] hotspot(Path manifest, String role) {
        try {
            String json = Files.readString(manifest);
            int at = json.indexOf("\"" + role + "\"");
            if (at >= 0) {
                int hs = json.indexOf("\"hotspot\"", at);
                int open = hs < 0 ? -1 : json.indexOf('[', hs);
                int close = open < 0 ? -1 : json.indexOf(']', open);
                if (open > 0 && close > open) {
                    String[] parts = json.substring(open + 1, close).split(",");
                    if (parts.length == 2) {
                        return new double[]{Double.parseDouble(parts[0].trim()), Double.parseDouble(parts[1].trim())};
                    }
                }
            }
        } catch (Exception e) {
            Log.warn("cursor packs: could not read " + manifest.getFileName() + ": " + Log.describe(e));
        }
        return new double[]{0, 0};
    }

    /**
     * Applies a pack to one scene, or takes it back off when the pack is empty. Every node that asked for a standard
     * cursor gets the pack's version of that role, and its original cursor is remembered on the node first.
     */
    public static int apply(Scene scene, String pack) {
        if (scene == null) return 0;
        if (pack == null || pack.isBlank() || !exists(pack)) {
            restore(scene);
            return 0;
        }
        ImageCursor normal = cursor(pack, "normal");
        if (normal == null) {
            restore(scene);
            return 0;
        }
        int changed = walk(scene.getRoot(), pack, true);
        scene.getRoot().setCursor(normal);
        return changed;
    }

    private static int walk(Node node, String pack, boolean root) {
        int changed = 0;
        Cursor current = node.getCursor();
        String role = current == null ? null : ROLES.get(current);
        if (role != null) {
            ImageCursor image = cursor(pack, role);
            if (image != null) {
                node.getProperties().putIfAbsent(ORIGINAL, current);
                node.setCursor(image);
                changed++;
            }
        }
        if (node instanceof Parent parent) {
            for (Node child : parent.getChildrenUnmodifiable()) changed += walk(child, pack, false);
        }
        return changed;
    }

    /** Puts back the cursor each node asked for before the pack was applied. */
    public static void restore(Scene scene) {
        if (scene == null) return;
        restoreNode(scene.getRoot());
        scene.getRoot().setCursor(null);
    }

    private static void restoreNode(Node node) {
        Object original = node.getProperties().remove(ORIGINAL);
        if (original instanceof Cursor c) node.setCursor(c);
        if (node instanceof Parent parent) {
            for (Node child : parent.getChildrenUnmodifiable()) restoreNode(child);
        }
    }

    /** True when the given pack carries every role this build knows, which is what "complete pack" means. */
    public static boolean complete(String pack) {
        if (!exists(pack)) return false;
        for (String role : ROLES.values()) {
            if (cursor(pack, role) == null) return false;
        }
        return true;
    }

    /** The role names this build maps, in order, for the Studio to list. */
    public static List<String> roleNames() {
        List<String> out = new ArrayList<>();
        for (String role : ROLES.values()) out.add(role.toLowerCase(Locale.ROOT));
        return out;
    }
}

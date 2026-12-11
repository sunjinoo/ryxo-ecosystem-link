package com.dsx.ai;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Where this installation keeps its engine: the model in {@code ai/engine} and the runtime in {@code ai/runtime}.
 *
 * <p>Found the same way {@link com.dsx.core.BundleAssets} finds {@code assets}: beside the jar first, then in the
 * application folder above it, because a package puts the jar in {@code lib/} and everything else beside that
 * folder. {@code -Ddsx.aiRoot} overrides both, which is how a test points at a tree it built itself.
 */
public final class AiPaths {

    private AiPaths() {
    }

    /** The {@code ai} folder of this installation, or null when this copy carries none. */
    public static Path root() {
        String override = com.dsx.core.BuildFlags.testProperty("dsx.aiRoot", "");
        if (!override.isBlank()) {
            Path p = Paths.get(override);
            return Files.isDirectory(p) ? p : null;
        }
        try {
            Path jar = Paths.get(AiPaths.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            Path dir = Files.isDirectory(jar) ? jar : jar.getParent();
            for (Path candidate : new Path[]{dir.resolve("ai"), dir.resolve("..").resolve("ai")}) {
                Path ai = candidate.normalize();
                if (Files.isDirectory(ai)) return ai;
            }
            return null;
        } catch (Exception e) {
            return null;
        }
    }

    public static Path engine() {
        Path root = root();
        return root == null ? null : root.resolve("engine");
    }

    public static Path runtime() {
        Path root = root();
        return root == null ? null : root.resolve("runtime");
    }

    /**
     * The program that runs the model, in {@code ai/engine/bin} beside the weights it loads, whether or not it exists.
     *
     * <p>The folder is agreed with packaging and is the only place this looks: the program needs its DLLs in its own
     * directory on Windows, so the two live together and the model sits one level up.
     */
    public static Path runtimeProgram() {
        Path engine = engine();
        if (engine == null) return null;
        return engine.resolve("bin").resolve(com.dsx.core.PlatformInfo.WINDOWS ? "llama-cli.exe" : "llama-cli");
    }
}

package com.dsx.tools;

import java.lang.reflect.Method;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Proves the two flags the proof runner needs: {@code --profile-dir} is the data root, and {@code --ai-peer=host:port}
 * moves the AI contract, including the port LinkedEngine dials. Everything is reached by reflection so this class
 * compiles against an older jar too, which is what makes the before/after comparison mean anything.
 */
public final class AiPeerFlagTest {
    private static int failures = 0;

    public static void main(String[] args) throws Exception {
        Class<?> link = Class.forName("com.dsx.integration.AiLink");

        check("the contract starts on loopback", "127.0.0.1", link.getMethod("peerHost").invoke(null));
        check("the contract starts on the default port", 47211, link.getMethod("peerPort").invoke(null));

        link.getMethod("setPeer", String.class, int.class).invoke(null, "127.0.0.1", 47299);
        check("a peer host is taken", "127.0.0.1", link.getMethod("peerHost").invoke(null));
        check("a peer port is taken", 47299, link.getMethod("peerPort").invoke(null));

        Method contractPort = Class.forName("com.dsx.ai.LinkedEngine").getDeclaredMethod("contractPort");
        contractPort.setAccessible(true);
        check("the engine dials the peer port, not the built-in one", 47299, contractPort.invoke(null));

        link.getMethod("setPeer", String.class, int.class).invoke(null, "127.0.0.1", 0);
        check("a port outside the range is ignored", 47299, link.getMethod("peerPort").invoke(null));
        link.getMethod("setPeer", String.class, int.class).invoke(null, "  ", 5000);
        check("a blank host is ignored", 47299, link.getMethod("peerPort").invoke(null));

        Class<?> paths = Class.forName("com.dsx.core.AppPaths");
        Path root = Paths.get("/tmp/ryxo-profile-flag-proof").toAbsolutePath();
        paths.getMethod("setPortableRoot", Path.class).invoke(null, root);
        Object logs = paths.getMethod("logs").invoke(null);
        check("--profile-dir is the data root", true, logs.toString().startsWith(root.toString()));

        System.out.println(failures == 0 ? "ALL PASS" : failures + " FAILED");
        System.exit(failures == 0 ? 0 : 1);
    }

    private static void check(String what, Object want, Object got) {
        boolean ok = want == null ? got == null : want.equals(got);
        if (!ok) failures++;
        System.out.println((ok ? "PASS " : "FAIL ") + what + " (want " + want + ", got " + got + ")");
    }
}

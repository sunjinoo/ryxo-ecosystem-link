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

        // the flag's own grammar: each form either lands exactly or is refused with a sentence, never half-applied
        Method spec = link.getMethod("setPeer", String.class);
        spec.invoke(null, "127.0.0.1:48001");
        check("host:port is taken", 48001, link.getMethod("peerPort").invoke(null));
        spec.invoke(null, "10.1.2.3:48002");
        check("and the host with it", "10.1.2.3", link.getMethod("peerHost").invoke(null));
        spec.invoke(null, "127.0.0.1");
        check("a bare host keeps the default port", 47211, link.getMethod("peerPort").invoke(null));
        spec.invoke(null, "[::1]:48003");
        check("a bracketed IPv6 address with a port is accepted", 48003, link.getMethod("peerPort").invoke(null));
        check("a port that is not a number is refused", true, refuses(spec, "127.0.0.1:not-a-port"));
        check("a port outside the range is refused", true, refuses(spec, "127.0.0.1:70000"));
        check("an unbracketed IPv6 address is refused", true, refuses(spec, "::1:9999"));
        check("an empty address is refused", true, refuses(spec, "  "));
        check("an address ending with a colon and no port is refused", true, refuses(spec, "127.0.0.1:"));
        check("and the same for a bracketed address", true, refuses(spec, "[::1]:"));

        // the reset a test needs, so a case that passes its own port cannot reach a host an earlier case left behind
        link.getMethod("resetPeer").invoke(null);
        check("resetPeer returns the host to loopback", "127.0.0.1", link.getMethod("peerHost").invoke(null));
        check("and the port to the default", 47211, link.getMethod("peerPort").invoke(null));

        Class<?> paths = Class.forName("com.dsx.core.AppPaths");
        Path root = Paths.get("/tmp/ryxo-profile-flag-proof").toAbsolutePath();
        paths.getMethod("setPortableRoot", Path.class).invoke(null, root);
        Object logs = paths.getMethod("logs").invoke(null);
        check("--profile-dir is the data root", true, logs.toString().startsWith(root.toString()));

        System.out.println(failures == 0 ? "ALL PASS" : failures + " FAILED");
        System.exit(failures == 0 ? 0 : 1);
    }

    private static boolean refuses(Method setter, String spec) {
        try {
            setter.invoke(null, spec);
            return false;
        } catch (java.lang.reflect.InvocationTargetException refused) {
            return refused.getCause() instanceof IllegalArgumentException;
        } catch (Exception other) {
            return false;
        }
    }

    private static void check(String what, Object want, Object got) {
        boolean ok = want == null ? got == null : want.equals(got);
        if (!ok) failures++;
        System.out.println((ok ? "PASS " : "FAIL ") + what + " (want " + want + ", got " + got + ")");
    }
}

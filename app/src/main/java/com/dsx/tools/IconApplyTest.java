package com.dsx.tools;

import com.dsx.icons.IconDesign;
import com.dsx.icons.IconTargets;

import java.nio.file.Path;
import java.util.List;

/** Headless check of the apply and restore path, so reversibility is proven rather than assumed. */
public final class IconApplyTest {

    public static void main(String[] args) throws Exception {
        String mode = args.length > 0 ? args[0] : "list";
        if ("list".equals(mode)) {
            List<IconTargets.Target> all = IconTargets.discover();
            System.out.println("targets: " + all.size());
            for (IconTargets.Target t : all) System.out.println("  " + t.file.getFileName() + "  " + t.label());
            return;
        }
        Path file = Path.of(args[1]);
        IconTargets.Target target = null;
        for (IconTargets.Target t : IconTargets.discover()) {
            if (t.file.equals(file)) target = t;
        }
        if (target == null) {
            System.out.println("not found: " + file);
            return;
        }
        if ("apply".equals(mode)) {
            System.out.println(IconTargets.apply(target, IconDesign.of("#4C6FFF", "#8B3DFF", "R"), "verify-icon"));
        } else {
            System.out.println(IconTargets.restore(target));
        }
    }
}

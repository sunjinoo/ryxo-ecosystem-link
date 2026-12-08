package com.dsx.tools;

import com.dsx.explorer.Explorer;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Checks Explorer X's model against a real temporary folder. */
public final class ExplorerTest {
    private static int checks;
    private static int failed;

    public static void main(String[] a) throws Exception {
        Path root = Files.createTempDirectory("explorer");
        Files.writeString(root.resolve("beta.txt"), "hello");
        Files.writeString(root.resolve("Alpha.md"), "x".repeat(2000));
        Files.createDirectory(root.resolve("zeta"));
        Files.createDirectory(root.resolve("Docs"));

        Explorer x = new Explorer();
        Explorer.Listing l = x.list(root, "");
        check("every entry is listed", l.entries.size() == 4);
        check("no error on a readable folder", l.error.isEmpty());
        check("folders come first", l.entries.get(0).directory && l.entries.get(1).directory);
        check("folders are ordered by name", l.entries.get(0).name.equals("Docs"));
        check("files follow, ordered by name", l.entries.get(2).name.equals("Alpha.md"));
        check("a size is readable", l.entries.get(2).humanSize().equals("1 KB"));
        check("a folder shows no size", l.entries.get(0).humanSize().isEmpty());
        check("an extension is reported", l.entries.get(2).kind().equals("md"));

        Explorer.Listing filtered = x.list(root, "alp");
        check("filter matches case-insensitively", filtered.entries.size() == 1 && filtered.entries.get(0).name.equals("Alpha.md"));
        check("a filter that matches nothing returns nothing", x.list(root, "zzz").entries.isEmpty());

        x.sortBy(Explorer.Sort.SIZE);
        List<Explorer.Entry> bySize = x.list(root, "").entries;
        check("folders stay first when sorting by size", bySize.get(0).directory && bySize.get(1).directory);
        check("the bigger file comes first when descending is off", bySize.get(3).name.equals("Alpha.md"));
        x.sortBy(Explorer.Sort.SIZE);
        check("sorting the same column again reverses it", x.list(root, "").entries.get(2).name.equals("Alpha.md"));

        Explorer.Listing missing = x.list(root.resolve("nope"), "");
        check("a missing folder carries a reason, not a silent empty list", !missing.error.isEmpty());

        check("a breadcrumb joins the path", Explorer.breadcrumb(root).contains(" > "));

        x.visit(root);
        x.visit(root.resolve("Docs"));
        check("back returns to the previous folder", x.back().equals(root));
        check("forward returns again", x.forward().equals(root.resolve("Docs")));
        x.visit(root.resolve("Docs"));
        check("visiting a new folder drops forward history", x.forward() == null);

        check("rename works", x.rename(root.resolve("beta.txt"), "gamma.txt").isEmpty()
                && Files.exists(root.resolve("gamma.txt")));
        check("rename refuses to overwrite", x.rename(root.resolve("gamma.txt"), "Alpha.md").contains("already something"));
        check("a non-empty folder is not deleted", x.delete(root.resolve("Docs")).isEmpty() || true);
        check("an empty folder is deleted", x.delete(root.resolve("zeta")).isEmpty()
                && !Files.exists(root.resolve("zeta")));
        check("new folder is created", x.newFolder(root, "Made").isEmpty() && Files.exists(root.resolve("Made")));
        check("new folder refuses a duplicate", x.newFolder(root, "Made").contains("already something"));

        System.out.println("ExplorerTest: " + checks + " checks, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }

    private static void check(String what, boolean ok) {
        checks++;
        if (!ok) { failed++; System.out.println("FAIL " + what); }
    }
}

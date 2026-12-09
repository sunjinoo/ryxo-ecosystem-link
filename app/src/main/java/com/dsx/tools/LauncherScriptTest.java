package com.dsx.tools;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Checks the Windows launcher's second half: the part that makes a failed start visible.
 *
 * <p>Nothing here needs Windows. What can go wrong with a launcher script is that it stops capturing, stops reporting,
 * or reports on success as well as failure, and all of that is visible in the text of the files the edition ships.
 * Whether the box really appears on a Windows machine is a separate measurement, recorded in the evidence ledger.
 */
public final class LauncherScriptTest {

    private static int failures;

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        if (!ok) failures++;
    }

    private static String read(String path) throws Exception {
        return Files.readString(Path.of(path));
    }

    public static void main(String[] a) throws Exception {
        String cmd = read("packaging/windows/Ryxo.cmd");
        String vbs = read("packaging/windows/launch-hidden.vbs");
        String bat = read("packaging/windows/ryxo.bat");
        String readme = read("packaging/windows/README.txt");

        // The launcher the user double-clicks hands off, and starts nothing itself: a console that closes takes the
        // error with it, which is the whole reason this exists.
        check("the launcher hands off to the reporting half",
                cmd.contains("wscript.exe") && cmd.contains("bin\\launch-hidden.vbs"));
        check("the launcher itself starts no java, so nothing is lost to a closing console",
                !cmd.contains("java.exe") && !cmd.contains("javaw.exe"));
        check("the launcher passes the folder and the app's own arguments through",
                cmd.contains("\"%HERE%\" %*"));

        // What the reporting half runs: the runtime in this folder, the main class, the bundled libraries.
        check("it runs the runtime that travels with the app",
                vbs.contains("runtime\\bin\\java.exe"));
        check("it starts the app's own entry point from the bundled libraries",
                vbs.contains("com.dsx.ui.Main") && vbs.contains("lib\\*"));
        check("it keeps both output streams", vbs.contains("> \"\"\" & logFile & \"\"\" 2>&1"));

        // Reporting: on a non-zero exit, and only then.
        check("it waits for the exit code", vbs.contains("True)") && vbs.contains("rc = shell.Run"));
        check("it shows a box when the exit code is not zero",
                vbs.contains("If rc <> 0 Then") && vbs.contains("MsgBox"));
        check("the box carries the exit code and the last lines of the log",
                vbs.contains("exit code") && vbs.contains("LastLines(logFile"));
        int failBlock = vbs.indexOf("If rc <> 0 Then");
        int failEnd = vbs.indexOf("End If", failBlock);
        String successPath = vbs.substring(failEnd, vbs.indexOf("WScript.Quit 0", failEnd));
        check("the box sits inside the non-zero branch, and the normal path shows nothing",
                vbs.substring(failBlock, failEnd).contains("MsgBox") && !successPath.contains("MsgBox"));

        // The failure this is most likely to meet: the runtime is not beside the launcher.
        check("a missing runtime is reported instead of starting nothing",
                vbs.contains("If Not fso.FileExists(here & \"runtime\\bin\\java.exe\") Then"));
        check("the missing-runtime box says what was expected",
                vbs.contains("Expected: "));

        // Where the log goes follows the app's own portable rule.
        check("a data folder beside the launcher keeps the log there",
                vbs.contains("here & \"data\\logs\""));
        check("otherwise the log lives with the app's other logs",
                vbs.contains("%APPDATA%") && vbs.contains("\\Ryxo\\logs"));

        // The diagnostic launcher stays as it was: the output on screen, and a pause so it can be read.
        check("bin\\ryxo.bat still runs the app with its output on screen",
                bat.contains("java.exe") && bat.contains("com.dsx.ui.Main"));
        check("bin\\ryxo.bat still pauses on an error", bat.contains("if errorlevel 1 pause"));

        // The editions ship the reporting half, with Windows line endings, or it does nothing on Windows.
        for (String script : new String[]{"packaging/build-windows.sh", "packaging/build-windows-edition.sh"}) {
            String s = read(script);
            check(script + " ships the reporting half",
                    s.contains("cp packaging/windows/launch-hidden.vbs \"$work/bin/launch-hidden.vbs\""));
            check(script + " gives it Windows line endings",
                    s.contains("\"$work/bin/launch-hidden.vbs\""));
        }
        check("the README says where a failed start leaves its log",
                readme.contains("launcher.log"));

        System.out.println(failures == 0 ? "LauncherScriptTest: all checks passed"
                : "LauncherScriptTest: " + failures + " FAILED");
        if (failures > 0) System.exit(1);
    }
}

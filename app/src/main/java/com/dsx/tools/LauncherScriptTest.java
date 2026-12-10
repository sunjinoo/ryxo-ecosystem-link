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
        // The two halves are shipped from the same tree and must agree on that order, or the first argument the
        // reporting half reads as its folder is really the user's own argument.
        check("the launcher and the reporting half agree on the argument order",
                cmd.contains("bin\\launch-hidden.vbs\" \"%HERE%\" %*")
                        && vbs.contains("here = WScript.Arguments(0)")
                        && vbs.contains("For i = 1 To WScript.Arguments.Count - 1"));

        // What the reporting half runs: the runtime in this folder, the main class, the bundled libraries.
        // javaw.exe, not java.exe: a console-free runtime has nothing to hide, so the app's own window is shown
        // instead of inheriting a hidden start. java.exe stays as the fallback where javaw is missing.
        check("it runs the runtime that travels with the app",
                vbs.contains("runtime\\bin\\javaw.exe") && vbs.contains("runtimeName = \"javaw.exe\""));
        check("it starts the app's own entry point from the bundled libraries",
                vbs.contains("com.dsx.ui.Main") && vbs.contains("lib\\*"));
        // The failure this launcher shipped with: the command line went through cmd.exe, which parsed it a second
        // time, read the doubled quote as the end of the command, and exited 1 before the app or the log existed.
        // Nothing may be handed to a shell again, and the runtime must be started directly.
        StringBuilder code = new StringBuilder();
        for (String line : vbs.split("\n")) {
            if (!line.trim().startsWith("'")) code.append(line).append('\n');
        }
        String runs = code.toString().toLowerCase();
        // The runtime command must not pass through a shell. A shell is used for one thing only: rmdir on the junction,
        // which is the call that never prompts a buyer with a dialog they cannot answer.
        String built = "";
        for (String line : code.toString().split("\n")) {
            if (line.trim().startsWith("command = ")) built = line.toLowerCase();
        }
        check("nothing is handed to a shell to start the app",
                !built.isEmpty() && !built.contains("cmd") && !runs.contains("cmd.exe"));
        check("the only shell call is the junction's removal",
                runs.contains("cmd /c rmdir") && !runs.contains("cmd /c start"));
        check("the runtime is started directly, shown and waited for",
                vbs.contains("rc = shell.Run(command, 1, True)"));
        check("the command line quotes the runtime, the class path and the main class exactly once",
                vbs.contains("command = \"\"\"\" & runtimePath & \"\"\" -Dfile.encoding=UTF-8\" & portable"
                        + " & \" -cp \"\"\" & work & \"lib\\*\"\" com.dsx.ui.Main\" & appArgs"));
        // A runtime named relative to the working directory works out where it lives from the folder it starts in, and
        // from a folder whose name is outside the console code page that answer came back as question marks: the
        // runtime started and then reported "could not find java.dll". It is named by its own full path instead, in
        // the short form when the volume has one, while the working directory stays the real folder so lib\* is found.
        check("the runtime is named by its own full path",
                vbs.contains("runtimePath = work & \"runtime\\bin\\\" & runtimeName")
                        && vbs.contains("command = \"\"\"\" & runtimePath & \"\"\""));
        // A folder whose name is outside the console code page cannot be used by the runtime at all: the runner
        // measured java.exe -version failing inside one with an ASCII working directory and with the volume's own
        // short name ruled out. What works on that image is the same folder through an ASCII junction, so the launcher
        // makes one when the name needs it and names everything from the junction.
        check("a folder name outside the code page is reached through a junction instead",
                vbs.contains("ascii.Pattern = \"[^\\x00-\\x7F]\"")
                        && vbs.contains("New-Item -ItemType Junction")
                        && vbs.contains("work = junction & \"\\\""));
        check("the junction is made through PowerShell with no profile, from the environment's own path",
                vbs.contains("-NoProfile -NonInteractive -ExecutionPolicy Bypass")
                        && vbs.contains("shell.Exec("));
        // A command line reaches the child through the ANSI code page, so a folder name outside it is destroyed before
        // PowerShell can read it. The folder is carried in the process environment instead, and only a path is taken
        // back from stdout: PowerShell's own text becoming the working directory is what stopped one build outright.
        check("the folder reaches PowerShell through the environment, not the command line",
                vbs.contains("Set penv = shell.Environment(\"Process\")")
                        && vbs.contains("penv(\"RYXO_DIR\") = target")
                        && vbs.contains("$t=$env:RYXO_DIR"));
        check("only a path that reaches this copy is taken back from PowerShell",
                vbs.contains("Replace(Replace(psRun.StdOut.ReadAll(), vbCr, \"\"), vbLf, \"\")")
                        && vbs.contains("If InStr(junction, \":\") = 0 Then junction = \"\"")
                        && vbs.contains("Not fso.FolderExists(junction & \"\\runtime\")"));
        String batText = read("packaging/windows/ryxo.bat");
        check("bin\\ryxo.bat refuses a value that does not reach this copy too",
                batText.contains("if not exist \"%RUN%\\runtime\\bin\\java.exe\" set \"RUN=%HERE%\""));
        check("the junction is removed when the app has finished",
                vbs.contains("If madeJunction Then") && vbs.contains("cmd /c rmdir"));
        // A second start found the junction already there and a non-interactive Remove-Item refused to prompt, so the
        // rebuild failed on a folder that was not empty. A junction that already points at this folder is used as it is.
        check("an existing junction that points at this folder is used, not torn down and rebuilt",
                vbs.contains("(Get-Item -LiteralPath $j -Force).Target") && vbs.contains("Write-Output $j; exit 0"));
        check("the launcher writes what it held before it sets its working directory",
                vbs.contains("ryxo-launch-debug.txt") && vbs.contains("dbg.WriteLine \"work=\" & work"));
        // The app reads its data folder from the working directory, which is now the junction: a portable copy would
        // quietly start reading %APPDATA%\Ryxo without being told where its own data folder is.
        check("a portable copy is told where its own data folder is",
                vbs.contains("portable = \" -Ddsx.home=\"\"\" & Left(here, Len(here) - 1)"));
        check("the class path is named from the folder the runtime starts in",
                vbs.contains("-cp \"\"\" & work & \"lib\\*\"\""));
        check("a folder name that did not survive the code page falls back to the script's own folder",
                vbs.contains("fso.GetParentFolderName(fso.GetParentFolderName(WScript.ScriptFullName))"));

        // Reporting: on a non-zero exit, and only then.
        check("it waits for the exit code", vbs.contains("True)") && vbs.contains("rc = shell.Run"));
        check("it shows a box when the exit code is not zero",
                vbs.contains("If rc <> 0 Then") && vbs.contains("MsgBox"));
        check("the box carries the exit code and the last lines of the log",
                vbs.contains("exit code") && vbs.contains("LastLines(appLog, 20)"));
        // What the app prints is not captured any more, because capturing it is what needed a shell. The app writes
        // its own log, and that is the log the box shows.
        check("the box reads the log the app writes itself",
                vbs.contains("appLog = logDir & \"\\ryxo.log\"") && vbs.contains("The app's own log is "));
        check("the launcher records the command it ran before starting it",
                vbs.contains("WriteLine logFile, \"starting: \" & command"));
        int failBlock = vbs.indexOf("If rc <> 0 And fso.FileExists(startMarker) Then");
        // the outer End If, which is the last one before the quit: the failure branch carries its own If for the folder
        // name, and taking the first End If would end the branch in the middle of it
        int failEnd = vbs.lastIndexOf("End If", vbs.indexOf("WScript.Quit 0", failBlock));
        String successPath = vbs.substring(failEnd, vbs.indexOf("WScript.Quit 0", failEnd));
        // Only a start that never reached its own window shows a box; a run stopped from outside writes a line to the
        // launcher log instead, because a modal box left behind by every kill is a box on the desktop for ever.
        check("the box sits inside the start-failure branch, and the normal path shows nothing",
                vbs.substring(failBlock, failEnd).contains("MsgBox") && !successPath.contains("MsgBox"));

        // The failure this is most likely to meet: the runtime is not beside the launcher.
        // The launcher sits in the folder the runtime ships in, so that is the folder the check reads: `work` is the
        // folder the app is started from and is only set further down, next to the junction. Reading it here tested an
        // unset variable and, from a working directory that was not the package, reported the runtime missing when it
        // was there. The launcher was fixed to read `here`; this check was left expecting `work`.
        check("a missing runtime is reported instead of starting nothing",
                vbs.contains("If Not fso.FileExists(here & \"runtime\\bin\\\" & runtimeName) Then"));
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
        check("bin\\ryxo.bat still pauses on an error", bat.contains("pause"));

        // packaging/build-windows.sh is a refusal stub now: the Windows cut moved to build-windows-edition.sh, one
        // edition at a time, and this file is kept only so an old caller gets a clear answer instead of a package with
        // no receipt. This check asserted the stub shipped the reporting half, which it deliberately does not, so it
        // could only ever fail. The stub is held to what it now promises, and the reporting half is checked on the
        // script that actually cuts.
        String stub = read("packaging/build-windows.sh");
        check("packaging/build-windows.sh refuses and names the script that cuts",
                stub.contains("build-windows-edition.sh") && stub.contains("exit 2"));
        String windowsCut = read("packaging/build-windows-edition.sh");
        check("packaging/build-windows-edition.sh ships the reporting half",
                windowsCut.contains("cp packaging/windows/launch-hidden.vbs \"$work/bin/launch-hidden.vbs\""));
        check("packaging/build-windows-edition.sh gives it Windows line endings",
                windowsCut.contains("\"$work/bin/launch-hidden.vbs\""));
        check("the README says where a failed start leaves its log",
                readme.contains("launcher.log") && readme.contains("ryxo.log"));

        System.out.println(failures == 0 ? "LauncherScriptTest: all checks passed"
                : "LauncherScriptTest: " + failures + " FAILED");
        if (failures > 0) System.exit(1);
    }
}

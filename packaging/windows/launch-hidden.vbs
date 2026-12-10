' RYXO launcher, the half that reports a failure: start the app and say so when it stops with an error.
'
' Double-clicking Ryxo.cmd gives no console, so a start that failed used to do nothing at all: no window, no message,
' nothing to read. This starts the runtime that travels with the app, waits for it to finish, and shows a box with the
' end of the app's own log when it stops with an error. bin\ryxo.bat is the same app with the output on screen, for
' watching a problem while it happens.
'
' The runtime is started directly, never through cmd.exe. A cmd line is parsed twice, once by Windows and again by cmd,
' and that second parse is where a quoted path becomes a start that fails before anything is written down. Handing the
' runtime its arguments here means exactly one parser sees them, and every token is quoted exactly once.
'
' What the app prints is not captured: the app writes its own log (data\logs\ryxo.log beside the launcher, or
' %APPDATA%\Ryxo\logs\ryxo.log), and that is the log the box shows. launcher.log keeps the command line this script
' ran, so a runtime that stops before it can log anything still leaves a trace.

Option Explicit

Dim shell, fso, here, logDir, logFile, appLog, appArgs, i, arg, command, rc, text, runtimeName, runtimePath, ascii, work, base, target, startMarker, ps, script, junction, psRun, madeJunction, portable, deleteRc, penv, debugFile, dbg

Set shell = CreateObject("WScript.Shell")
Set fso = CreateObject("Scripting.FileSystemObject")

' The first argument is the folder the launcher sits in; the rest belong to the app.
here = WScript.Arguments(0)
If Right(here, 1) <> "\" Then here = here & "\"

' A folder name outside the console code page can reach this script as question marks, because it came through a
' command line. The launcher still knows where it is: its own path. When the folder it was told about has no runtime
' in it, the folder this script sits in is used instead, so a start from a folder with Arabic characters still works.
If Not fso.FolderExists(here & "runtime") Then
    here = fso.GetParentFolderName(fso.GetParentFolderName(WScript.ScriptFullName)) & "\"
End If

appArgs = ""
For i = 1 To WScript.Arguments.Count - 1
    arg = WScript.Arguments(i)
    If InStr(arg, " ") > 0 Then
        If Left(arg, 1) <> """" Then arg = """" & arg & """"
    End If
    appArgs = appArgs & " " & arg
Next

' A "data" folder beside the launcher keeps everything inside this folder, which is the rule the app itself follows.
If fso.FolderExists(here & "data") Then
    logDir = here & "data\logs"
Else
    logDir = shell.ExpandEnvironmentStrings("%APPDATA%") & "\Ryxo\logs"
End If
If Not fso.FolderExists(logDir) Then CreateFolders logDir
logFile = logDir & "\launcher.log"
appLog = logDir & "\ryxo.log"

' javaw.exe is the same runtime with no console of its own, so there is nothing to hide. java.exe was started hidden,
' and a hidden start made the hidden show state the app's own, so a plain start opened no window at all while the
' console launcher, which starts java.exe normally, did.
runtimeName = "java.exe"
If fso.FileExists(here & "runtime\bin\javaw.exe") Then
    runtimeName = "javaw.exe"
End If
' The folder the launcher sits in, not the folder the app is started from. This test used to read "work", which is
' only set further down, next to the junction: an unset variable is an empty string, so the path it tested was the
' relative "runtime\bin\javaw.exe", resolved against whatever folder the script host happened to be started in. From
' the extracted package the current folder is the package, so a double-click worked and hid the defect; started from
' anywhere else - an installed copy launched by a script, or a shortcut whose working directory is not the app folder -
' the same file was reported missing while the dialog printed the correct path underneath it.
If Not fso.FileExists(here & "runtime\bin\" & runtimeName) Then
    MsgBox "RYXO could not start: the runtime it carries is not there." & vbCrLf & vbCrLf & _
           "Expected: " & here & "runtime\bin\" & runtimeName & vbCrLf & _
           "Unpack the whole folder rather than the launcher on its own.", 16, "RYXO"
    WScript.Quit 1
End If

' Each token quoted exactly once: the runtime, the class path with its wildcard, the main class, then whatever the
' user passed. Nothing here is handed to a shell, so nothing here can be parsed a second time.
'
' A folder whose name is outside the console code page cannot be used by the runtime at all. The runner measured it:
' java.exe -version started inside such a folder exits 2 with "could not find java.dll", with the process working
' directory set to C:\ and with the volume's own short name ruled out as the same name. What does work on that image,
' measured twice, is the same folder reached through an ASCII junction: the runtime starts normally, and a full start
' gives a window in 15 seconds. So the folder is reached through a junction when its own name cannot be used, and
' everything the runtime is given is named from the junction. Nothing is copied and nothing is moved.
Set ascii = CreateObject("VBScript.RegExp")
ascii.Pattern = "[^\x00-\x7F]"
ascii.Global = False
work = here
madeJunction = False
If ascii.Test(work) Then
    base = shell.ExpandEnvironmentStrings("%PUBLIC%")
    If ascii.Test(base) Then base = shell.ExpandEnvironmentStrings("%SystemDrive%") & "\Users\Public"
    target = Left(here, Len(here) - 1)
    ps = shell.ExpandEnvironmentStrings("%SystemRoot%") & "\System32\WindowsPowerShell\v1.0\powershell.exe"
    ' The folder is carried in the process environment, never in a command line. A command line goes through the ANSI
    ' code page on its way to the child, so a name outside that code page is already destroyed before PowerShell can
    ' read it; an environment variable is passed as characters and arrives intact. The same rule is why bin\ryxo.bat
    ' hands the folder over in %RYXO_DIR%.
    Set penv = shell.Environment("Process")
    penv("RYXO_DIR") = target
    ' The junction's name comes from the folder's own path, so two copies on one machine never share a junction.
    ' An existing junction that already points at this folder is used as it is: tearing it down and rebuilding it is what
    ' made a second start a coin flip, because Remove-Item in a non-interactive session wants to prompt and New-Item then
    ' finds the folder in the way. A junction that points somewhere else is removed with rmdir, which never prompts.
    script = "$t=$env:RYXO_DIR; if (-not $t) { exit 3 }; " & _
             "$h=0; foreach($c in $t.ToCharArray()){$h=($h*31+[int]$c)%1000003}; " & _
             "$j=Join-Path '" & base & "' ('RyxoRun-' + $h); " & _
             "if (Test-Path -LiteralPath $j) { " & _
             "$cur=(Get-Item -LiteralPath $j -Force).Target; " & _
             "if ($cur -and ($cur.TrimEnd('\') -ieq $t.TrimEnd('\'))) { Write-Output $j; exit 0 }; " & _
             "cmd /c rmdir ""$j"" | Out-Null }; " & _
             "New-Item -ItemType Junction -Path $j -Target $t | Out-Null; Write-Output $j"
    junction = ""
    On Error Resume Next
    Set psRun = shell.Exec("""" & ps & """ -NoProfile -NonInteractive -ExecutionPolicy Bypass -Command """ & script & """")
    junction = Trim(Replace(Replace(psRun.StdOut.ReadAll(), vbCr, ""), vbLf, ""))
    On Error GoTo 0
    ' Only a path is taken: PowerShell's own errors go to stderr, but a message that slipped into stdout must not become
    ' the working directory - that is what stopped the last build at the line below with "the filename, directory name,
    ' or volume label syntax is incorrect".
    If InStr(junction, ":") = 0 Then junction = ""
    If junction <> "" And Not fso.FolderExists(junction & "\runtime") Then junction = ""
    If junction <> "" Then
        work = junction & "\"
        madeJunction = True
    End If
End If
' Two lines written where the app folder cannot reach, because the app folder is the thing that cannot be named when
' this goes wrong: they say what the launcher actually held when it set its own working directory. The directory is
' %PUBLIC%, which is ASCII by construction on a normal Windows install, and a failure to write here never stops a start.
On Error Resume Next
debugFile = shell.ExpandEnvironmentStrings("%PUBLIC%") & "\ryxo-launch-debug.txt"
Set dbg = fso.OpenTextFile(debugFile, 2, True)
dbg.WriteLine "here=" & here
dbg.WriteLine "junction=" & junction
dbg.WriteLine "work=" & work
dbg.Close
On Error GoTo 0
shell.CurrentDirectory = work

' A portable copy keeps its data beside the launcher, and the app decides that from the working directory, which is
' now the junction. The real folder is handed over as well: without it a portable copy would quietly start reading
' %APPDATA%\Ryxo instead of the data the buyer already has. Only a copy that already has that data folder is told,
' so an installed copy keeps writing where it always did.
portable = ""
If fso.FolderExists(here & "data") Then portable = " -Ddsx.home=""" & Left(here, Len(here) - 1) & """"

' The runtime is named by its full path: a relative program name leaves the runtime to work out where it is from the
' folder it starts in, which is the lookup that fails above.
runtimePath = work & "runtime\bin\" & runtimeName
command = """" & runtimePath & """ -Dfile.encoding=UTF-8" & portable & " -cp """ & work & "lib\*"" com.dsx.ui.Main" & appArgs

' One line before the start, so a runtime that dies before it can open its own log still leaves the command behind.
If fso.FileExists(logFile) Then
    If fso.GetFile(logFile).Size > 65536 Then fso.DeleteFile logFile, True
End If
startMarker = logDir & "\launcher-starting.txt"
WriteLine startMarker, "starting"
WriteLine logFile, "starting in: " & work
WriteLine logFile, "starting: " & command

' 1 shows the window the runtime opens, which is the app's own: javaw.exe has no console to hide.
rc = shell.Run(command, 1, True)
' The junction belongs to this run: it is removed once the app has finished, so nothing is left behind. The path is
' removed as a link, never walked into, so the app's own files are untouched even if the removal goes wrong.
If madeJunction Then
    On Error Resume Next
    ' rmdir removes the link and never asks anything, which is what a non-interactive session needs.
    deleteRc = shell.Run("cmd /c rmdir """ & Left(work, Len(work) - 1) & """", 0, True)
    On Error GoTo 0
End If


If rc <> 0 And fso.FileExists(startMarker) Then
    text = "RYXO stopped with an error (exit code " & rc & ")." & vbCrLf & vbCrLf & LastLines(appLog, 20)
    text = text & vbCrLf & vbCrLf & "The app's own log is " & appLog
    text = text & vbCrLf & "The launcher recorded the command it ran in " & logFile
    text = text & vbCrLf & "bin\ryxo.bat runs the same app with its output on screen."
    If ascii.Test(work) Then
        text = text & vbCrLf & vbCrLf & "This copy sits in a folder whose name has characters the runtime cannot " & _
               "work with from that folder, and Windows gave that folder no short name. Unpack RYXO into a folder " & _
               "whose name uses Latin letters."
    End If
    MsgBox text, 16, "RYXO"
ElseIf rc <> 0 Then
    ' A run that got as far as its own window and then ended with a non-zero code was stopped from outside: a kill, a
    ' log-off, a machine that was shut down. A modal box for that greets nobody, blocks nothing that is running, and
    ' stays on screen after the launcher has gone - five launches left five of them. The app deletes the marker once
    ' its window is up, so the marker still being there is exactly "it never started". The rest goes to the log.
    WriteLine logFile, "stopped with exit code " & rc & " after its window was up; no dialog shown"
End If

WScript.Quit 0


' Creates a folder, and whatever is missing above it.
Sub CreateFolders(path)
    If path = "" Then Exit Sub
    On Error Resume Next
    fso.CreateFolder path
    If Err.Number <> 0 Then
        Err.Clear
        CreateFolders fso.GetParentFolderName(path)
        fso.CreateFolder path
    End If
    On Error GoTo 0
End Sub

' Adds one line to a file, creating the file if it is not there yet. A launcher that cannot write here still starts
' the app: the line is a convenience, not a condition.
Sub WriteLine(path, line)
    Dim f
    On Error Resume Next
    Set f = fso.OpenTextFile(path, 8, True)
    If Err.Number = 0 Then
        f.WriteLine line
        f.Close
    End If
    On Error GoTo 0
End Sub

' The last few lines of a file, so the box carries the reason and not only the exit code.
Function LastLines(path, count)
    Dim all, lines, first, i, out
    If Not fso.FileExists(path) Then
        LastLines = "The app wrote no log, which usually means the runtime stopped before it could start."
        Exit Function
    End If
    all = fso.OpenTextFile(path, 1).ReadAll
    lines = Split(Replace(all, vbCrLf, vbLf), vbLf)
    first = UBound(lines) - count + 1
    If first < 0 Then first = 0
    out = ""
    For i = first To UBound(lines)
        If Trim(lines(i)) <> "" Then out = out & lines(i) & vbCrLf
    Next
    If out = "" Then out = "The app's log is empty: it stopped before it wrote anything."
    LastLines = out
End Function

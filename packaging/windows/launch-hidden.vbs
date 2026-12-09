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

Dim shell, fso, here, logDir, logFile, appLog, appArgs, i, arg, command, rc, text

Set shell = CreateObject("WScript.Shell")
Set fso = CreateObject("Scripting.FileSystemObject")

' The first argument is the folder the launcher sits in; the rest belong to the app.
here = WScript.Arguments(0)
If Right(here, 1) <> "\" Then here = here & "\"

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

If Not fso.FileExists(here & "runtime\bin\java.exe") Then
    MsgBox "RYXO could not start: the runtime it carries is not there." & vbCrLf & vbCrLf & _
           "Expected: " & here & "runtime\bin\java.exe" & vbCrLf & _
           "Unpack the whole folder rather than the launcher on its own.", 16, "RYXO"
    WScript.Quit 1
End If

' Each token quoted exactly once: the runtime, the class path with its wildcard, the main class, then whatever the
' user passed. Nothing here is handed to a shell, so nothing here can be parsed a second time.
command = """" & here & "runtime\bin\java.exe"" -Dfile.encoding=UTF-8 -cp """ & here & "lib\*"" com.dsx.ui.Main" & appArgs

' One line before the start, so a runtime that dies before it can open its own log still leaves the command behind.
If fso.FileExists(logFile) Then
    If fso.GetFile(logFile).Size > 65536 Then fso.DeleteFile logFile, True
End If
WriteLine logFile, "starting: " & command

' 0 hides the console the app's runtime opens for itself; the app still draws its own windows.
rc = shell.Run(command, 0, True)

If rc <> 0 Then
    text = "RYXO stopped with an error (exit code " & rc & ")." & vbCrLf & vbCrLf & LastLines(appLog, 20)
    text = text & vbCrLf & vbCrLf & "The app's own log is " & appLog
    text = text & vbCrLf & "The launcher recorded the command it ran in " & logFile
    text = text & vbCrLf & "bin\ryxo.bat runs the same app with its output on screen."
    MsgBox text, 16, "RYXO"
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

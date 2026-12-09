' RYXO launcher, the half that reports a failure: start the app, keep what it writes, and say so when it stops with an
' error.
'
' Double-clicking Ryxo.cmd gives no console, so a start that failed used to do nothing at all: no window, no message,
' nothing to read. This runs the app with its output kept in a log, waits for it to finish, and shows a box with the
' last lines when it stops with an error. bin\ryxo.bat is the same app with the output on screen, for watching a
' problem while it happens.

Option Explicit

Dim shell, fso, here, logDir, logFile, appArgs, i, arg, command, rc, text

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

If Not fso.FileExists(here & "runtime\bin\java.exe") Then
    MsgBox "RYXO could not start: the runtime it carries is not there." & vbCrLf & vbCrLf & _
           "Expected: " & here & "runtime\bin\java.exe" & vbCrLf & _
           "Unpack the whole folder rather than the launcher on its own.", 16, "RYXO"
    WScript.Quit 1
End If

command = """" & here & "runtime\bin\java.exe"" -Dfile.encoding=UTF-8 -cp """ & here & "lib\*"" com.dsx.ui.Main" & appArgs
' 0 hides the console the app's runtime opens for itself; the app still draws its own windows. Both streams go to the
' log, so a failure leaves something to read.
rc = shell.Run("cmd /c """"" & command & " > """ & logFile & """ 2>&1""""", 0, True)

If rc <> 0 Then
    text = "RYXO stopped with an error (exit code " & rc & ")." & vbCrLf & vbCrLf & LastLines(logFile, 24)
    text = text & vbCrLf & vbCrLf & "The whole log is " & logFile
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

' The last few lines of a file, so the box carries the reason and not only the exit code.
Function LastLines(path, count)
    Dim all, lines, first, i, out
    If Not fso.FileExists(path) Then
        LastLines = "The launcher wrote no log, which usually means the runtime or the libraries are missing."
        Exit Function
    End If
    all = fso.OpenTextFile(path, 1).ReadAll
    If Len(Trim(all)) = 0 Then
        LastLines = "The launcher wrote nothing before it stopped."
        Exit Function
    End If
    lines = Split(Replace(all, vbCr, ""), vbLf)
    first = UBound(lines) - count + 1
    If first < 0 Then first = 0
    out = ""
    For i = first To UBound(lines)
        If i > first Then out = out & vbCrLf
        out = out & lines(i)
    Next
    LastLines = out
End Function

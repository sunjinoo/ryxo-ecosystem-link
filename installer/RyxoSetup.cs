// RYXO's own installer.
//
// This is the window a person sees when they run RYXO-Setup-<version>-<edition>.exe: our own pages, our own colours,
// our own buttons, our own progress, drawn by us instead of the stock jpackage/WiX wizard. The payload it installs is
// the jpackage app-image, packed into this file as payload.zip, so the program that lands on disk is still the one
// jpackage built.
//
// Modes:
//   (no arguments)            the interactive installer
//   /quiet                    silent install, default location, no window, exit code 0 or 1
//   /dir=<path>               install somewhere else
//   /no-launch                do not start the app when the interactive install finishes
//   /uninstall                silent uninstall (the Uninstall.exe this installer writes uses this)
//
// Written against .NET Framework 4.8 so it runs on a machine with nothing installed but Windows itself.

using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.Globalization;
using System.IO;
using System.IO.Compression;
using System.Reflection;
using System.Runtime.InteropServices;
using System.Threading;
using System.Windows;
using System.Windows.Automation;
using System.Windows.Controls;
using System.Windows.Input;
using System.Windows.Media;
using System.Windows.Media.Animation;
using System.Windows.Media.Effects;
using System.Windows.Media.Imaging;
using Microsoft.Win32;

namespace RyxoSetup
{
    internal static class Program
    {
        [STAThread]
        private static int Main(string[] args)
        {
            Options options = Options.Parse(args);

            if (options.Uninstall)
            {
                return Uninstaller.Run(options);
            }

            if (options.UninstallRun)
            {
                return Uninstaller.RunFromTemp(options.UninstallDir);
            }

            if (options.Quiet)
            {
                return Engine.Install(options, null);
            }

            Application app = new Application { ShutdownMode = ShutdownMode.OnMainWindowClose };
            SetupWindow window = new SetupWindow(options);
            app.Run(window);
            return window.ExitCode;
        }
    }

    /// <summary>What the command line asked for. Unknown switches are ignored rather than refused.</summary>
    internal sealed class Options
    {
        public bool Quiet;
        public bool Uninstall;
        public bool UninstallRun;
        public string UninstallDir;
        public bool NoLaunch;
        public string Dir;

        public static Options Parse(string[] args)
        {
            Options o = new Options();
            if (args == null) return o;
            for (int i = 0; i < args.Length; i++)
            {
                string raw = args[i];
                if (raw == null) continue;
                string a = raw.Trim();
                string lower = a.ToLowerInvariant();
                if (lower == "/quiet" || lower == "/silent" || lower == "/s" || lower == "/verysilent") o.Quiet = true;
                else if (lower == "/uninstall" || lower == "/remove" || lower == "/x") o.Uninstall = true;
                else if (lower == "/no-launch" || lower == "/nolaunch") o.NoLaunch = true;
                else if (lower.StartsWith("/dir=")) o.Dir = a.Substring(5).Trim('"');
                else if (lower == "/uninstall-run")
                {
                    o.UninstallRun = true;
                    if (i + 1 < args.Length) o.UninstallDir = args[i + 1].Trim('"');
                }
            }
            return o;
        }
    }

    /// <summary>The facts this build of the installer carries. Written by the workflow at build time.</summary>
    internal static class SetupInfo
    {
        public const string Product = "RYXO";
        public const string Publisher = "Mohamed.A.F";
        public const string Edition = Build.Edition;
        public const string Version = Build.Version;

        public static string EditionLabel
        {
            get
            {
                switch (Edition.ToLowerInvariant())
                {
                    case "lite": return "Lite";
                    case "max": return "Max";
                    case "infinity": return "Infinity";
                    default: return Edition;
                }
            }
        }

        /// <summary>The Arabic line under the product name, one per edition.</summary>
        public static string Tagline
        {
            get
            {
                switch (Edition.ToLowerInvariant())
                {
                    case "lite": return "نسخة خفيفة، سريعة، وكل الأساسيات موجودة";
                    case "max": return "نسخة كاملة بكل المظاهر والأدوات";
                    case "infinity": return "نسخة بكل حاجة، ومعاها الذكاء الاصطناعي المحلي";
                    default: return "سطح مكتب بشكل تاني";
                }
            }
        }

        public static string RegistryKey
        {
            get { return @"Software\Microsoft\Windows\CurrentVersion\Uninstall\RYXO-" + EditionLabel; }
        }

        public static string DisplayName
        {
            get { return Product + " " + EditionLabel + " " + Version; }
        }
    }

    /// <summary>Paths the install writes to, in one place so install and uninstall cannot disagree.</summary>
    internal static class Paths
    {
        public static string DefaultDir
        {
            get { return Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "RYXO"); }
        }

        public static string Launcher(string dir) { return Path.Combine(dir, "RYXO.exe"); }
        public static string UninstallerExe(string dir) { return Path.Combine(dir, "Uninstall.exe"); }

        public static string DesktopShortcut
        {
            get
            {
                string desktop = Environment.GetFolderPath(Environment.SpecialFolder.DesktopDirectory);
                return Path.Combine(desktop, "RYXO " + SetupInfo.EditionLabel + ".lnk");
            }
        }

        public static string StartMenuFolder
        {
            get
            {
                return Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.Programs), "RYXO");
            }
        }

        public static string StartMenuShortcut
        {
            get { return Path.Combine(StartMenuFolder, "RYXO " + SetupInfo.EditionLabel + ".lnk"); }
        }

        public static string StartMenuUninstallShortcut
        {
            get { return Path.Combine(StartMenuFolder, "Uninstall RYXO " + SetupInfo.EditionLabel + ".lnk"); }
        }
    }

    /// <summary>Installing and uninstalling, with no UI in it: the window calls this, and /quiet calls it directly.</summary>
    internal static class Engine
    {
        public sealed class Report
        {
            public long TotalBytes;
            public long DoneBytes;
            public int Files;
            public string Current = "";
        }

        public static int Install(Options options, Action<Report> progress)
        {
            string dir = string.IsNullOrWhiteSpace(options.Dir) ? Paths.DefaultDir : options.Dir;
            Report report = new Report();
            try
            {
                Log.Info("install: edition " + SetupInfo.Edition + " " + SetupInfo.Version + " into " + dir);

                // A previous install is replaced, not merged: a file left from an older build would otherwise sit in
                // the folder for ever and be loaded by the new program.
                if (Directory.Exists(dir)) RemoveDirectory(dir);
                Directory.CreateDirectory(dir);

                Extract(dir, report, progress);
                report.Current = "creating shortcuts";
                if (progress != null) progress(report);

                Shortcut.Create(Paths.DesktopShortcut, Paths.Launcher(dir), dir,
                    Paths.Launcher(dir) + ",0", "RYXO " + SetupInfo.EditionLabel);
                Shortcut.Create(Paths.StartMenuShortcut, Paths.Launcher(dir), dir,
                    Paths.Launcher(dir) + ",0", "RYXO " + SetupInfo.EditionLabel);
                Directory.CreateDirectory(Paths.StartMenuFolder);
                Shortcut.Create(Paths.StartMenuUninstallShortcut, Paths.UninstallerExe(dir), dir,
                    Paths.UninstallerExe(dir) + ",0", "Uninstall RYXO " + SetupInfo.EditionLabel);

                File.Copy(Assembly.GetExecutingAssembly().Location, Paths.UninstallerExe(dir), true);
                Registry.Register(dir, InstalledBytes(dir));

                Log.Info("install: " + report.Files + " files, " + report.TotalBytes + " bytes, finished");
                return 0;
            }
            catch (Exception e)
            {
                Log.Error("install failed: " + e);
                return 1;
            }
        }

        private static void Extract(string dir, Report report, Action<Report> progress)
        {
            Assembly asm = Assembly.GetExecutingAssembly();
            using (Stream raw = asm.GetManifestResourceStream("payload.zip"))
            {
                if (raw == null) throw new InvalidOperationException("this installer carries no payload");
                using (ZipArchive zip = new ZipArchive(raw, ZipArchiveMode.Read))
                {
                    foreach (ZipArchiveEntry entry in zip.Entries)
                    {
                        report.TotalBytes += entry.Length;
                    }
                    string root = dir.TrimEnd(Path.DirectorySeparatorChar) + Path.DirectorySeparatorChar;
                    byte[] buffer = new byte[1024 * 1024];
                    foreach (ZipArchiveEntry entry in zip.Entries)
                    {
                        string name = entry.FullName.Replace('/', Path.DirectorySeparatorChar);
                        string target = Path.GetFullPath(Path.Combine(root, name));
                        if (!target.StartsWith(root, StringComparison.OrdinalIgnoreCase))
                        {
                            throw new InvalidOperationException("the payload holds a path outside the install folder: " + entry.FullName);
                        }
                        if (entry.FullName.EndsWith("/") || entry.Name.Length == 0)
                        {
                            Directory.CreateDirectory(target);
                            continue;
                        }
                        Directory.CreateDirectory(Path.GetDirectoryName(target));
                        using (Stream input = entry.Open())
                        using (FileStream output = new FileStream(target, FileMode.Create, FileAccess.Write, FileShare.None))
                        {
                            int read;
                            while ((read = input.Read(buffer, 0, buffer.Length)) > 0)
                            {
                                output.Write(buffer, 0, read);
                                report.DoneBytes += read;
                                if (progress != null)
                                {
                                    report.Current = entry.FullName;
                                    progress(report);
                                }
                            }
                        }
                        report.Files++;
                        if (progress != null)
                        {
                            report.Current = entry.FullName;
                            progress(report);
                        }
                    }
                }
            }
        }

        public static long InstalledBytes(string dir)
        {
            long total = 0;
            try
            {
                foreach (string f in Directory.GetFiles(dir, "*", SearchOption.AllDirectories))
                {
                    try { total += new FileInfo(f).Length; } catch (Exception) { }
                }
            }
            catch (Exception) { }
            return total;
        }

        public static void RemoveDirectory(string dir)
        {
            // Files the app may still hold open for a moment are retried rather than left behind.
            for (int attempt = 0; attempt < 5; attempt++)
            {
                try
                {
                    if (!Directory.Exists(dir)) return;
                    Directory.Delete(dir, true);
                    return;
                }
                catch (Exception)
                {
                    Thread.Sleep(300);
                }
            }
            if (Directory.Exists(dir)) Directory.Delete(dir, true);
        }
    }

    /// <summary>Shortcuts through the shell's own COM object, so no extra library is carried.</summary>
    internal static class Shortcut
    {
        public static void Create(string path, string target, string workingDir, string icon, string description)
        {
            try
            {
                Directory.CreateDirectory(Path.GetDirectoryName(path));
                Type shellType = Type.GetTypeFromProgID("WScript.Shell");
                if (shellType == null) throw new InvalidOperationException("no WScript.Shell on this machine");
                object shell = Activator.CreateInstance(shellType);
                object link = shellType.InvokeMember("CreateShortcut", BindingFlags.InvokeMethod, null, shell, new object[] { path });
                Type linkType = link.GetType();
                linkType.InvokeMember("TargetPath", BindingFlags.SetProperty, null, link, new object[] { target });
                linkType.InvokeMember("WorkingDirectory", BindingFlags.SetProperty, null, link, new object[] { workingDir });
                linkType.InvokeMember("IconLocation", BindingFlags.SetProperty, null, link, new object[] { icon });
                linkType.InvokeMember("Description", BindingFlags.SetProperty, null, link, new object[] { description });
                linkType.InvokeMember("Save", BindingFlags.InvokeMethod, null, link, new object[] { });
                Log.Info("shortcut: " + path + " -> " + target);
            }
            catch (Exception e)
            {
                Log.Error("shortcut failed for " + path + ": " + e.Message);
                throw;
            }
        }

        public static void Delete(string path)
        {
            try { if (File.Exists(path)) File.Delete(path); }
            catch (Exception e) { Log.Error("could not delete shortcut " + path + ": " + e.Message); }
        }
    }

    /// <summary>The Add or Remove entry, under the current user, named for the edition.</summary>
    internal static class Registry
    {
        public static void Register(string dir, long bytes)
        {
            using (RegistryKey key = Microsoft.Win32.Registry.CurrentUser.CreateSubKey(SetupInfo.RegistryKey))
            {
                if (key == null) throw new InvalidOperationException("could not open the uninstall key");
                key.SetValue("DisplayName", SetupInfo.DisplayName);
                key.SetValue("DisplayVersion", SetupInfo.Version);
                key.SetValue("Publisher", SetupInfo.Publisher);
                key.SetValue("InstallLocation", dir);
                key.SetValue("DisplayIcon", Paths.Launcher(dir) + ",0");
                key.SetValue("UninstallString", "\"" + Paths.UninstallerExe(dir) + "\"");
                key.SetValue("QuietUninstallString", "\"" + Paths.UninstallerExe(dir) + "\" /quiet");
                key.SetValue("InstallDate", DateTime.Now.ToString("yyyyMMdd", CultureInfo.InvariantCulture));
                key.SetValue("EstimatedSize", (int)Math.Max(1, bytes / 1024), RegistryValueKind.DWord);
                key.SetValue("NoModify", 1, RegistryValueKind.DWord);
                key.SetValue("NoRepair", 1, RegistryValueKind.DWord);
                key.SetValue("Edition", SetupInfo.EditionLabel);
                Log.Info("uninstall entry: HKCU\\" + SetupInfo.RegistryKey + " (" + SetupInfo.DisplayName + ")");
            }
        }

        public static void Remove()
        {
            try { Microsoft.Win32.Registry.CurrentUser.DeleteSubKeyTree(SetupInfo.RegistryKey, false); }
            catch (Exception e) { Log.Error("could not remove the uninstall key: " + e.Message); }
        }
    }

    internal static class Uninstaller
    {
        public static int Run(Options options)
        {
            string dir = Path.GetDirectoryName(Assembly.GetExecutingAssembly().Location);
            Log.Info("uninstall: from " + dir);
            Shortcut.Delete(Paths.DesktopShortcut);
            Shortcut.Delete(Paths.StartMenuShortcut);
            Shortcut.Delete(Paths.StartMenuUninstallShortcut);
            try
            {
                if (Directory.Exists(Paths.StartMenuFolder) && Directory.GetFileSystemEntries(Paths.StartMenuFolder).Length == 0)
                {
                    Directory.Delete(Paths.StartMenuFolder);
                }
            }
            catch (Exception e) { Log.Error("could not remove the Start menu folder: " + e.Message); }
            Registry.Remove();

            // The program cannot delete the folder it is running from, so it hands that to a copy in the temp folder
            // and waits for it: when this process returns, the folder is gone.
            try
            {
                string temp = Path.Combine(Path.GetTempPath(), "ryxo-uninstall-" + Guid.NewGuid().ToString("N") + ".exe");
                File.Copy(Assembly.GetExecutingAssembly().Location, temp, true);
                ProcessStartInfo psi = new ProcessStartInfo(temp, "/uninstall-run \"" + dir + "\"");
                psi.UseShellExecute = false;
                psi.CreateNoWindow = true;
                using (Process p = Process.Start(psi))
                {
                    if (p != null) p.WaitForExit(120000);
                }
                Log.Info("uninstall: finished");
                return 0;
            }
            catch (Exception e)
            {
                Log.Error("uninstall failed: " + e);
                return 1;
            }
        }

        /// <summary>The temp copy's job: remove the folder, then ask Windows to delete the copy itself.</summary>
        public static int RunFromTemp(string dir)
        {
            Thread.Sleep(400);
            try
            {
                if (Directory.Exists(dir)) Engine.RemoveDirectory(dir);
                Log.Info("uninstall: removed " + dir);
            }
            catch (Exception e)
            {
                Log.Error("uninstall: could not remove " + dir + ": " + e.Message);
                return 1;
            }
            string self = Assembly.GetExecutingAssembly().Location;
            NativeMethods.MoveFileEx(self, null, NativeMethods.MOVEFILE_DELAY_UNTIL_REBOOT);
            return 0;
        }
    }

    internal static class NativeMethods
    {
        public const int MOVEFILE_DELAY_UNTIL_REBOOT = 0x4;

        [DllImport("kernel32.dll", SetLastError = true, CharSet = CharSet.Unicode)]
        public static extern bool MoveFileEx(string existing, string target, int flags);
    }

    internal static class Log
    {
        private static readonly object Gate = new object();

        private static string File_()
        {
            try
            {
                string dir = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "RYXO", "logs");
                Directory.CreateDirectory(dir);
                return Path.Combine(dir, "setup.log");
            }
            catch (Exception)
            {
                return null;
            }
        }

        public static void Info(string message) { Write("INFO  " + message); }
        public static void Error(string message) { Write("ERROR " + message); }

        private static void Write(string line)
        {
            string text = DateTime.Now.ToString("yyyy-MM-dd HH:mm:ss", CultureInfo.InvariantCulture) + "  " + line + Environment.NewLine;
            try
            {
                lock (Gate)
                {
                    string path = File_();
                    if (path != null) System.IO.File.AppendAllText(path, text);
                }
            }
            catch (Exception) { }
            try { Console.WriteLine(text.TrimEnd()); } catch (Exception) { }
        }
    }
}

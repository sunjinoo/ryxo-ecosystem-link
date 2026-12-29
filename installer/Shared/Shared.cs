// What the installer and the uninstaller both need: where things live, the Add or Remove entry, shortcuts, the log,
// and the uninstall itself. One copy, compiled into both programs, so the two can never disagree about a path.

using System;
using System.Diagnostics;
using System.Globalization;
using System.IO;
using System.Reflection;
using System.Runtime.InteropServices;
using System.Threading;
using Microsoft.Win32;

namespace RyxoSetup
{
    /// <summary>The facts this build carries. Written by the workflow at build time into Build.cs.</summary>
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
                    case "lite": return "نسخة خفيفة وسريعة، وكل الأساسيات موجودة";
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

        /// <summary>The product line the installer prints, in Arabic like the rest of the page. The English
        /// DisplayName above stays for Windows - the Add or Remove entry, the shortcuts and the folder - because
        /// those are machine names, and the page a person reads is not the place to mix the two.</summary>
        public static string ProductLine
        {
            get
            {
                switch (Edition.ToLowerInvariant())
                {
                    case "lite": return "\u0631\u064a\u0643\u0633\u0648 \u0644\u0627\u064a\u062a " + Version;
                    case "max": return "\u0631\u064a\u0643\u0633\u0648 \u0645\u0627\u0643\u0633 " + Version;
                    case "infinity": return "\u0631\u064a\u0643\u0633\u0648 \u0625\u0646\u0641\u064a\u0646\u064a\u062a\u064a " + Version;
                    default: return Product + " " + EditionLabel + " " + Version;
                }
            }
        }
    }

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
            get { return Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.Programs), "RYXO"); }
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

    internal static class Files
    {
        public static long Bytes(string dir)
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

        public static void RemoveTree(string dir)
        {
            // Files the app may still hold open for a moment are retried rather than left behind.
            for (int attempt = 0; attempt < 20; attempt++)
            {
                try
                {
                    if (!Directory.Exists(dir)) return;
                    Directory.Delete(dir, true);
                    return;
                }
                catch (Exception)
                {
                    Thread.Sleep(500);
                }
            }
            if (Directory.Exists(dir)) Directory.Delete(dir, true);
        }
    }

    internal static class Uninstaller
    {
        /// <summary>Uninstalls the folder this program runs from, then gets out of the way of its own deletion.</summary>
        public static int Run()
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

            // The program cannot delete the folder it is running from, so it hands that to a copy in the temp folder.
            // This process does not wait for the copy: the copy has to outlive it to delete the folder it runs from,
            // and waiting here would make each of them wait for the other.
            try
            {
                string temp = Path.Combine(Path.GetTempPath(), "ryxo-uninstall-" + Guid.NewGuid().ToString("N") + ".exe");
                File.Copy(Assembly.GetExecutingAssembly().Location, temp, true);
                ProcessStartInfo psi = new ProcessStartInfo(temp, "/run \"" + dir + "\"");
                psi.UseShellExecute = false;
                psi.CreateNoWindow = true;
                Process.Start(psi);
                Log.Info("uninstall: handed the folder to " + temp);
                return 0;
            }
            catch (Exception e)
            {
                Log.Error("uninstall failed: " + e);
                return 1;
            }
        }

        /// <summary>The temp copy's job: wait for the program that started it to go, remove the folder, then ask
        /// Windows to delete the copy itself.</summary>
        public static int RunFromTemp(string dir)
        {
            string running = Path.Combine(dir ?? "", "Uninstall.exe");
            for (int attempt = 0; attempt < 240; attempt++)
            {
                try
                {
                    if (!File.Exists(running)) break;
                    using (new FileStream(running, FileMode.Open, FileAccess.Read, FileShare.None)) { }
                    break;
                }
                catch (IOException)
                {
                    Thread.Sleep(250);
                }
                catch (UnauthorizedAccessException)
                {
                    Thread.Sleep(250);
                }
            }
            try
            {
                if (!string.IsNullOrEmpty(dir) && Directory.Exists(dir)) Files.RemoveTree(dir);
                if (!string.IsNullOrEmpty(dir) && Directory.Exists(dir)) Directory.Delete(dir, true);
            }
            catch (Exception e)
            {
                // Not through Log: the log lives inside the folder being deleted, and writing to it would put the
                // folder back - which is exactly what left a logs\setup.log behind on the first real run.
                Log.WriteTemp("uninstall: could not remove " + dir + ": " + e.Message);
                return 1;
            }
            NativeMethods.MoveFileEx(Assembly.GetExecutingAssembly().Location, null, NativeMethods.MOVEFILE_DELAY_UNTIL_REBOOT);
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

        private static string Path_()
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

        /// <summary>Writes beside the system temp folder, for the one moment when the install folder is being deleted.</summary>
        public static void WriteTemp(string message)
        {
            try
            {
                File.AppendAllText(Path.Combine(Path.GetTempPath(), "ryxo-setup.log"),
                        DateTime.Now.ToString("yyyy-MM-dd HH:mm:ss", CultureInfo.InvariantCulture) + "  " + message + Environment.NewLine);
            }
            catch (Exception) { }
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
                    string path = Path_();
                    if (path != null) File.AppendAllText(path, text);
                }
            }
            catch (Exception) { }
            try { Console.WriteLine(text.TrimEnd()); } catch (Exception) { }
        }
    }
}

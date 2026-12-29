// RYXO's own installer.
//
// This is the window a person sees when they run RYXO-Setup-<version>-<edition>.exe: our pages, our colours, our
// buttons, our progress, drawn by us instead of the stock jpackage/WiX wizard. The payload it installs is the
// jpackage app-image, compressed into payload.zip and appended to this program's own file (see Payload below), so the
// program that lands on disk is still the one jpackage built.
//
// Modes:
//   (no arguments)   the interactive installer
//   /quiet           silent install, default location, no window, exit code 0 or 1
//   /dir=<path>      install somewhere else
//   /no-launch       do not start the app when the interactive install finishes
//
// Written against .NET Framework 4.8, which every Windows 10 and 11 machine already has.

using System;
using System.Diagnostics;
using System.IO;
using System.IO.Compression;
using System.Reflection;
using System.Threading;
using System.Windows;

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
                return Uninstaller.Run();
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
        public bool NoDesktopShortcut;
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
                else if (lower == "/run")
                {
                    o.UninstallRun = true;
                    if (i + 1 < args.Length) o.UninstallDir = args[i + 1].Trim('"');
                }
            }
            return o;
        }
    }

    /// <summary>
    /// The payload, appended to this program's own file by the build: the zip, then its length and a marker as two
    /// 64-bit words. Appending beats embedding for a payload this size: the compiler never has to hold a gigabyte of
    /// resource, and the installer reads it straight from its own file instead of from memory.
    /// </summary>
    internal static class Payload
    {
        private const long Marker = 0x5259584F50415931; // "RYXOPAY1"
        private const int Footer = 16;

        public static long Length
        {
            get
            {
                using (Stream s = Open())
                {
                    return s.Length;
                }
            }
        }

        public static Stream Open()
        {
            string path = Assembly.GetExecutingAssembly().Location;
            FileStream file = new FileStream(path, FileMode.Open, FileAccess.Read, FileShare.Read);
            try
            {
                if (file.Length < Footer) throw new InvalidOperationException("this installer carries no payload");
                file.Seek(-Footer, SeekOrigin.End);
                byte[] footer = new byte[Footer];
                int read = 0;
                while (read < Footer)
                {
                    int n = file.Read(footer, read, Footer - read);
                    if (n <= 0) throw new InvalidOperationException("this installer carries no payload");
                    read += n;
                }
                long length = BitConverter.ToInt64(footer, 0);
                long marker = BitConverter.ToInt64(footer, 8);
                if (marker != Marker || length <= 0 || length > file.Length - Footer)
                {
                    throw new InvalidOperationException("this installer carries no payload");
                }
                return new Blob(file, file.Length - Footer - length, length);
            }
            catch (Exception)
            {
                file.Dispose();
                throw;
            }
        }

        /// <summary>A read-only window onto the payload inside the installer file.</summary>
        private sealed class Blob : Stream
        {
            private readonly FileStream inner;
            private readonly long start;
            private readonly long length;
            private long position;

            public Blob(FileStream inner, long start, long length)
            {
                this.inner = inner;
                this.start = start;
                this.length = length;
            }

            public override bool CanRead { get { return true; } }
            public override bool CanSeek { get { return true; } }
            public override bool CanWrite { get { return false; } }
            public override long Length { get { return length; } }

            public override long Position
            {
                get { return position; }
                set { position = value; }
            }

            public override int Read(byte[] buffer, int offset, int count)
            {
                long left = length - position;
                if (left <= 0) return 0;
                if (count > left) count = (int)left;
                inner.Seek(start + position, SeekOrigin.Begin);
                int read = inner.Read(buffer, offset, count);
                if (read > 0) position += read;
                return read;
            }

            public override long Seek(long offset, SeekOrigin origin)
            {
                long next = origin == SeekOrigin.Begin ? offset : origin == SeekOrigin.Current ? position + offset : length + offset;
                position = Math.Max(0, Math.Min(length, next));
                return position;
            }

            public override void Flush() { }
            public override void SetLength(long value) { throw new NotSupportedException(); }
            public override void Write(byte[] buffer, int offset, int count) { throw new NotSupportedException(); }

            protected override void Dispose(bool disposing)
            {
                if (disposing) inner.Dispose();
                base.Dispose(disposing);
            }
        }
    }

    /// <summary>Installing, with no UI in it: the window calls this, and /quiet calls it directly.</summary>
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
                Log.Info("install: " + SetupInfo.DisplayName + " into " + dir);

                // A previous install is replaced, not merged: a file left from an older build would otherwise sit in
                // the folder for ever and be loaded by the new program.
                if (Directory.Exists(dir)) Files.RemoveTree(dir);
                Directory.CreateDirectory(dir);

                Extract(dir, report, progress);

                report.Current = "creating shortcuts";
                if (progress != null) progress(report);
                if (!options.NoDesktopShortcut)
                {
                    Shortcut.Create(Paths.DesktopShortcut, Paths.Launcher(dir), dir, Paths.Launcher(dir) + ",0", "RYXO " + SetupInfo.EditionLabel);
                }
                Shortcut.Create(Paths.StartMenuShortcut, Paths.Launcher(dir), dir, Paths.Launcher(dir) + ",0", "RYXO " + SetupInfo.EditionLabel);
                Directory.CreateDirectory(Paths.StartMenuFolder);

                // The uninstaller is its own small program, written from this one's resource: an Add or Remove entry
                // that pointed back at the installer would leave a copy of the whole payload on the disk.
                using (Stream u = Assembly.GetExecutingAssembly().GetManifestResourceStream("uninstaller.exe"))
                {
                    if (u == null) throw new InvalidOperationException("this installer carries no uninstaller");
                    using (FileStream o = new FileStream(Paths.UninstallerExe(dir), FileMode.Create, FileAccess.Write))
                    {
                        u.CopyTo(o);
                    }
                }
                Shortcut.Create(Paths.StartMenuUninstallShortcut, Paths.UninstallerExe(dir), dir, Paths.UninstallerExe(dir) + ",0", "Uninstall RYXO " + SetupInfo.EditionLabel);

                Registry.Register(dir, Files.Bytes(dir));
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
            using (Stream raw = Payload.Open())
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
}

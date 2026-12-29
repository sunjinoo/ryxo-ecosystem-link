// The uninstaller: the small program the Add or Remove entry runs. It is built from the same shared source as the
// installer, so both agree about every path, and it carries no payload of its own.

using System;

namespace RyxoSetup
{
    internal static class Program
    {
        [STAThread]
        private static int Main(string[] args)
        {
            bool fromTemp = false;
            string dir = null;
            for (int i = 0; i < args.Length; i++)
            {
                string a = (args[i] ?? "").Trim();
                if (a.Equals("/run", StringComparison.OrdinalIgnoreCase))
                {
                    fromTemp = true;
                    if (i + 1 < args.Length) dir = args[i + 1].Trim('"');
                }
            }
            if (fromTemp) return Uninstaller.RunFromTemp(dir);
            return Uninstaller.Run();
        }
    }
}

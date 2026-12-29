// The RYXO installer window: our own pages, colours and buttons, drawn with WPF primitives so it needs no image
// assets beyond the mark itself.

using System;
using System.Diagnostics;
using System.Globalization;
using System.IO;
using System.Reflection;
using System.Threading;
using System.Windows;
using System.Windows.Automation;
using System.Windows.Controls;
using System.Windows.Input;
using System.Windows.Media;
using System.Windows.Media.Animation;
using System.Windows.Media.Effects;
using System.Windows.Media.Imaging;

namespace RyxoSetup
{
    internal sealed class SetupWindow : Window
    {
        // The palette: the deep navy and the indigo/violet the signature skin uses, so the installer and the program
        // look like the same product.
        private static readonly Color Ink = Color.FromRgb(0xF2, 0xF4, 0xFF);
        private static readonly Color Dim = Color.FromRgb(0x9A, 0xA5, 0xBF);
        private static readonly Color Accent = Color.FromRgb(0x6C, 0x74, 0xF5);
        private static readonly Color Accent2 = Color.FromRgb(0xA8, 0x55, 0xF7);

        private readonly Options options;
        private string installDir;

        private readonly Grid content = new Grid();
        private readonly TextBlock title = new TextBlock();
        private readonly TextBlock subtitle = new TextBlock();
        private readonly StackPanel footerButtons = new StackPanel { Orientation = Orientation.Horizontal, HorizontalAlignment = HorizontalAlignment.Right };
        private readonly TextBlock footerHint = new TextBlock();
        private readonly StackPanel dots = new StackPanel { Orientation = Orientation.Horizontal, VerticalAlignment = VerticalAlignment.Center };
        private readonly Button primary = new Button();
        private readonly Button back = new Button();
        private int step;

        private bool desktopShortcut = true;
        private bool installStarted;
        private bool finishAdded;
        private bool runAfter = true;

        public int ExitCode { get; private set; }

        public SetupWindow(Options options)
        {
            this.options = options;
            installDir = string.IsNullOrWhiteSpace(options.Dir) ? Paths.DefaultDir : options.Dir;
            runAfter = !options.NoLaunch;

            Title = "RYXO Setup " + SetupInfo.Version;
            Width = 920;
            Height = 580;
            WindowStyle = WindowStyle.None;
            ResizeMode = ResizeMode.NoResize;
            AllowsTransparency = true;
            Background = Brushes.Transparent;
            WindowStartupLocation = WindowStartupLocation.CenterScreen;
            UseLayoutRounding = true;
            FontFamily = new FontFamily("Segoe UI");
            SnapsToDevicePixels = true;

            Content = BuildShell();
            ShowStep(0);

            PreviewKeyDown += OnKey;
            MouseLeftButtonDown += (s, e) =>
            {
                if (e.ButtonState == MouseButtonState.Pressed)
                {
                    try { DragMove(); } catch (InvalidOperationException) { }
                }
            };

            Opacity = 0;
            Loaded += (s, e) =>
            {
                BeginAnimation(OpacityProperty, new DoubleAnimation(0, 1, TimeSpan.FromMilliseconds(260)));
            };
        }

        // ------------------------------------------------------------------ the frame

        private UIElement BuildShell()
        {
            Border root = new Border
            {
                CornerRadius = new CornerRadius(22),
                BorderThickness = new Thickness(1),
                BorderBrush = new SolidColorBrush(Color.FromArgb(0x2E, 0xFF, 0xFF, 0xFF)),
                Effect = new DropShadowEffect { BlurRadius = 42, ShadowDepth = 0, Opacity = 0.6, Color = Colors.Black },
                ClipToBounds = true
            };
            LinearGradientBrush backdrop = new LinearGradientBrush { StartPoint = new Point(0, 0), EndPoint = new Point(1, 1) };
            backdrop.GradientStops.Add(new GradientStop(Color.FromRgb(0x0A, 0x0B, 0x14), 0));
            backdrop.GradientStops.Add(new GradientStop(Color.FromRgb(0x14, 0x1A, 0x2E), 0.55));
            backdrop.GradientStops.Add(new GradientStop(Color.FromRgb(0x0B, 0x0D, 0x18), 1));
            root.Background = backdrop;

            Grid shell = new Grid();
            shell.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(336) });
            shell.ColumnDefinitions.Add(new ColumnDefinition());
            root.Child = shell;

            shell.Children.Add(BuildBrandPanel());

            Grid right = new Grid { Margin = new Thickness(38, 26, 34, 24) };
            right.RowDefinitions.Add(new RowDefinition { Height = GridLength.Auto });
            right.RowDefinitions.Add(new RowDefinition { Height = GridLength.Auto });
            right.RowDefinitions.Add(new RowDefinition());
            right.RowDefinitions.Add(new RowDefinition { Height = GridLength.Auto });
            Grid.SetColumn(right, 1);
            shell.Children.Add(right);

            // top: the step dots and our own close button
            Grid top = new Grid();
            top.ColumnDefinitions.Add(new ColumnDefinition());
            top.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
            dots.Margin = new Thickness(0, 4, 0, 0);
            top.Children.Add(dots);
            Button close = IconButton("CloseButton", "\u2715", "إلغاء");
            close.HorizontalAlignment = HorizontalAlignment.Right;
            close.Click += (s, e) => { ExitCode = 1602; Close(); };
            Grid.SetColumn(close, 1);
            top.Children.Add(close);
            right.Children.Add(top);

            title.FontSize = 25;
            title.FontWeight = FontWeights.SemiBold;
            title.Foreground = new SolidColorBrush(Ink);
            title.Margin = new Thickness(0, 18, 0, 4);

            StackPanel head = new StackPanel();
            Grid.SetRow(head, 1);
            head.Margin = new Thickness(0, 18, 0, 0);
            head.Children.Add(title);
            subtitle.FontSize = 13.5;
            subtitle.Foreground = new SolidColorBrush(Dim);
            subtitle.Margin = new Thickness(0, 0, 0, 0);
            subtitle.TextWrapping = TextWrapping.Wrap;
            head.Children.Add(subtitle);
            right.Children.Add(head);

            Grid.SetRow(content, 2);
            content.Margin = new Thickness(0, 22, 0, 12);
            right.Children.Add(content);

            Grid bottom = new Grid();
            bottom.ColumnDefinitions.Add(new ColumnDefinition());
            bottom.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
            Grid.SetRow(bottom, 3);
            footerHint.FontSize = 11.5;
            footerHint.Foreground = new SolidColorBrush(Color.FromRgb(0x6E, 0x79, 0x96));
            footerHint.VerticalAlignment = VerticalAlignment.Center;
            footerHint.TextWrapping = TextWrapping.Wrap;
            bottom.Children.Add(footerHint);

            StyleButton(back, "رجوع", false);
            AutomationProperties.SetAutomationId(back, "BackButton");
            back.Margin = new Thickness(0, 0, 10, 0);
            back.Click += (s, e) => ShowStep(Math.Max(0, step - 1));

            StyleButton(primary, "التالي", true);
            AutomationProperties.SetAutomationId(primary, "PrimaryButton");

            footerButtons.Children.Add(back);
            footerButtons.Children.Add(primary);
            Grid.SetColumn(footerButtons, 1);
            bottom.Children.Add(footerButtons);
            right.Children.Add(bottom);

            return root;
        }

        private UIElement BuildBrandPanel()
        {
            Grid panel = new Grid();
            panel.ClipToBounds = true;

            LinearGradientBrush bg = new LinearGradientBrush { StartPoint = new Point(0, 0), EndPoint = new Point(0.4, 1) };
            bg.GradientStops.Add(new GradientStop(Color.FromRgb(0x15, 0x1D, 0x3A), 0));
            bg.GradientStops.Add(new GradientStop(Color.FromRgb(0x0C, 0x10, 0x22), 1));
            panel.Background = bg;

            // Two soft glows: the only decoration, and what makes the panel read as glass rather than a flat block.
            panel.Children.Add(Glow(Accent, 0.55, 380, -70, -80));
            panel.Children.Add(Glow(Accent2, 0.45, 320, 90, 300));

            StackPanel stack = new StackPanel { Margin = new Thickness(40, 54, 30, 34) };

            Border markHolder = new Border
            {
                Width = 104,
                Height = 104,
                CornerRadius = new CornerRadius(26),
                Background = new SolidColorBrush(Color.FromArgb(0x1F, 0xFF, 0xFF, 0xFF)),
                BorderBrush = new SolidColorBrush(Color.FromArgb(0x33, 0xFF, 0xFF, 0xFF)),
                BorderThickness = new Thickness(1),
                Effect = new DropShadowEffect { BlurRadius = 30, ShadowDepth = 0, Opacity = 0.45, Color = Accent }
            };
            ImageSource mark = LoadMark();
            if (mark != null)
            {
                markHolder.Child = new Image { Source = mark, Stretch = Stretch.Uniform, Margin = new Thickness(16) };
            }
            else
            {
                markHolder.Child = new TextBlock
                {
                    Text = "R",
                    FontSize = 48,
                    FontWeight = FontWeights.Bold,
                    Foreground = Brushes.White,
                    HorizontalAlignment = HorizontalAlignment.Center,
                    VerticalAlignment = VerticalAlignment.Center
                };
            }
            stack.Children.Add(markHolder);

            TextBlock name = new TextBlock
            {
                Text = "RYXO",
                FontSize = 40,
                FontWeight = FontWeights.Bold,
                Foreground = Brushes.White,
                Margin = new Thickness(0, 26, 0, 0)
            };
            stack.Children.Add(name);

            Border chip = new Border
            {
                CornerRadius = new CornerRadius(999),
                BorderThickness = new Thickness(1),
                BorderBrush = new SolidColorBrush(Color.FromArgb(0x66, 0xA8, 0x55, 0xF7)),
                Background = new SolidColorBrush(Color.FromArgb(0x22, 0x6C, 0x74, 0xF5)),
                Padding = new Thickness(12, 5, 12, 5),
                HorizontalAlignment = HorizontalAlignment.Left,
                Margin = new Thickness(0, 14, 0, 0),
                Child = new TextBlock
                {
                    Text = "نسخة " + SetupInfo.EditionLabel,
                    FontSize = 12,
                    FontWeight = FontWeights.SemiBold,
                    Foreground = new SolidColorBrush(Color.FromRgb(0xDC, 0xE1, 0xFF))
                }
            };
            stack.Children.Add(chip);

            TextBlock tagline = new TextBlock
            {
                Text = SetupInfo.Tagline,
                FontSize = 13,
                Foreground = new SolidColorBrush(Color.FromRgb(0xB6, 0xC0, 0xDA)),
                TextWrapping = TextWrapping.Wrap,
                Margin = new Thickness(0, 18, 0, 0),
                LineHeight = 22
            };
            stack.Children.Add(tagline);

            TextBlock version = new TextBlock
            {
                Text = "الإصدار " + SetupInfo.Version + "  •  " + SetupInfo.Publisher,
                FlowDirection = FlowDirection.LeftToRight,
                FontSize = 11,
                Foreground = new SolidColorBrush(Color.FromRgb(0x70, 0x7B, 0x99)),
                Margin = new Thickness(0, 26, 0, 0)
            };
            stack.Children.Add(version);

            panel.Children.Add(stack);
            return panel;
        }

        private static UIElement Glow(Color color, double alpha, double size, double x, double y)
        {
            System.Windows.Shapes.Ellipse e = new System.Windows.Shapes.Ellipse { Width = size, Height = size, HorizontalAlignment = HorizontalAlignment.Left, VerticalAlignment = VerticalAlignment.Top, Margin = new Thickness(x, y, 0, 0) };
            RadialGradientBrush b = new RadialGradientBrush();
            b.GradientStops.Add(new GradientStop(Color.FromArgb((byte)(alpha * 255), color.R, color.G, color.B), 0));
            b.GradientStops.Add(new GradientStop(Color.FromArgb(0, color.R, color.G, color.B), 1));
            e.Fill = b;
            e.IsHitTestVisible = false;
            return e;
        }

        private static ImageSource LoadMark()
        {
            try
            {
                Assembly asm = Assembly.GetExecutingAssembly();
                using (Stream s = asm.GetManifestResourceStream("mark.png"))
                {
                    if (s == null) return null;
                    BitmapImage image = new BitmapImage();
                    image.BeginInit();
                    image.StreamSource = s;
                    image.CacheOption = BitmapCacheOption.OnLoad;
                    image.EndInit();
                    return image;
                }
            }
            catch (Exception)
            {
                return null;
            }
        }

        // ------------------------------------------------------------------ the pages

        private void ShowStep(int next)
        {
            step = next;
            content.Children.Clear();
            dots.Children.Clear();
            footerHint.Text = "";

            for (int i = 0; i < 4; i++)
            {
                Border dot = new Border
                {
                    Width = i == step ? 22 : 8,
                    Height = 8,
                    CornerRadius = new CornerRadius(4),
                    Margin = new Thickness(0, 0, 6, 0),
                    Background = new SolidColorBrush(i == step ? Accent : Color.FromArgb(0x40, 0xFF, 0xFF, 0xFF))
                };
                dots.Children.Add(dot);
            }

            back.Visibility = step == 0 || step >= 2 ? Visibility.Collapsed : Visibility.Visible;

            switch (step)
            {
                case 0: WelcomePage(); break;
                case 1: OptionsPage(); break;
                case 2: ProgressPage(); break;
                default: DonePage(); break;
            }
        }

        private void WelcomePage()
        {
            title.Text = "أهلاً بيك في ريكسو";
            subtitle.Text = "خطوتين وتكون جاهز. التثبيت ليك لوحدك، من غير صلاحيات مدير.";
            SetPrimary("التالي", "NextButton", true);

            StackPanel list = new StackPanel();
            list.Children.Add(Bullet("تثبيت كامل على جهازك، والملفات كلها في مجلد واحد"));
            list.Children.Add(Bullet("اختصار على سطح المكتب وفي قائمة ابدأ"));
            list.Children.Add(Bullet("إزالة كاملة في أي وقت من إعدادات ويندوز"));
            list.Children.Add(Bullet("من غير أي ملفات أوامر — برنامج واحد، مضغوط بشكل محترم"));
            content.Children.Add(list);

            footerHint.Text = "المساحة المطلوبة: " + EstimatedSize();
        }

        private void OptionsPage()
        {
            title.Text = "مكان التثبيت";
            subtitle.Text = "سيبها زي ما هي، أو غيّرها لمكان تحبه.";
            SetPrimary("تثبيت", "InstallButton", true);

            StackPanel stack = new StackPanel();

            Grid row = new Grid();
            row.ColumnDefinitions.Add(new ColumnDefinition());
            row.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
            Border box = new Border
            {
                CornerRadius = new CornerRadius(12),
                Background = new SolidColorBrush(Color.FromArgb(0x14, 0xFF, 0xFF, 0xFF)),
                BorderThickness = new Thickness(1),
                BorderBrush = new SolidColorBrush(Color.FromArgb(0x26, 0xFF, 0xFF, 0xFF)),
                Padding = new Thickness(14, 12, 14, 12)
            };
            TextBlock pathText = new TextBlock
            {
                Text = installDir,
                FontSize = 13,
                Foreground = new SolidColorBrush(Ink),
                TextTrimming = TextTrimming.CharacterEllipsis
            };
            AutomationProperties.SetAutomationId(pathText, "InstallPath");
            box.Child = pathText;
            row.Children.Add(box);

            Button browse = new Button { Content = "تغيير…", Margin = new Thickness(10, 0, 0, 0) };
            StyleButton(browse, "تغيير…", false);
            AutomationProperties.SetAutomationId(browse, "BrowseButton");
            browse.Click += (s, e) =>
            {
                using (var dialog = new System.Windows.Forms.FolderBrowserDialog())
                {
                    dialog.Description = "اختر مكان تثبيت ريكسو";
                    dialog.SelectedPath = installDir;
                    if (dialog.ShowDialog() == System.Windows.Forms.DialogResult.OK && !string.IsNullOrWhiteSpace(dialog.SelectedPath))
                    {
                        pathText.Text = dialog.SelectedPath;
                        SetInstallDir(dialog.SelectedPath);
                    }
                }
            };
            Grid.SetColumn(browse, 1);
            row.Children.Add(browse);
            stack.Children.Add(row);

            CheckBox desktop = Check("اختصار على سطح المكتب", desktopShortcut, "DesktopShortcut");
            desktop.Margin = new Thickness(0, 24, 0, 0);
            desktop.Checked += (s, e) => { desktopShortcut = true; options.NoDesktopShortcut = false; };
            desktop.Unchecked += (s, e) => { desktopShortcut = false; options.NoDesktopShortcut = true; };
            stack.Children.Add(desktop);

            CheckBox run = Check("تشغيل ريكسو بعد التثبيت", runAfter, "RunAfterInstall");
            run.Margin = new Thickness(0, 14, 0, 0);
            run.Checked += (s, e) => runAfter = true;
            run.Unchecked += (s, e) => runAfter = false;
            stack.Children.Add(run);

            content.Children.Add(stack);
            footerHint.Text = "التثبيت هنا: " + Paths.StartMenuFolder;
        }

        private void ProgressPage()
        {
            title.Text = "بنثبّت ريكسو";
            subtitle.Text = "لحظات، وبنجهّز الملفات على جهازك.";
            primary.Visibility = Visibility.Collapsed;
            back.Visibility = Visibility.Collapsed;
            footerHint.Text = "";

            StackPanel stack = new StackPanel();

            Border track = new Border
            {
                Height = 10,
                CornerRadius = new CornerRadius(5),
                Background = new SolidColorBrush(Color.FromArgb(0x1F, 0xFF, 0xFF, 0xFF))
            };
            Border fill = new Border
            {
                Height = 10,
                CornerRadius = new CornerRadius(5),
                HorizontalAlignment = HorizontalAlignment.Left,
                Width = 0,
                Background = new LinearGradientBrush(Accent, Accent2, 0)
            };
            AutomationProperties.SetAutomationId(fill, "ProgressFill");
            Grid bar = new Grid();
            bar.Children.Add(track);
            bar.Children.Add(fill);
            stack.Children.Add(bar);

            TextBlock percent = new TextBlock
            {
                FontSize = 30,
                FontWeight = FontWeights.SemiBold,
                Foreground = new SolidColorBrush(Ink),
                Margin = new Thickness(0, 22, 0, 0)
            };
            AutomationProperties.SetAutomationId(percent, "ProgressPercent");
            stack.Children.Add(percent);

            TextBlock current = new TextBlock
            {
                FontSize = 12,
                Foreground = new SolidColorBrush(Dim),
                Margin = new Thickness(0, 6, 0, 0),
                TextTrimming = TextTrimming.CharacterEllipsis
            };
            AutomationProperties.SetAutomationId(current, "ProgressFile");
            stack.Children.Add(current);

            content.Children.Add(stack);

            // The window is already on the screen by the time this page is built, so a Loaded handler added now would
            // never fire: the install starts here, on this thread, and reports back through the dispatcher.
            // The bar follows the track's real width, not a width read once while the page was still being built: that
            // read is zero, so the bar sat still while the number counted up.
            fill.Width = 0;
            if (!installStarted)
            {
                installStarted = true;
                Thread worker = new Thread(() =>
                {
                    int code = Engine.Install(options, report =>
                    {
                        Dispatcher.BeginInvoke(new Action(() =>
                        {
                            double fraction = report.TotalBytes <= 0 ? 0 : (double)report.DoneBytes / report.TotalBytes;
                            fraction = Math.Max(0, Math.Min(1, fraction));
                            fill.Width = Math.Max(6, bar.ActualWidth * fraction);
                            percent.Text = ((int)Math.Round(fraction * 100)) + "%";
                            current.Text = report.Current;
                        }));
                    });
                    Dispatcher.BeginInvoke(new Action(() =>
                    {
                        if (code != 0)
                        {
                            title.Text = "التثبيت ما كملش";
                            subtitle.Text = "حصلت مشكلة. التفاصيل في setup.log جنب البرنامج.";
                            current.Text = Path.Combine(Paths.DefaultDir, "logs", "setup.log");
                            primary.Visibility = Visibility.Visible;
                            SetPrimary("إغلاق", "CloseButton2", false);
                            primary.Click -= PrimaryAdvance;
                            primary.Click += (s2, e2) => { ExitCode = code; Close(); };
                            return;
                        }
                        ShowStep(3);
                    }));
                });
                worker.IsBackground = true;
                worker.Start();
            }
        }

        private void DonePage()
        {
            title.Text = "خلصنا، ريكسو جاهز";
            subtitle.Text = "افتحه من سطح المكتب أو من قائمة ابدأ في أي وقت.";
            SetPrimary("تشغيل ريكسو", "LaunchButton", true);
            primary.Click -= PrimaryAdvance;
            primary.Click += (s, e) => { Launch(); ExitCode = 0; Close(); };

            StackPanel stack = new StackPanel();

            Border tick = new Border
            {
                Width = 64,
                Height = 64,
                CornerRadius = new CornerRadius(32),
                Background = new LinearGradientBrush(Accent, Accent2, 0),
                HorizontalAlignment = HorizontalAlignment.Left,
                Effect = new DropShadowEffect { BlurRadius = 28, ShadowDepth = 0, Opacity = 0.5, Color = Accent }
            };
            tick.Child = new TextBlock
            {
                Text = "\u2713",
                FontSize = 30,
                FontWeight = FontWeights.Bold,
                Foreground = Brushes.White,
                HorizontalAlignment = HorizontalAlignment.Center,
                VerticalAlignment = VerticalAlignment.Center
            };
            stack.Children.Add(tick);

            stack.Children.Add(new TextBlock
            {
                Text = SetupInfo.ProductLine,
                FontSize = 15,
                Foreground = new SolidColorBrush(Ink),
                Margin = new Thickness(0, 20, 0, 0)
            });
            stack.Children.Add(new TextBlock
            {
                Text = installDir,
                FontSize = 12,
                Foreground = new SolidColorBrush(Dim),
                Margin = new Thickness(0, 4, 0, 0),
                TextTrimming = TextTrimming.CharacterEllipsis
            });
            content.Children.Add(stack);

            if (!finishAdded)
            {
                finishAdded = true;
                Button finish = new Button { Content = "إنهاء", Margin = new Thickness(0, 0, 10, 0) };
                StyleButton(finish, "إنهاء", false);
                AutomationProperties.SetAutomationId(finish, "FinishButton");
                finish.Click += (s, e) => { ExitCode = 0; Close(); };
                footerButtons.Children.Insert(0, finish);
            }
        }

        // ------------------------------------------------------------------ actions

        private void Advance()
        {
            if (step == 0) { ShowStep(1); return; }
            if (step == 1) { ShowStep(2); return; }
            if (step >= 2) return;
        }

        private void PrimaryAdvance(object sender, RoutedEventArgs e) { Advance(); }

        private void SetPrimary(string text, string automationId, bool advance)
        {
            primary.Content = text;
            AutomationProperties.SetAutomationId(primary, automationId);
            primary.Visibility = Visibility.Visible;
            primary.Click -= PrimaryAdvance;
            primary.Click -= FinishClick;
            if (advance) primary.Click += PrimaryAdvance;
        }

        private void FinishClick(object sender, RoutedEventArgs e) { ExitCode = 0; Close(); }

        private void SetInstallDir(string dir)
        {
            // One value, read by the engine and by the finish page: the folder the person chose.
            installDir = dir;
            options.Dir = dir;
        }

        private void Launch()
        {
            try
            {
                string dir = string.IsNullOrWhiteSpace(options.Dir) ? installDir : options.Dir;
                ProcessStartInfo psi = new ProcessStartInfo(Paths.Launcher(dir)) { UseShellExecute = true, WorkingDirectory = dir };
                Process.Start(psi);
            }
            catch (Exception e)
            {
                Log.Error("could not start the app: " + e.Message);
            }
        }

        private void OnKey(object sender, KeyEventArgs e)
        {
            if (e.Key == Key.Escape && step < 2) { ExitCode = 1602; Close(); }
            else if (e.Key == Key.Enter && step < 2) Advance();
        }

        private string EstimatedSize()
        {
            try
            {
                long bytes = Payload.Length;
                if (bytes <= 0) return "";
                return (bytes / (1024.0 * 1024.0)).ToString("0", CultureInfo.InvariantCulture) + " \u0645\u064a\u062c\u0627\u0628\u0627\u064a\u062a \u0644\u0644\u062a\u0646\u0632\u064a\u0644";
            }
            catch (Exception e)
            {
                Log.Error("could not read the payload size: " + e.Message);
                return "";
            }
        }

        // ------------------------------------------------------------------ small builders

        private static UIElement Bullet(string text)
        {
            Grid row = new Grid { Margin = new Thickness(0, 0, 0, 14) };
            row.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
            row.ColumnDefinitions.Add(new ColumnDefinition());

            Border dot = new Border
            {
                Width = 7,
                Height = 7,
                CornerRadius = new CornerRadius(4),
                Background = new SolidColorBrush(Accent),
                VerticalAlignment = VerticalAlignment.Top,
                Margin = new Thickness(2, 7, 12, 0)
            };
            row.Children.Add(dot);

            TextBlock label = new TextBlock
            {
                Text = text,
                FontSize = 13.5,
                Foreground = new SolidColorBrush(Color.FromRgb(0xC9, 0xD2, 0xE8)),
                TextWrapping = TextWrapping.Wrap,
                LineHeight = 22
            };
            Grid.SetColumn(label, 1);
            row.Children.Add(label);
            return row;
        }

        private static CheckBox Check(string text, bool value, string automationId)
        {
            CheckBox box = new CheckBox
            {
                Content = text,
                IsChecked = value,
                FontSize = 13.5,
                Foreground = new SolidColorBrush(Color.FromRgb(0xC9, 0xD2, 0xE8)),
                VerticalContentAlignment = VerticalAlignment.Center
            };
            AutomationProperties.SetAutomationId(box, automationId);
            box.Template = CheckTemplate();
            return box;
        }

        private static ControlTemplate CheckTemplate()
        {
            ControlTemplate template = new ControlTemplate(typeof(CheckBox));
            FrameworkElementFactory root = new FrameworkElementFactory(typeof(StackPanel));
            root.SetValue(StackPanel.OrientationProperty, Orientation.Horizontal);

            FrameworkElementFactory boxBorder = new FrameworkElementFactory(typeof(Border), "Box");
            boxBorder.SetValue(Border.WidthProperty, 18.0);
            boxBorder.SetValue(Border.HeightProperty, 18.0);
            boxBorder.SetValue(Border.CornerRadiusProperty, new CornerRadius(5));
            boxBorder.SetValue(Border.BorderThicknessProperty, new Thickness(1));
            boxBorder.SetValue(Border.BorderBrushProperty, new SolidColorBrush(Color.FromArgb(0x55, 0xFF, 0xFF, 0xFF)));
            boxBorder.SetValue(Border.BackgroundProperty, new SolidColorBrush(Color.FromArgb(0x18, 0xFF, 0xFF, 0xFF)));
            boxBorder.SetValue(Border.MarginProperty, new Thickness(0, 0, 10, 0));
            boxBorder.SetValue(FrameworkElement.VerticalAlignmentProperty, VerticalAlignment.Center);

            FrameworkElementFactory mark = new FrameworkElementFactory(typeof(TextBlock), "Mark");
            mark.SetValue(TextBlock.TextProperty, "\u2713");
            mark.SetValue(TextBlock.FontSizeProperty, 11.0);
            mark.SetValue(TextBlock.FontWeightProperty, FontWeights.Bold);
            mark.SetValue(TextBlock.ForegroundProperty, Brushes.White);
            mark.SetValue(TextBlock.HorizontalAlignmentProperty, HorizontalAlignment.Center);
            mark.SetValue(TextBlock.VerticalAlignmentProperty, VerticalAlignment.Center);
            mark.SetValue(UIElement.VisibilityProperty, Visibility.Collapsed);
            boxBorder.AppendChild(mark);
            root.AppendChild(boxBorder);

            FrameworkElementFactory presenter = new FrameworkElementFactory(typeof(ContentPresenter));
            presenter.SetValue(FrameworkElement.VerticalAlignmentProperty, VerticalAlignment.Center);
            root.AppendChild(presenter);

            template.VisualTree = root;

            Trigger on = new Trigger { Property = CheckBox.IsCheckedProperty, Value = true };
            on.Setters.Add(new Setter(Border.BackgroundProperty, new LinearGradientBrush(Accent, Accent2, 0), "Box"));
            on.Setters.Add(new Setter(UIElement.VisibilityProperty, Visibility.Visible, "Mark"));
            template.Triggers.Add(on);
            return template;
        }

        private static void StyleButton(Button button, string text, bool isPrimary)
        {
            button.Content = text;
            button.FontSize = 13.5;
            button.FontWeight = isPrimary ? FontWeights.SemiBold : FontWeights.Normal;
            button.Foreground = new SolidColorBrush(isPrimary ? Colors.White : Color.FromRgb(0xC9, 0xD2, 0xE8));
            button.Cursor = Cursors.Hand;
            button.Padding = new Thickness(26, 11, 26, 11);
            button.BorderThickness = new Thickness(0);
            button.Focusable = false;
            button.Template = ButtonTemplate(isPrimary);
        }

        private static ControlTemplate ButtonTemplate(bool isPrimary)
        {
            ControlTemplate template = new ControlTemplate(typeof(Button));
            FrameworkElementFactory border = new FrameworkElementFactory(typeof(Border), "B");
            border.SetValue(Border.CornerRadiusProperty, new CornerRadius(11));
            border.SetValue(Border.BackgroundProperty, isPrimary
                ? (Brush)new LinearGradientBrush(Accent, Accent2, 0)
                : new SolidColorBrush(Color.FromArgb(0x1A, 0xFF, 0xFF, 0xFF)));
            if (isPrimary)
            {
                border.SetValue(UIElement.EffectProperty, new DropShadowEffect { BlurRadius = 22, ShadowDepth = 0, Opacity = 0.45, Color = Accent });
            }
            FrameworkElementFactory presenter = new FrameworkElementFactory(typeof(ContentPresenter));
            presenter.SetValue(FrameworkElement.HorizontalAlignmentProperty, HorizontalAlignment.Center);
            presenter.SetValue(FrameworkElement.VerticalAlignmentProperty, VerticalAlignment.Center);
            // The template has to carry the padding itself: a ContentPresenter inside a custom template does not pick
            // up the Button's own Padding, so the label was drawn outside its pill.
            presenter.SetValue(FrameworkElement.MarginProperty, new Thickness(26, 11, 26, 11));
            border.AppendChild(presenter);
            template.VisualTree = border;

            Trigger hover = new Trigger { Property = UIElement.IsMouseOverProperty, Value = true };
            hover.Setters.Add(new Setter(Border.BackgroundProperty, isPrimary
                ? (Brush)new LinearGradientBrush(Color.FromRgb(0x82, 0x89, 0xF7), Color.FromRgb(0xB8, 0x6B, 0xF8), 0)
                : new SolidColorBrush(Color.FromArgb(0x2A, 0xFF, 0xFF, 0xFF)), "B"));
            template.Triggers.Add(hover);

            Trigger press = new Trigger { Property = Button.IsPressedProperty, Value = true };
            press.Setters.Add(new Setter(UIElement.OpacityProperty, 0.82, "B"));
            template.Triggers.Add(press);
            return template;
        }

        private static Button IconButton(string automationId, string glyph, string tooltip)
        {
            Button b = new Button { Content = glyph, Width = 30, Height = 30, ToolTip = tooltip, Cursor = Cursors.Hand };
            AutomationProperties.SetAutomationId(b, automationId);
            b.Foreground = new SolidColorBrush(Color.FromRgb(0x8C, 0x97, 0xB2));
            b.FontSize = 13;
            b.Template = IconTemplate();
            return b;
        }

        private static ControlTemplate IconTemplate()
        {
            ControlTemplate template = new ControlTemplate(typeof(Button));
            FrameworkElementFactory border = new FrameworkElementFactory(typeof(Border), "B");
            border.SetValue(Border.CornerRadiusProperty, new CornerRadius(8));
            border.SetValue(Border.BackgroundProperty, Brushes.Transparent);
            FrameworkElementFactory presenter = new FrameworkElementFactory(typeof(ContentPresenter));
            presenter.SetValue(FrameworkElement.HorizontalAlignmentProperty, HorizontalAlignment.Center);
            presenter.SetValue(FrameworkElement.VerticalAlignmentProperty, VerticalAlignment.Center);
            border.AppendChild(presenter);
            template.VisualTree = border;
            Trigger hover = new Trigger { Property = UIElement.IsMouseOverProperty, Value = true };
            hover.Setters.Add(new Setter(Border.BackgroundProperty, new SolidColorBrush(Color.FromArgb(0x26, 0xFF, 0xFF, 0xFF)), "B"));
            template.Triggers.Add(hover);
            return template;
        }
    }
}


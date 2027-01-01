/*
 * Amplify Setup & Uninstaller
 * Hand-drawn dark frosted WPF installer inspired by Exhale's ExhaleSetup.cs,
 * restyled for Amplify with the Electric Cyan -> Cobalt Blue brand palette,
 * ambient drifting motes, spring PillButtons, animated CheckRow ticks, and
 * per-user installation (%LOCALAPPDATA%\Programs\Amplify, no UAC prompt).
 *
 * Compiled with Windows' built-in .NET Framework 4.8 C# compiler (csc.exe / C# 5).
 * Define UNINSTALLER to build "Uninstall Amplify.exe".
 */

using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.IO;
using System.IO.Compression;
using System.Linq;
using System.Reflection;
using System.Runtime.InteropServices;
using System.Text;
using System.Threading.Tasks;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Input;
using System.Windows.Media;
using System.Windows.Media.Animation;
using System.Windows.Media.Effects;
using System.Windows.Media.Imaging;
using System.Windows.Shapes;
using Microsoft.Win32;
using Path = System.Windows.Shapes.Path;

#if UNINSTALLER
[assembly: AssemblyTitle("Uninstall Amplify")]
#else
[assembly: AssemblyTitle("Amplify Setup")]
#endif
[assembly: AssemblyProduct("Amplify")]
[assembly: AssemblyCompany("Amplify")]
[assembly: AssemblyDescription("Native GPU-rendered music player with Nova Automix & custom shortcuts")]
[assembly: AssemblyCopyright("Copyright (c) 2026 Amplify")]
[assembly: AssemblyVersion(AmplifySetup.Product.Version)]
[assembly: AssemblyFileVersion(AmplifySetup.Product.Version)]

namespace AmplifySetup
{
    static class Product
    {
        public const string Name = "Amplify";
        public const string ExeName = "Amplify.exe";
        public const string Version = "1.0.0.0";
        public const string DisplayVersion = "0.10.6";
        public const string Publisher = "Amplify";
        public const string Tagline = "Native GPU-rendered music with Nova Automix & pure original audio.";
        public const string UninstallKey = @"Software\Microsoft\Windows\CurrentVersion\Uninstall\Amplify";
        public const string UninstallerName = "Uninstall Amplify.exe";

        public static string DefaultInstallDir
        {
            get
            {
                return System.IO.Path.Combine(
                    Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),
                    "Programs",
                    Name
                );
            }
        }

        public static string DataDir
        {
            get
            {
                return System.IO.Path.Combine(
                    Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),
                    "mystify"
                );
            }
        }
    }

    public static class Program
    {
        [STAThread]
        public static int Main(string[] args)
        {
            bool quiet = args.Any(a => a == "--quiet" || a == "/S");
            try
            {
#if UNINSTALLER
                string installDir;
                int dirArg = Array.IndexOf(args, "--dir");
                if (dirArg >= 0 && dirArg + 1 < args.Length)
                {
                    installDir = args[dirArg + 1];
                }
                else
                {
                    installDir = System.IO.Path.GetDirectoryName(Assembly.GetExecutingAssembly().Location);
                    string temp = System.IO.Path.Combine(System.IO.Path.GetTempPath(), "Amplify-Uninstall-" + Guid.NewGuid().ToString("N").Substring(0, 8) + ".exe");
                    File.Copy(Assembly.GetExecutingAssembly().Location, temp, true);
                    Process.Start(new ProcessStartInfo(temp, "--dir \"" + installDir + "\"" + (quiet ? " --quiet" : "")) { UseShellExecute = false });
                    return 0;
                }
                if (quiet)
                {
                    Installer.Uninstall(installDir, false, delegate { });
                    Installer.ScheduleSelfDelete();
                    return 0;
                }
                var app = new Application { ShutdownMode = ShutdownMode.OnMainWindowClose };
                var window = new SetupWindow(true, installDir, -1);
                int code = app.Run(window);
                Installer.ScheduleSelfDelete();
                return code;
#else
                if (quiet)
                {
                    Installer.Install(new InstallOptions
                    {
                        Directory = Product.DefaultInstallDir,
                        DesktopShortcut = true,
                        StartMenuShortcut = true
                    }, delegate { });
                    return 0;
                }
                int previewArg = Array.IndexOf(args, "--preview");
                int preview = -1;
                if (previewArg >= 0 && previewArg + 1 < args.Length) int.TryParse(args[previewArg + 1], out preview);
                var app = new Application { ShutdownMode = ShutdownMode.OnMainWindowClose };
                return app.Run(new SetupWindow(false, Product.DefaultInstallDir, preview));
#endif
            }
            catch (Exception ex)
            {
                if (!quiet)
                {
                    MessageBox.Show(
                        "Amplify Setup encountered an unexpected error:\n\n" + ex.Message,
                        Product.Name,
                        MessageBoxButton.OK,
                        MessageBoxImage.Error
                    );
                }
                return 1;
            }
        }
    }

    public class InstallOptions
    {
        public string Directory;
        public bool DesktopShortcut;
        public bool StartMenuShortcut;
    }

    public delegate void ProgressSink(double fraction, string headline, string detail);

    public static class Installer
    {
        public static Stream Resource(string name)
        {
            return Assembly.GetExecutingAssembly().GetManifestResourceStream(name);
        }

        public static bool HasPayload()
        {
            using (var s = Resource("payload.zip"))
            {
                return s != null && s.Length > 0;
            }
        }

        public static string ExistingVersion()
        {
            try
            {
                using (var key = Registry.CurrentUser.OpenSubKey(Product.UninstallKey))
                {
                    if (key != null) return key.GetValue("DisplayVersion") as string;
                }
            }
            catch (Exception) { }
            return null;
        }

        static void CloseRunning()
        {
            foreach (var procName in new[] { "Amplify", "Mystify" })
            {
                try
                {
                    foreach (var p in Process.GetProcessesByName(procName))
                    {
                        try
                        {
                            if (!p.CloseMainWindow() || !p.WaitForExit(3000))
                                p.Kill();
                        }
                        catch (Exception) { }
                    }
                }
                catch (Exception) { }
            }
        }

        static void CreateShortcut(string linkPath, string targetPath, string workDir, string description)
        {
            try
            {
                Type shellType = Type.GetTypeFromProgID("WScript.Shell");
                if (shellType == null) return;
                object shell = Activator.CreateInstance(shellType);
                object shortcut = shellType.InvokeMember("CreateShortcut", BindingFlags.InvokeMethod, null, shell, new object[] { linkPath });
                Type scType = shortcut.GetType();
                scType.InvokeMember("TargetPath", BindingFlags.SetProperty, null, shortcut, new object[] { targetPath });
                scType.InvokeMember("WorkingDirectory", BindingFlags.SetProperty, null, shortcut, new object[] { workDir });
                scType.InvokeMember("IconLocation", BindingFlags.SetProperty, null, shortcut, new object[] { targetPath + ",0" });
                scType.InvokeMember("Description", BindingFlags.SetProperty, null, shortcut, new object[] { description });
                scType.InvokeMember("Save", BindingFlags.InvokeMethod, null, shortcut, null);
            }
            catch (Exception) { }
        }

        public static void Install(InstallOptions opts, ProgressSink progress)
        {
            progress(0.05, "Preparing installation…", opts.Directory);
            CloseRunning();

            if (!Directory.Exists(opts.Directory))
                Directory.CreateDirectory(opts.Directory);

            using (var payload = Resource("payload.zip"))
            {
                if (payload == null)
                    throw new InvalidOperationException(
                        "No compiled Amplify.exe payload is embedded in this preview installer yet. " +
                        "Build Amplify with Rust (`cargo build --release -p mystify`) and run `scripts\\package-windows.ps1` to bundle the full installer."
                    );

                using (var zip = new ZipArchive(payload, ZipArchiveMode.Read))
                {
                    int total = Math.Max(1, zip.Entries.Count);
                    int done = 0;
                    foreach (var entry in zip.Entries)
                    {
                        string dest = System.IO.Path.GetFullPath(System.IO.Path.Combine(opts.Directory, entry.FullName));
                        string root = System.IO.Path.GetFullPath(opts.Directory);
                        if (!dest.StartsWith(root, StringComparison.OrdinalIgnoreCase))
                            continue;
                        if (string.IsNullOrEmpty(entry.Name))
                        {
                            Directory.CreateDirectory(dest);
                        }
                        else
                        {
                            string parent = System.IO.Path.GetDirectoryName(dest);
                            if (!string.IsNullOrEmpty(parent)) Directory.CreateDirectory(parent);
                            entry.ExtractToFile(dest, true);
                        }
                        done++;
                        progress(0.10 + 0.72 * ((double)done / total), "Installing Amplify files…", entry.FullName);
                    }
                }
            }

            progress(0.86, "Creating shortcuts…", "");
            string exePath = System.IO.Path.Combine(opts.Directory, Product.ExeName);
            if (opts.StartMenuShortcut)
            {
                string programs = Environment.GetFolderPath(Environment.SpecialFolder.Programs);
                CreateShortcut(System.IO.Path.Combine(programs, "Amplify.lnk"), exePath, opts.Directory, Product.Tagline);
            }
            if (opts.DesktopShortcut)
            {
                string desktop = Environment.GetFolderPath(Environment.SpecialFolder.DesktopDirectory);
                CreateShortcut(System.IO.Path.Combine(desktop, "Amplify.lnk"), exePath, opts.Directory, Product.Tagline);
            }

            progress(0.94, "Registering Amplify…", Product.UninstallKey);
            string uninstPath = System.IO.Path.Combine(opts.Directory, Product.UninstallerName);
            using (var key = Registry.CurrentUser.CreateSubKey(Product.UninstallKey))
            {
                if (key != null)
                {
                    key.SetValue("DisplayName", Product.Name);
                    key.SetValue("Publisher", Product.Publisher);
                    key.SetValue("DisplayVersion", Product.DisplayVersion);
                    key.SetValue("InstallLocation", opts.Directory);
                    key.SetValue("DisplayIcon", "\"" + exePath + "\",0");
                    key.SetValue("UninstallString", "\"" + (File.Exists(uninstPath) ? uninstPath : exePath) + "\"");
                    key.SetValue("NoModify", 1, RegistryValueKind.DWord);
                    key.SetValue("NoRepair", 1, RegistryValueKind.DWord);
                }
            }
            progress(1.0, "Ready to listen.", Product.Name + " " + Product.DisplayVersion);
        }

        public static void Uninstall(string installDir, bool removeData, ProgressSink progress)
        {
            progress(0.15, "Closing Amplify…", "");
            CloseRunning();

            progress(0.40, "Removing shortcuts…", "");
            foreach (var link in new[]
            {
                System.IO.Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.Programs), "Amplify.lnk"),
                System.IO.Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.DesktopDirectory), "Amplify.lnk"),
            })
            {
                try { if (File.Exists(link)) File.Delete(link); } catch (Exception) { }
            }

            progress(0.65, "Removing application files…", installDir);
            try { if (Directory.Exists(installDir)) Directory.Delete(installDir, true); } catch (Exception) { }

            if (removeData)
            {
                progress(0.85, "Removing local preferences & cache…", Product.DataDir);
                try { if (Directory.Exists(Product.DataDir)) Directory.Delete(Product.DataDir, true); } catch (Exception) { }
            }

            try { Registry.CurrentUser.DeleteSubKeyTree(Product.UninstallKey, false); } catch (Exception) { }
            progress(1.0, "Amplify has been removed.", "");
        }

        public static void ScheduleSelfDelete()
        {
            try
            {
                string self = Assembly.GetExecutingAssembly().Location;
                if (self.IndexOf("Amplify-Uninstall-", StringComparison.OrdinalIgnoreCase) < 0) return;
                Process.Start(new ProcessStartInfo("cmd.exe", "/c ping 127.0.0.1 -n 2 > nul & del /f /q \"" + self + "\"")
                {
                    WindowStyle = ProcessWindowStyle.Hidden,
                    CreateNoWindow = true,
                    UseShellExecute = false
                });
            }
            catch (Exception) { }
        }
    }

    // ───────────────────────────── Visual Theme ─────────────────────────────

    static class Theme
    {
        public static readonly Color Bg = Color.FromRgb(0x06, 0x09, 0x0F);
        public static readonly Color Surface = Color.FromArgb(0xB8, 0x0E, 0x14, 0x1F);
        public static readonly Color Rail = Color.FromArgb(0xA6, 0x09, 0x0E, 0x17);
        public static readonly Color Hairline = Color.FromArgb(0x1C, 0xFF, 0xFF, 0xFF);
        public static readonly Color Ink = Color.FromRgb(0xF4, 0xF8, 0xFF);
        public static readonly Color Dim = Color.FromRgb(0xA4, 0xB6, 0xCF);
        public static readonly Color Faint = Color.FromRgb(0x6D, 0x80, 0x99);
        public static readonly Color Accent = Color.FromRgb(0x18, 0xB8, 0xFF);
        public static readonly Color AccentDeep = Color.FromRgb(0x1D, 0x5E, 0xFF);
        public static readonly Color Danger = Color.FromRgb(0xFF, 0x6B, 0x9E);

        public static readonly FontFamily HeadingFont = new FontFamily("Segoe UI Variable Display, Segoe UI");
        public static readonly FontFamily BodyFont = new FontFamily("Segoe UI Variable Text, Segoe UI");

        public static SolidColorBrush Brush(Color c) { var b = new SolidColorBrush(c); b.Freeze(); return b; }

        public static TextBlock Text(string text, double size, FontWeight weight, Color color, bool heading = false)
        {
            return new TextBlock
            {
                Text = text,
                FontSize = size,
                FontWeight = weight,
                Foreground = Brush(color),
                FontFamily = heading ? HeadingFont : BodyFont,
                TextWrapping = TextWrapping.Wrap,
            };
        }

        public static ImageSource Logo()
        {
            try
            {
                var stream = Installer.Resource("amplify.png");
                if (stream == null) return null;
                var img = new BitmapImage();
                img.BeginInit();
                img.StreamSource = stream;
                img.CacheOption = BitmapCacheOption.OnLoad;
                img.EndInit();
                img.Freeze();
                return img;
            }
            catch (Exception) { return null; }
        }

        public static readonly IEasingFunction Out = new CubicEase { EasingMode = EasingMode.EaseOut };
        public static readonly IEasingFunction InOut = new SineEase { EasingMode = EasingMode.EaseInOut };

        public static void Animate(Animatable target, DependencyProperty prop, double to, int ms, IEasingFunction easing = null, int delay = 0)
        {
            target.BeginAnimation(prop, new DoubleAnimation(to, TimeSpan.FromMilliseconds(ms))
            {
                EasingFunction = easing ?? Out,
                BeginTime = TimeSpan.FromMilliseconds(delay)
            });
        }

        public static void Animate(UIElement target, DependencyProperty prop, double to, int ms, IEasingFunction easing = null, int delay = 0)
        {
            target.BeginAnimation(prop, new DoubleAnimation(to, TimeSpan.FromMilliseconds(ms))
            {
                EasingFunction = easing ?? Out,
                BeginTime = TimeSpan.FromMilliseconds(delay)
            });
        }

        public static void AnimateColor(SolidColorBrush brush, Color to, int ms)
        {
            brush.BeginAnimation(SolidColorBrush.ColorProperty, new ColorAnimation(to, TimeSpan.FromMilliseconds(ms)) { EasingFunction = Out });
        }
    }

    class PillButton : Border
    {
        public event Action Click;
        readonly SolidColorBrush fill;
        readonly Color color;
        readonly ScaleTransform scale = new ScaleTransform(1, 1);
        readonly TextBlock label;
        bool enabled = true;

        public PillButton(string text, bool primary)
        {
            color = primary ? Theme.Accent : Theme.Ink;
            fill = new SolidColorBrush(primary ? Color.FromArgb(0xD8, 0x18, 0xB8, 0xFF) : Color.FromArgb(0x0E, 0xFF, 0xFF, 0xFF));
            Background = fill;
            BorderBrush = Theme.Brush(primary ? Color.FromArgb(0xFF, 0x3D, 0xCA, 0xFF) : Color.FromArgb(0x2E, 0xFF, 0xFF, 0xFF));
            BorderThickness = new Thickness(1.2);
            CornerRadius = new CornerRadius(22);
            Height = 44;
            MinWidth = 128;
            Padding = new Thickness(24, 0, 24, 0);
            Margin = new Thickness(12, 0, 0, 0);
            Cursor = Cursors.Hand;
            RenderTransformOrigin = new Point(0.5, 0.5);
            RenderTransform = scale;

            label = Theme.Text(text, 14.5, FontWeights.SemiBold, primary ? Color.FromRgb(0x03, 0x12, 0x1F) : Theme.Dim, true);
            label.VerticalAlignment = VerticalAlignment.Center;
            label.HorizontalAlignment = HorizontalAlignment.Center;
            label.TextWrapping = TextWrapping.NoWrap;
            Child = label;

            MouseEnter += delegate
            {
                if (!enabled) return;
                Theme.AnimateColor(fill, primary ? Color.FromArgb(0xFF, 0x38, 0xC9, 0xFF) : Color.FromArgb(0x22, 0xFF, 0xFF, 0xFF), 150);
            };
            MouseLeave += delegate
            {
                Theme.AnimateColor(fill, primary ? Color.FromArgb(0xD8, 0x18, 0xB8, 0xFF) : Color.FromArgb(0x0E, 0xFF, 0xFF, 0xFF), 200);
                Press(false);
            };
            MouseLeftButtonDown += delegate(object s, MouseButtonEventArgs e) { if (enabled) { Press(true); e.Handled = true; } };
            MouseLeftButtonUp += delegate(object s, MouseButtonEventArgs e)
            {
                if (!enabled) return;
                Press(false);
                e.Handled = true;
                if (Click != null) Click();
            };
        }

        public string Label { set { label.Text = value; } }
        public bool Enabled
        {
            get { return enabled; }
            set
            {
                enabled = value;
                Theme.Animate(this, OpacityProperty, value ? 1 : 0.35, 160);
                Cursor = value ? Cursors.Hand : Cursors.Arrow;
            }
        }

        void Press(bool down)
        {
            var spring = new ElasticEase { Oscillations = 1, Springiness = 6, EasingMode = EasingMode.EaseOut };
            Theme.Animate(scale, ScaleTransform.ScaleXProperty, down ? 0.96 : 1, down ? 80 : 380, down ? Theme.Out : spring);
            Theme.Animate(scale, ScaleTransform.ScaleYProperty, down ? 0.96 : 1, down ? 80 : 380, down ? Theme.Out : spring);
        }
    }

    class CheckRow : Grid
    {
        readonly Border box;
        readonly Path tick;
        readonly SolidColorBrush boxFill;
        bool isChecked;

        public CheckRow(string title, string detail, bool initial)
        {
            Cursor = Cursors.Hand;
            Background = Brushes.Transparent;
            Margin = new Thickness(0, 0, 0, 14);
            ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(36) });
            ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(1, GridUnitType.Star) });

            boxFill = new SolidColorBrush(Colors.Transparent);
            box = new Border
            {
                Width = 21,
                Height = 21,
                CornerRadius = new CornerRadius(6),
                BorderThickness = new Thickness(1.4),
                BorderBrush = Theme.Brush(Theme.Faint),
                Background = boxFill,
                VerticalAlignment = VerticalAlignment.Top,
                HorizontalAlignment = HorizontalAlignment.Left,
                Margin = new Thickness(0, 1, 0, 0),
            };
            tick = new Path
            {
                Data = Geometry.Parse("M 4.5,11 L 9,15.2 L 16.5,6.5"),
                Stroke = Theme.Brush(Color.FromRgb(0x03, 0x12, 0x1F)),
                StrokeThickness = 2.3,
                StrokeStartLineCap = PenLineCap.Round,
                StrokeEndLineCap = PenLineCap.Round,
                StrokeLineJoin = PenLineJoin.Round,
                StrokeDashArray = new DoubleCollection { 10, 10 },
                StrokeDashOffset = 10,
            };
            box.Child = new Canvas { Children = { tick } };
            Children.Add(box);

            var text = new StackPanel();
            text.Children.Add(Theme.Text(title, 14.5, FontWeights.SemiBold, Theme.Ink));
            if (detail != null)
            {
                var sub = Theme.Text(detail, 12.5, FontWeights.Normal, Theme.Dim);
                sub.Margin = new Thickness(0, 2, 0, 0);
                text.Children.Add(sub);
            }
            Grid.SetColumn(text, 1);
            Children.Add(text);

            MouseLeftButtonDown += delegate(object s, MouseButtonEventArgs e) { e.Handled = true; };
            MouseLeftButtonUp += delegate { SetChecked(!isChecked, true); };
            SetChecked(initial, false);
        }

        public bool Checked { get { return isChecked; } }

        void SetChecked(bool value, bool animate)
        {
            isChecked = value;
            int ms = animate ? 220 : 0;
            Theme.AnimateColor(boxFill, value ? Theme.Accent : Colors.Transparent, ms);
            box.BorderBrush = Theme.Brush(value ? Theme.Accent : Theme.Faint);
            Theme.Animate(tick, Shape.StrokeDashOffsetProperty, value ? 0 : 10, animate ? 280 : 0, Theme.Out, value && animate ? 60 : 0);
        }
    }

    // ───────────────────────────── Ambient Background ─────────────────────────────

    class WaveBackdrop : Grid
    {
        public WaveBackdrop()
        {
            IsHitTestVisible = false;
            Background = Theme.Brush(Theme.Bg);
            Children.Add(Glow(640, -180, -240, Color.FromArgb(0x3A, 0x18, 0xB8, 0xFF), 44, 9500));
            Children.Add(Glow(560, 420, 180, Color.FromArgb(0x34, 0x1D, 0x5E, 0xFF), -52, 11800));
            Children.Add(Glow(420, 120, 320, Color.FromArgb(0x1E, 0x00, 0xE5, 0xFF), 28, 13200));
            Children.Add(Motes());
        }

        static Ellipse Glow(double size, double left, double top, Color color, double drift, int millis)
        {
            var e = new Ellipse
            {
                Width = size,
                Height = size,
                HorizontalAlignment = HorizontalAlignment.Left,
                VerticalAlignment = VerticalAlignment.Top,
                Margin = new Thickness(left, top, 0, 0),
                Fill = new RadialGradientBrush(color, Color.FromArgb(0, color.R, color.G, color.B)),
            };
            var tr = new TranslateTransform();
            e.RenderTransform = tr;
            tr.BeginAnimation(TranslateTransform.XProperty, Sway(0, drift, millis));
            e.BeginAnimation(OpacityProperty, Sway(0.65, 1.0, millis * 2 / 3));
            return e;
        }

        static DoubleAnimation Sway(double from, double to, int millis)
        {
            return new DoubleAnimation(from, to, TimeSpan.FromMilliseconds(millis))
            {
                AutoReverse = true,
                RepeatBehavior = RepeatBehavior.Forever,
                EasingFunction = Theme.InOut
            };
        }

        static Canvas Motes()
        {
            var rnd = new Random(42);
            var canvas = new Canvas();
            for (int i = 0; i < 32; i++)
            {
                double d = 1.6 + rnd.NextDouble() * 2.2;
                var dot = new Ellipse
                {
                    Width = d,
                    Height = d,
                    Fill = Theme.Brush(rnd.NextDouble() < 0.7 ? Theme.Accent : Theme.AccentDeep),
                    Opacity = 0,
                };
                Canvas.SetLeft(dot, rnd.NextDouble() * 880);
                Canvas.SetTop(dot, 220 + rnd.NextDouble() * 360);
                var rise = new TranslateTransform();
                dot.RenderTransform = rise;
                int dur = 5200 + rnd.Next(4800);
                int delay = rnd.Next(3500);
                rise.BeginAnimation(TranslateTransform.YProperty, new DoubleAnimation(0, -140 - rnd.Next(120), TimeSpan.FromMilliseconds(dur))
                {
                    BeginTime = TimeSpan.FromMilliseconds(delay),
                    RepeatBehavior = RepeatBehavior.Forever,
                });
                dot.BeginAnimation(OpacityProperty, new DoubleAnimationUsingKeyFrames
                {
                    BeginTime = TimeSpan.FromMilliseconds(delay),
                    RepeatBehavior = RepeatBehavior.Forever,
                    Duration = TimeSpan.FromMilliseconds(dur),
                    KeyFrames =
                    {
                        new LinearDoubleKeyFrame(0, KeyTime.FromPercent(0)),
                        new LinearDoubleKeyFrame(0.65, KeyTime.FromPercent(0.28)),
                        new LinearDoubleKeyFrame(0.45, KeyTime.FromPercent(0.75)),
                        new LinearDoubleKeyFrame(0, KeyTime.FromPercent(1.0)),
                    }
                });
                canvas.Children.Add(dot);
            }
            return canvas;
        }
    }

    // ───────────────────────────── Main Window ─────────────────────────────

    public class SetupWindow : Window
    {
        readonly bool uninstall;
        string installDir;
        int step;
        readonly ContentControl host = new ContentControl();
        readonly List<TextBlock> stepLabels = new List<TextBlock>();
        readonly List<Ellipse> stepDots = new List<Ellipse>();
        readonly PillButton primary;
        readonly PillButton secondary;
        readonly string[] stepNames;

        CheckRow optDesktop;
        CheckRow optStartMenu;
        CheckRow optRemoveData;
        TextBox pathBox;
        Rectangle progressFill;
        TextBlock progressHead;
        TextBlock progressSub;
        bool working;

        public SetupWindow(bool uninstall, string initialDir, int preview)
        {
            this.uninstall = uninstall;
            this.installDir = initialDir;
            this.stepNames = uninstall
                ? new[] { "Confirm", "Remove", "Done" }
                : new[] { "Welcome", "Location", "Install", "Done" };

            Title = uninstall ? "Uninstall Amplify" : "Amplify Setup";
            Width = 860;
            Height = 540;
            WindowStartupLocation = WindowStartupLocation.CenterScreen;
            WindowStyle = WindowStyle.None;
            AllowsTransparency = true;
            Background = Brushes.Transparent;
            ResizeMode = ResizeMode.NoResize;

            var card = new Border
            {
                CornerRadius = new CornerRadius(18),
                BorderThickness = new Thickness(1),
                BorderBrush = Theme.Brush(Theme.Hairline),
                Background = Theme.Brush(Theme.Bg),
                ClipToBounds = true,
                Effect = new DropShadowEffect { BlurRadius = 32, ShadowDepth = 6, Opacity = 0.50, Color = Colors.Black },
                Margin = new Thickness(24),
            };
            card.MouseLeftButtonDown += delegate(object s, MouseButtonEventArgs e)
            {
                if (e.ButtonState == MouseButtonState.Pressed && e.OriginalSource is FrameworkElement)
                {
                    try { DragMove(); } catch (Exception) { }
                }
            };

            var root = new Grid();
            root.SizeChanged += delegate
            {
                root.Clip = new RectangleGeometry(new Rect(0, 0, root.ActualWidth, root.ActualHeight), 17, 17);
            };
            root.Children.Add(new WaveBackdrop());

            var layout = new Grid();
            layout.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(248) });
            layout.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(1, GridUnitType.Star) });

            // Left frosted rail (Exhale layout!)
            var rail = new Border
            {
                Background = Theme.Brush(Theme.Rail),
                BorderBrush = Theme.Brush(Theme.Hairline),
                BorderThickness = new Thickness(0, 0, 1, 0),
                Padding = new Thickness(28, 30, 24, 26),
            };
            var railStack = new StackPanel();
            var logoImg = Theme.Logo();
            if (logoImg != null)
            {
                var logo = new Image
                {
                    Source = logoImg,
                    Width = 58,
                    Height = 58,
                    HorizontalAlignment = HorizontalAlignment.Left,
                    Margin = new Thickness(0, 0, 0, 14),
                    Effect = new DropShadowEffect { Color = Theme.Accent, BlurRadius = 22, ShadowDepth = 0, Opacity = 0.45 },
                };
                railStack.Children.Add(logo);
            }
            railStack.Children.Add(Theme.Text("Amplify", 24, FontWeights.Bold, Theme.Ink, true));
            var ver = Theme.Text("v" + Product.DisplayVersion + " · Windows", 12.5, FontWeights.Normal, Theme.Faint);
            ver.Margin = new Thickness(0, 2, 0, 30);
            railStack.Children.Add(ver);

            for (int i = 0; i < stepNames.Length; i++)
            {
                var row = new StackPanel { Orientation = Orientation.Horizontal, Margin = new Thickness(0, 0, 0, 16) };
                var dot = new Ellipse { Width = 8, Height = 8, Margin = new Thickness(0, 0, 12, 0), VerticalAlignment = VerticalAlignment.Center, Fill = Theme.Brush(Theme.Faint) };
                var lbl = Theme.Text(stepNames[i], 14, FontWeights.Medium, Theme.Faint);
                row.Children.Add(dot);
                row.Children.Add(lbl);
                stepDots.Add(dot);
                stepLabels.Add(lbl);
                railStack.Children.Add(row);
            }
            rail.Child = railStack;
            layout.Children.Add(rail);

            // Right content area
            var right = new Grid { Margin = new Thickness(40, 24, 34, 28) };
            right.RowDefinitions.Add(new RowDefinition { Height = new GridLength(32) });
            right.RowDefinitions.Add(new RowDefinition { Height = new GridLength(1, GridUnitType.Star) });
            right.RowDefinitions.Add(new RowDefinition { Height = GridLength.Auto });

            // Window controls (Minimize + Close) with dedicated hitboxes that block DragMove bubbling.
            var winControls = new StackPanel
            {
                Orientation = Orientation.Horizontal,
                HorizontalAlignment = HorizontalAlignment.Right,
                VerticalAlignment = VerticalAlignment.Top,
                Margin = new Thickness(0, -6, -8, 0),
            };
            Func<string, bool, Border> makeWinBtn = delegate(string glyph, bool isClose)
            {
                var bg = new SolidColorBrush(Colors.Transparent);
                var fg = new SolidColorBrush(Theme.Faint);
                var lbl = new TextBlock
                {
                    Text = glyph,
                    FontSize = isClose ? 13 : 14,
                    Foreground = fg,
                    HorizontalAlignment = HorizontalAlignment.Center,
                    VerticalAlignment = VerticalAlignment.Center,
                    Margin = isClose ? new Thickness(0, -1, 0, 0) : new Thickness(0, -2, 0, 0),
                };
                var btn = new Border
                {
                    Width = 32,
                    Height = 32,
                    CornerRadius = new CornerRadius(8),
                    Background = bg,
                    Cursor = Cursors.Hand,
                    Margin = new Thickness(4, 0, 0, 0),
                    Child = lbl,
                };
                btn.MouseEnter += delegate
                {
                    Theme.AnimateColor(bg, isClose ? Color.FromArgb(0xCC, 0xE8, 0x11, 0x23) : Color.FromArgb(0x1E, 0xFF, 0xFF, 0xFF), 120);
                    Theme.AnimateColor(fg, Theme.Ink, 120);
                };
                btn.MouseLeave += delegate
                {
                    Theme.AnimateColor(bg, Colors.Transparent, 150);
                    Theme.AnimateColor(fg, Theme.Faint, 150);
                };
                btn.MouseLeftButtonDown += delegate(object s, MouseButtonEventArgs e)
                {
                    e.Handled = true;
                };
                btn.MouseLeftButtonUp += delegate(object s, MouseButtonEventArgs e)
                {
                    e.Handled = true;
                    if (isClose)
                    {
                        if (!working) Close();
                    }
                    else
                    {
                        WindowState = WindowState.Minimized;
                    }
                };
                return btn;
            };
            winControls.Children.Add(makeWinBtn("—", false));
            winControls.Children.Add(makeWinBtn("✕", true));
            Panel.SetZIndex(winControls, 10);
            right.Children.Add(winControls);

            host.VerticalAlignment = VerticalAlignment.Center;
            Grid.SetRow(host, 1);
            right.Children.Add(host);

            var nav = new StackPanel { Orientation = Orientation.Horizontal, HorizontalAlignment = HorizontalAlignment.Right };
            secondary = new PillButton("Back", false);
            secondary.Click += delegate { if (!working && step > 0) ShowStep(step - 1); };
            primary = new PillButton("Continue", true);
            primary.Click += OnPrimary;
            nav.Children.Add(secondary);
            nav.Children.Add(primary);
            Grid.SetRow(nav, 2);
            right.Children.Add(nav);

            Grid.SetColumn(right, 1);
            layout.Children.Add(right);
            root.Children.Add(layout);
            card.Child = root;
            Content = card;

            int start = (preview >= 0 && preview < stepNames.Length) ? preview : 0;
            ShowStep(start);
        }

        void OnPrimary()
        {
            if (working) return;
            if (uninstall)
            {
                if (step == 0) { ShowStep(1); RunUninstall(); }
                else Close();
                return;
            }
            if (step == 0) ShowStep(1);
            else if (step == 1)
            {
                if (pathBox != null && !string.IsNullOrWhiteSpace(pathBox.Text))
                    installDir = pathBox.Text.Trim();
                ShowStep(2);
                RunInstall();
            }
            else if (step == 2)
            {
                // Error state button returns to options.
                ShowStep(1);
            }
            else if (step == 3)
            {
                string exe = System.IO.Path.Combine(installDir, Product.ExeName);
                try { if (File.Exists(exe)) Process.Start(new ProcessStartInfo(exe) { WorkingDirectory = installDir }); } catch (Exception) { }
                Close();
            }
        }

        void ShowStep(int idx)
        {
            step = idx;
            for (int i = 0; i < stepNames.Length; i++)
            {
                bool active = i == idx;
                bool done = i < idx;
                stepDots[i].Fill = Theme.Brush(active ? Theme.Accent : (done ? Color.FromRgb(0x2F, 0x9E, 0xFF) : Theme.Faint));
                stepLabels[i].Foreground = Theme.Brush(active ? Theme.Ink : (done ? Theme.Dim : Theme.Faint));
                stepLabels[i].FontWeight = active ? FontWeights.SemiBold : FontWeights.Normal;
            }

            if (uninstall)
            {
                if (idx == 0) { host.Content = UninstallConfirmPage(); secondary.Label = "Cancel"; secondary.Visibility = Visibility.Visible; primary.Label = "Uninstall"; }
                else if (idx == 1) { host.Content = ProgressPage("Removing Amplify…"); secondary.Visibility = Visibility.Collapsed; }
                else { host.Content = DonePage("Amplify removed", "Thanks for listening. Your preferences were " + ((optRemoveData != null && optRemoveData.Checked) ? "also cleared." : "kept safely on this PC.")); secondary.Visibility = Visibility.Collapsed; primary.Label = "Close"; }
            }
            else
            {
                if (idx == 0) { host.Content = WelcomePage(); secondary.Visibility = Visibility.Collapsed; primary.Label = "Continue"; }
                else if (idx == 1) { host.Content = OptionsPage(); secondary.Label = "Back"; secondary.Visibility = Visibility.Visible; primary.Label = "Install"; }
                else if (idx == 2) { host.Content = ProgressPage("Installing Amplify…"); secondary.Visibility = Visibility.Collapsed; }
                else { host.Content = DonePage("You’re all set", "Amplify is ready with Nova Automix, original audio quality, and custom shortcuts."); secondary.Visibility = Visibility.Collapsed; primary.Label = "Launch Amplify"; }
            }
            primary.Enabled = !working;
            secondary.Enabled = !working;
        }

        StackPanel Heading(string title, string body)
        {
            var p = new StackPanel();
            p.Children.Add(Theme.Text(title, 28, FontWeights.Bold, Theme.Ink, true));
            if (body != null)
            {
                var sub = Theme.Text(body, 14, FontWeights.Normal, Theme.Dim);
                sub.Margin = new Thickness(0, 8, 0, 22);
                sub.LineHeight = 21;
                p.Children.Add(sub);
            }
            return p;
        }

        FrameworkElement WelcomePage()
        {
            var p = Heading("Welcome to Amplify", Product.Tagline + " Installs per user — no admin rights needed.");
            string existing = Installer.ExistingVersion();
            var features = new[]
            {
                new[] { "Nova Automix", "24 dB/oct filter sweeps, bass swap, vocal-safe & echo-out" },
                new[] { "Pure Audio Quality", "Zero spatial processing — plays the original lossless mix" },
                new[] { "Customizable Shortcuts", "Sonara-inspired hotkeys you can rebind in Settings" },
                new[] { "Installed Copy", existing != null ? ("v" + existing + " (will update)") : "Clean installation" },
            };
            var table = new Grid { Margin = new Thickness(0, 0, 0, 14) };
            table.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(166) });
            table.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(1, GridUnitType.Star) });
            for (int r = 0; r < features.Length; r++)
            {
                table.RowDefinitions.Add(new RowDefinition { Height = new GridLength(32) });
                var k = Theme.Text(features[r][0], 13.5, FontWeights.SemiBold, Theme.Ink);
                var v = Theme.Text(features[r][1], 13, FontWeights.Normal, Theme.Dim);
                k.VerticalAlignment = VerticalAlignment.Center;
                v.VerticalAlignment = VerticalAlignment.Center;
                Grid.SetRow(k, r); Grid.SetRow(v, r); Grid.SetColumn(v, 1);
                table.Children.Add(k); table.Children.Add(v);
            }
            p.Children.Add(table);
            if (!Installer.HasPayload())
            {
                var warn = Theme.Text("Preview installer UI: bundle target\\release\\Amplify.exe via scripts\\package-windows.ps1 to enable full installation.", 12, FontWeights.Normal, Theme.Accent);
                warn.Margin = new Thickness(0, 10, 0, 0);
                p.Children.Add(warn);
            }
            return p;
        }

        FrameworkElement OptionsPage()
        {
            var p = Heading("Where should Amplify live?", "Choose a folder and shortcuts for your Windows account.");
            var box = new Border
            {
                CornerRadius = new CornerRadius(12),
                Background = Theme.Brush(Color.FromArgb(0x14, 0xFF, 0xFF, 0xFF)),
                BorderBrush = Theme.Brush(Theme.Hairline),
                BorderThickness = new Thickness(1),
                Height = 44,
                Margin = new Thickness(0, 0, 0, 22),
            };
            pathBox = new TextBox
            {
                Text = installDir,
                Background = Brushes.Transparent,
                BorderThickness = new Thickness(0),
                Foreground = Theme.Brush(Theme.Ink),
                CaretBrush = Theme.Brush(Theme.Accent),
                FontFamily = Theme.BodyFont,
                FontSize = 13.5,
                VerticalContentAlignment = VerticalAlignment.Center,
                Padding = new Thickness(14, 0, 14, 0),
            };
            box.Child = pathBox;
            p.Children.Add(box);

            optStartMenu = new CheckRow("Start menu shortcut", "Quickly launch Amplify from Windows Search.", true);
            optDesktop = new CheckRow("Desktop shortcut", "Place an Amplify icon on your desktop.", true);
            p.Children.Add(optStartMenu);
            p.Children.Add(optDesktop);
            return p;
        }

        FrameworkElement UninstallConfirmPage()
        {
            var p = Heading("Uninstall Amplify?", "This removes Amplify and its shortcuts from " + installDir + ".");
            optRemoveData = new CheckRow("Also delete local cache & settings", "Leave unchecked to keep your preferences and downloaded history.", false);
            p.Children.Add(optRemoveData);
            return p;
        }

        FrameworkElement ProgressPage(string headline)
        {
            var p = new StackPanel();
            progressHead = Theme.Text(headline, 24, FontWeights.Bold, Theme.Ink, true);
            p.Children.Add(progressHead);
            progressSub = Theme.Text("Starting…", 13.5, FontWeights.Normal, Theme.Dim);
            progressSub.Margin = new Thickness(0, 8, 0, 26);
            p.Children.Add(progressSub);

            var track = new Grid { Height = 6 };
            track.Children.Add(new Border { CornerRadius = new CornerRadius(3), Background = Theme.Brush(Color.FromArgb(0x20, 0xFF, 0xFF, 0xFF)) });
            progressFill = new Rectangle
            {
                Height = 6,
                Width = 10,
                RadiusX = 3,
                RadiusY = 3,
                HorizontalAlignment = HorizontalAlignment.Left,
                Fill = new LinearGradientBrush(Theme.Accent, Theme.AccentDeep, 0),
            };
            track.Children.Add(progressFill);
            p.Children.Add(track);
            return p;
        }

        FrameworkElement DonePage(string title, string body)
        {
            return Heading(title, body);
        }

        void UpdateProgress(double frac, string head, string detail)
        {
            Dispatcher.BeginInvoke(new Action(delegate
            {
                if (progressHead != null) progressHead.Text = head;
                if (progressSub != null) progressSub.Text = detail;
                if (progressFill != null) progressFill.Width = Math.Max(8, 480 * Math.Max(0, Math.Min(1, frac)));
            }));
        }

        void RunInstall()
        {
            working = true;
            primary.Enabled = false;
            var opts = new InstallOptions
            {
                Directory = installDir,
                DesktopShortcut = optDesktop != null && optDesktop.Checked,
                StartMenuShortcut = optStartMenu != null && optStartMenu.Checked,
            };
            Task.Run(delegate
            {
                try
                {
                    Installer.Install(opts, UpdateProgress);
                    Dispatcher.BeginInvoke(new Action(delegate { working = false; ShowStep(3); }));
                }
                catch (Exception ex)
                {
                    Dispatcher.BeginInvoke(new Action(delegate
                    {
                        working = false;
                        if (progressHead != null) progressHead.Text = "Couldn’t complete install";
                        if (progressSub != null) { progressSub.Foreground = Theme.Brush(Theme.Danger); progressSub.Text = ex.Message; }
                        primary.Enabled = true;
                        primary.Label = "Back";
                        secondary.Visibility = Visibility.Collapsed;
                        secondary.Enabled = false;
                    }));
                }
            });
        }

        void RunUninstall()
        {
            working = true;
            primary.Enabled = false;
            bool wipe = optRemoveData != null && optRemoveData.Checked;
            Task.Run(delegate
            {
                Installer.Uninstall(installDir, wipe, UpdateProgress);
                Dispatcher.BeginInvoke(new Action(delegate { working = false; ShowStep(2); }));
            });
        }
    }
}

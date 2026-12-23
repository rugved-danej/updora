using System.IO;
using System.Linq;
using System.Windows;
using System.Windows.Media;
using System.Windows.Threading;
using Updora;
using Updora.Desktop;

internal static class Program
{
    [STAThread]
    private static int Main(string[] args)
    {
        var current = "1.0.0";
        var candidate = "1.2.0";
        var hasUpdate = SemVer.IsNewer(candidate, current);
        var theme = DesktopThemeTokens.For(DesktopThemeMode.Dark);

        var notes = """
### Features
- Unified desktop UI matching macOS and Linux
- Animated wavy circular progress ring and floating dock
### Security
- Verified SHA-256 downloads
""";

        var release = new ReleaseAsset(
            Version: candidate,
            Tag: $"v{candidate}",
            Name: $"MyApp-{candidate}-setup.exe",
            DownloadUrl: $"https://example.com/MyApp-{candidate}-setup.exe",
            PageUrl: "https://github.com/rugved-danej/updora/releases",
            SizeBytes: 18_500_000,
            Sha256: null,
            Notes: notes,
            IsPrerelease: false,
            PublishedAt: "2026-12-23T08:00:00Z"
        );

        var entry = UpdoraClient.FromReleaseNotes(release);
        var extDir = Path.Combine(Path.GetTempPath(), "updora-windows-example-ext");
        var host = new UpdoraExtensionHost(extDir);
        host.Reload(new UpdoraExtensionContext(current, extDir));

        if (args.Any(a => string.Equals(a, "--cli", StringComparison.OrdinalIgnoreCase)))
        {
            Console.WriteLine($"Updora Windows Example | Update: {hasUpdate} | Sections: {entry.Sections.Count} | Theme bg: {theme.BackgroundHex} | Extensions: {host.Extensions.Count}");
            return 0;
        }

        var app = new Application();
        var window = new UpdoraDesktopWindow(
            appName: "Updora Windows Sample",
            currentVersion: current,
            release: release,
            entries: new[] { entry },
            themeMode: DesktopThemeMode.Dark
        );

        DispatcherTimer? timer = null;
        Window? dockWindow = null;
        int percent = 0;

        void CloseDock()
        {
            if (dockWindow is not null)
            {
                dockWindow.Close();
                dockWindow = null;
            }
        }

        UpdoraDesktopDock BuildDock() => new(
            version: release.Version,
            percent: percent,
            onReopen: () =>
            {
                CloseDock();
                window.Show();
                window.Activate();
            },
            onCancel: () =>
            {
                timer?.Stop();
                CloseDock();
                window.Close();
            },
            themeMode: DesktopThemeMode.Dark
        );

        void ShowDock()
        {
            if (dockWindow is not null)
            {
                dockWindow.Content = BuildDock();
                return;
            }
            dockWindow = new Window
            {
                Title = "Updora Download",
                Width = 260,
                Height = 56,
                WindowStyle = WindowStyle.None,
                AllowsTransparency = true,
                Background = Brushes.Transparent,
                Topmost = true,
                WindowStartupLocation = WindowStartupLocation.Manual,
                Left = SystemParameters.WorkArea.Right - 280,
                Top = SystemParameters.WorkArea.Bottom - 76,
                Content = BuildDock()
            };
            dockWindow.Show();
        }

        window.DownloadRequested += () =>
        {
            percent = 0;
            window.ShowWavyDownloadProgress(0, release.SizeBytes);
            timer?.Stop();
            timer = new DispatcherTimer { Interval = TimeSpan.FromMilliseconds(120) };
            timer.Tick += (_, _) =>
            {
                percent = Math.Min(100, percent + 4);
                var downloaded = release.SizeBytes * percent / 100;
                window.ShowWavyDownloadProgress(downloaded, release.SizeBytes);
                if (dockWindow is not null)
                {
                    ShowDock();
                }
                if (percent >= 100)
                {
                    timer.Stop();
                    CloseDock();
                    window.Show();
                    MessageBox.Show(
                        window,
                        $"Simulated download of v{release.Version} completed!",
                        "Updora Windows Sample",
                        MessageBoxButton.OK,
                        MessageBoxImage.Information
                    );
                }
            };
            timer.Start();
        };

        window.CancelRequested += () =>
        {
            timer?.Stop();
            CloseDock();
            window.Close();
        };

        window.MinimizeToDockRequested += ShowDock;
        window.Closed += (_, _) =>
        {
            timer?.Stop();
            CloseDock();
        };

        return app.Run(window);
    }
}

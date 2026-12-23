using System.Windows;
using System.Windows.Controls;
using System.Windows.Media;
using System.Windows.Shapes;
using Path = System.Windows.Shapes.Path;

namespace Updora.Desktop;

/// <summary>
/// Unified Desktop Update Window for Windows (WPF) sharing the exact layout,
/// Obsidian/Light tokens, wavy circular progress ring, interactive filter pills,
/// relative dates, top toast, and floating dock with macOS & Linux.
/// </summary>
public sealed class UpdoraDesktopWindow : Window
{
    private readonly string _appName;
    private readonly string _currentVersion;
    private readonly ReleaseAsset? _release;
    private readonly IReadOnlyList<ChangelogEntry> _entries;
    private readonly DesktopThemeTokens _tokens;
    private readonly StackPanel _bodyPanel = new();
    private readonly WrapPanel _pillRow = new();
    private readonly Button _ctaButton = new();
    private SectionKind? _selectedFilter;

    public event Action? DownloadRequested;
    public event Action? CancelRequested;
    public event Action? MinimizeToDockRequested;

    public UpdoraDesktopWindow(
        string appName,
        string currentVersion,
        ReleaseAsset? release,
        IReadOnlyList<ChangelogEntry> entries,
        DesktopThemeMode themeMode = DesktopThemeMode.Dark)
    {
        _appName = appName;
        _currentVersion = currentVersion;
        _release = release;
        _entries = entries;
        _tokens = DesktopThemeTokens.For(themeMode);

        Title = release is not null ? $"Update available · v{release.Version}" : "Updora";
        Width = 520;
        Height = 660;
        WindowStartupLocation = WindowStartupLocation.CenterScreen;
        Background = BrushFromHex(_tokens.BackgroundHex);

        BuildLayout();
    }

    private static SolidColorBrush BrushFromHex(string hex) =>
        (SolidColorBrush)new BrushConverter().ConvertFromString(hex)!;

    private void BuildLayout()
    {
        var root = new Grid();
        root.RowDefinitions.Add(new RowDefinition { Height = GridLength.Auto });
        root.RowDefinitions.Add(new RowDefinition { Height = new GridLength(1, GridUnitType.Star) });
        root.RowDefinitions.Add(new RowDefinition { Height = GridLength.Auto });

        // Header
        var header = new DockPanel { Margin = new Thickness(20, 16, 20, 14) };
        var titleBlock = new StackPanel();
        titleBlock.Children.Add(new TextBlock
        {
            Text = _release is not null ? "Update available" : "Changelog",
            FontSize = 20,
            FontWeight = FontWeights.Bold,
            Foreground = BrushFromHex(_tokens.OnBackgroundHex)
        });
        titleBlock.Children.Add(new TextBlock
        {
            Text = $"{_appName} · v{_release?.Version ?? _currentVersion}",
            FontSize = 13,
            Foreground = BrushFromHex(_tokens.OnSurfaceVariantHex)
        });
        DockPanel.SetDock(titleBlock, Dock.Left);
        header.Children.Add(titleBlock);

        var minBtn = new Button
        {
            Content = "⌄",
            Width = 32,
            Height = 32,
            Background = Brushes.Transparent,
            BorderThickness = new Thickness(0),
            Foreground = BrushFromHex(_tokens.OnSurfaceVariantHex)
        };
        minBtn.Click += (_, _) => { Hide(); MinimizeToDockRequested?.Invoke(); };
        DockPanel.SetDock(minBtn, Dock.Right);

        var closeBtn = new Button
        {
            Content = "✕",
            Width = 32,
            Height = 32,
            Background = Brushes.Transparent,
            BorderThickness = new Thickness(0),
            Foreground = BrushFromHex(_tokens.OnSurfaceVariantHex)
        };
        closeBtn.Click += (_, _) => Close();
        DockPanel.SetDock(closeBtn, Dock.Right);
        header.Children.Add(closeBtn);
        header.Children.Add(minBtn);
        Grid.SetRow(header, 0);
        root.Children.Add(header);

        // Scrollable Body
        var scroll = new ScrollViewer { VerticalScrollBarVisibility = ScrollBarVisibility.Auto };
        _bodyPanel.Margin = new Thickness(20, 8, 20, 8);
        scroll.Content = _bodyPanel;
        Grid.SetRow(scroll, 1);
        root.Children.Add(scroll);
        RenderChangelog();

        // Footer CTA
        var footer = new StackPanel { Margin = new Thickness(20, 12, 20, 16), Orientation = Orientation.Horizontal };
        _ctaButton.Height = 42;
        _ctaButton.MinWidth = 220;
        _ctaButton.Background = BrushFromHex(_tokens.AccentHex);
        _ctaButton.Foreground = BrushFromHex(_tokens.OnAccentHex);
        _ctaButton.FontWeight = FontWeights.SemiBold;
        _ctaButton.Content = _release is { SizeBytes: > 0 }
            ? $"Download · {UpdoraChangelogHelper.FormatBytes(_release.SizeBytes)}"
            : "Download";
        _ctaButton.Click += (_, _) => DownloadRequested?.Invoke();
        footer.Children.Add(_ctaButton);
        Grid.SetRow(footer, 2);
        root.Children.Add(footer);

        Content = root;
    }

    public void ShowWavyDownloadProgress(long downloadedBytes, long totalBytes)
    {
        _bodyPanel.Children.Clear();
        double progress = totalBytes > 0 ? Math.Clamp((double)downloadedBytes / totalBytes, 0, 1) : 0;
        var canvas = new Canvas { Width = 180, Height = 180, Margin = new Thickness(0, 80, 0, 12) };
        var track = new Ellipse
        {
            Width = 160,
            Height = 160,
            Stroke = BrushFromHex(_tokens.TrackHex),
            StrokeThickness = 9
        };
        Canvas.SetLeft(track, 10);
        Canvas.SetTop(track, 10);
        canvas.Children.Add(track);
        canvas.Children.Add(BuildWavyArcPath(progress, 90, 90, 80));

        var pct = new TextBlock
        {
            Text = totalBytes > 0 ? $"{(int)(progress * 100)}%" : UpdoraChangelogHelper.FormatBytes(downloadedBytes),
            FontSize = 26,
            FontWeight = FontWeights.Bold,
            Foreground = BrushFromHex(_tokens.OnBackgroundHex),
            TextAlignment = TextAlignment.Center,
            Width = 180
        };
        Canvas.SetTop(pct, 74);
        canvas.Children.Add(pct);
        _bodyPanel.Children.Add(canvas);

        var actions = new StackPanel { Orientation = Orientation.Horizontal, HorizontalAlignment = HorizontalAlignment.Center };
        var minBtn = new Button { Content = "Minimize", Margin = new Thickness(6), Padding = new Thickness(16, 8, 16, 8) };
        minBtn.Click += (_, _) => MinimizeToDockRequested?.Invoke();
        var cancelBtn = new Button { Content = "Cancel", Margin = new Thickness(6), Padding = new Thickness(16, 8, 16, 8) };
        cancelBtn.Click += (_, _) => CancelRequested?.Invoke();
        actions.Children.Add(minBtn);
        actions.Children.Add(cancelBtn);
        _bodyPanel.Children.Add(actions);
    }

    private Path BuildWavyArcPath(double progress, double cx, double cy, double baseRadius)
    {
        var geom = new PathGeometry();
        if (progress <= 0.002) return new Path { Data = geom };
        var fig = new PathFigure();
        int steps = Math.Max(36, (int)(220 * progress));
        double start = -Math.PI / 2;
        double end = start + Math.PI * 2 * progress;
        for (int i = 0; i <= steps; i++)
        {
            double t = (double)i / steps;
            double a = start + (end - start) * t;
            double r = baseRadius + Math.Sin(a * 14) * 3.0 * Math.Min(1.0, Math.Sin(t * Math.PI) * 3.0);
            var pt = new Point(cx + Math.Cos(a) * r, cy + Math.Sin(a) * r);
            if (i == 0) fig.StartPoint = pt;
            else fig.Segments.Add(new LineSegment(pt, true));
        }
        geom.Figures.Add(fig);
        return new Path
        {
            Data = geom,
            Stroke = BrushFromHex(_tokens.AccentHex),
            StrokeThickness = 9,
            StrokeStartLineCap = PenLineCap.Round,
            StrokeEndLineCap = PenLineCap.Round
        };
    }

    private void RenderChangelog()
    {
        _bodyPanel.Children.Clear();
        if (_release is not null && _entries.Count > 0)
        {
            _pillRow.Children.Clear();
            var counts = new Dictionary<SectionKind, int>();
            foreach (var sec in _entries.SelectMany(e => e.Sections))
            {
                var k = UpdoraChangelogHelper.ClassifySection(sec.Category);
                counts[k] = counts.GetValueOrDefault(k) + sec.Items.Count;
            }
            foreach (var kind in new[] { SectionKind.Features, SectionKind.Fixes, SectionKind.Security, SectionKind.Breaking, SectionKind.Performance, SectionKind.Improvements })
            {
                if (!counts.TryGetValue(kind, out var cnt) || cnt <= 0) continue;
                var btn = new Button
                {
                    Content = $"{cnt} {UpdoraChangelogHelper.PluralLabel(kind, cnt)}",
                    Margin = new Thickness(4),
                    Padding = new Thickness(10, 4, 10, 4),
                    Background = BrushFromHex(_tokens.SurfaceElevatedHex),
                    Foreground = BrushFromHex(_selectedFilter == kind ? _tokens.AccentHex : _tokens.OnSurfaceVariantHex)
                };
                btn.Click += (_, _) =>
                {
                    _selectedFilter = _selectedFilter == kind ? null : kind;
                    RenderChangelog();
                };
                _pillRow.Children.Add(btn);
            }
            if (_selectedFilter is not null)
            {
                var clr = new Button { Content = "Clear", Margin = new Thickness(4), Padding = new Thickness(10, 4, 10, 4) };
                clr.Click += (_, _) => { _selectedFilter = null; RenderChangelog(); };
                _pillRow.Children.Add(clr);
            }
            _bodyPanel.Children.Add(_pillRow);
        }

        foreach (var entry in _entries)
        {
            var secs = _selectedFilter is null
                ? entry.Sections
                : entry.Sections.Where(s => UpdoraChangelogHelper.ClassifySection(s.Category) == _selectedFilter).ToList();
            if (secs.Count == 0) continue;

            var card = new Border
            {
                Background = BrushFromHex(_tokens.SurfaceHex),
                BorderBrush = BrushFromHex(_tokens.OutlineHex),
                BorderThickness = new Thickness(1),
                CornerRadius = new CornerRadius(14),
                Padding = new Thickness(14),
                Margin = new Thickness(0, 8, 0, 0)
            };
            var stack = new StackPanel();
            stack.Children.Add(new TextBlock
            {
                Text = $"v{entry.Version}  {UpdoraChangelogHelper.FormatReleaseDate(entry.Date)}",
                FontWeight = FontWeights.Bold,
                Foreground = BrushFromHex(_tokens.OnBackgroundHex)
            });
            foreach (var sec in secs)
            {
                stack.Children.Add(new TextBlock
                {
                    Text = sec.Category,
                    FontSize = 11,
                    FontWeight = FontWeights.Bold,
                    Foreground = BrushFromHex(_tokens.OnSurfaceVariantHex),
                    Margin = new Thickness(0, 8, 0, 2)
                });
                foreach (var item in sec.Items)
                {
                    stack.Children.Add(new TextBlock
                    {
                        Text = $"• {item}",
                        TextWrapping = TextWrapping.Wrap,
                        Foreground = BrushFromHex(_tokens.OnBackgroundHex)
                    });
                }
            }
            card.Child = stack;
            _bodyPanel.Children.Add(card);
        }
    }
}

/// <summary>Floating pill dock shown when the desktop update window is minimized during an active update.</summary>
public sealed class UpdoraDesktopDock : Border
{
    public UpdoraDesktopDock(
        string version,
        int percent,
        Action onReopen,
        Action? onCancel = null,
        DesktopThemeMode themeMode = DesktopThemeMode.Dark)
    {
        var t = DesktopThemeTokens.For(themeMode);
        Background = (SolidColorBrush)new BrushConverter().ConvertFromString(t.SurfaceElevatedHex)!;
        BorderBrush = (SolidColorBrush)new BrushConverter().ConvertFromString(t.OutlineHex)!;
        BorderThickness = new Thickness(1);
        CornerRadius = new CornerRadius(999);
        Padding = new Thickness(14, 8, 10, 8);

        var row = new StackPanel { Orientation = Orientation.Horizontal };
        var openBtn = new Button
        {
            Content = $"Downloading v{version} · {percent}%",
            Background = Brushes.Transparent,
            BorderThickness = new Thickness(0),
            Foreground = (SolidColorBrush)new BrushConverter().ConvertFromString(t.OnBackgroundHex)!,
            FontWeight = FontWeights.SemiBold
        };
        openBtn.Click += (_, _) => onReopen();
        row.Children.Add(openBtn);

        if (onCancel is not null)
        {
            var cancelBtn = new Button
            {
                Content = "✕",
                Margin = new Thickness(8, 0, 0, 0),
                Background = Brushes.Transparent,
                BorderThickness = new Thickness(0),
                Foreground = (SolidColorBrush)new BrushConverter().ConvertFromString(t.OnSurfaceVariantHex)!
            };
            cancelBtn.Click += (_, _) => onCancel();
            row.Children.Add(cancelBtn);
        }
        Child = row;
    }
}

/// <summary>Top in-app desktop notification bar matching macOS &amp; Linux.</summary>
public sealed class UpdoraDesktopToast : Border
{
    public UpdoraDesktopToast(
        string version,
        Action onClick,
        Action onDismiss,
        DesktopThemeMode themeMode = DesktopThemeMode.Dark)
    {
        var t = DesktopThemeTokens.For(themeMode);
        Background = (SolidColorBrush)new BrushConverter().ConvertFromString(t.SurfaceElevatedHex)!;
        BorderBrush = (SolidColorBrush)new BrushConverter().ConvertFromString(t.OutlineHex)!;
        BorderThickness = new Thickness(1);
        CornerRadius = new CornerRadius(16);
        Padding = new Thickness(14, 10, 10, 10);

        var row = new DockPanel();
        var openBtn = new Button
        {
            Content = $"Update available · v{version} · Click to update",
            Background = Brushes.Transparent,
            BorderThickness = new Thickness(0),
            Foreground = (SolidColorBrush)new BrushConverter().ConvertFromString(t.OnBackgroundHex)!,
            FontWeight = FontWeights.SemiBold
        };
        openBtn.Click += (_, _) => onClick();
        DockPanel.SetDock(openBtn, Dock.Left);

        var closeBtn = new Button
        {
            Content = "✕",
            Background = Brushes.Transparent,
            BorderThickness = new Thickness(0),
            Foreground = (SolidColorBrush)new BrushConverter().ConvertFromString(t.OnSurfaceVariantHex)!
        };
        closeBtn.Click += (_, _) => onDismiss();
        DockPanel.SetDock(closeBtn, Dock.Right);

        row.Children.Add(closeBtn);
        row.Children.Add(openBtn);
        Child = row;
    }
}

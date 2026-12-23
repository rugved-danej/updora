using System.Windows;
using System.Windows.Controls;
using System.Windows.Media;
using System.Windows.Shapes;
using Path = System.Windows.Shapes.Path;

namespace Updora.Desktop;

/// <summary>
/// Unified, fully responsive Desktop Update Window for Windows (WPF) matching the exact
/// mobile Updora UI: Obsidian/Light tokens, circular header icon badge, version-transition
/// summary card, tone-colored interactive filter pills + Clear chip, vertical timeline rail
/// with halo/node dots, section icon cards with count badges and hairline dividers,
/// responsive wavy circular progress ring, installing/completed/failed views, top toast,
/// and floating dock pill. Adapts smoothly from 320x420 panes up to 4K/ultrawide displays.
/// </summary>
public sealed class UpdoraDesktopWindow : Window
{
    private const double MaxContentWidth = 720;
    private readonly string _appName;
    private readonly string _currentVersion;
    private readonly ReleaseAsset? _release;
    private readonly IReadOnlyList<ChangelogEntry> _entries;
    private DesktopThemeMode _themeMode;
    private DesktopThemeTokens _tokens;
    private readonly Grid _root = new();
    private readonly Grid _centerHost = new();
    private readonly Grid _headerRow = new();
    private readonly StackPanel _bodyPanel = new();
    private readonly StackPanel _footerPanel = new();
    private readonly ScrollViewer _scroll = new() { VerticalScrollBarVisibility = ScrollBarVisibility.Auto, HorizontalScrollBarVisibility = ScrollBarVisibility.Disabled };
    private readonly Border _toastHost = new();
    private SectionKind? _selectedFilter;
    private UpdateStage _stage = UpdateStage.Available;
    private long _downloadedBytes;
    private long _totalBytes;
    private string? _errorMessage;
    private bool _showToast;
    private Canvas? _ringCanvas;
    private TextBlock? _pctText;
    private TextBlock? _bytesText;

    public event Action? DownloadRequested;
    public event Action? InstallRequested;
    public event Action? RetryRequested;
    public event Action? CancelRequested;
    public event Action? MinimizeToDockRequested;
    public event Action<DesktopThemeMode>? ThemeChanged;

    public DesktopThemeMode ThemeMode => _themeMode;

    public UpdoraDesktopWindow(
        string appName,
        string currentVersion,
        ReleaseAsset? release,
        IReadOnlyList<ChangelogEntry> entries,
        DesktopThemeMode themeMode = DesktopThemeMode.Dark,
        bool showToast = false)
    {
        _appName = appName;
        _currentVersion = currentVersion;
        _release = release;
        _entries = entries;
        _themeMode = themeMode;
        _tokens = DesktopThemeTokens.For(themeMode);
        _stage = release is not null ? UpdateStage.Available : UpdateStage.Idle;
        _showToast = showToast && release is not null;

        Title = release is not null ? $"Update available · v{release.Version}" : appName;

        // Clamp window dimensions cleanly to the monitor's usable work area (DPI-aware).
        var work = SystemParameters.WorkArea;
        MinWidth = Math.Min(320, work.Width * 0.9);
        MinHeight = Math.Min(420, work.Height * 0.9);
        Width = Math.Min(520, work.Width * 0.9);
        Height = Math.Min(680, work.Height * 0.9);
        WindowStartupLocation = WindowStartupLocation.CenterScreen;
        ResizeMode = ResizeMode.CanResize;
        Background = BrushFromHex(_tokens.BackgroundHex);

        SizeChanged += (_, _) => ApplyResponsiveLayout();
        BuildShell();
        RenderAll();
    }

    public void SetTheme(DesktopThemeMode mode)
    {
        _themeMode = mode;
        _tokens = DesktopThemeTokens.For(mode);
        Background = BrushFromHex(_tokens.BackgroundHex);
        ThemeChanged?.Invoke(mode);
        RenderAll();
    }

    public void ToggleTheme() => SetTheme(_themeMode == DesktopThemeMode.Dark ? DesktopThemeMode.Light : DesktopThemeMode.Dark);

    public void DismissToast()
    {
        _showToast = false;
        RenderAll();
    }

    public void ShowChangelogStage()
    {
        _stage = _release is not null ? UpdateStage.Available : UpdateStage.Idle;
        _ringCanvas = null;
        RenderAll();
    }

    public void ShowWavyDownloadProgress(long downloadedBytes, long totalBytes)
    {
        _stage = UpdateStage.Downloading;
        _downloadedBytes = downloadedBytes;
        _totalBytes = totalBytes;
        _showToast = false;
        if (_ringCanvas is null || _pctText is null || _bytesText is null)
        {
            RenderAll();
            return;
        }
        UpdateWavyRingVisual();
    }

    public void ShowInstalling()
    {
        _stage = UpdateStage.Installing;
        _ringCanvas = null;
        _showToast = false;
        RenderAll();
    }

    public void ShowCompleted()
    {
        _stage = UpdateStage.Installed;
        _ringCanvas = null;
        _showToast = false;
        RenderAll();
    }

    public void ShowFailed(string message)
    {
        _stage = UpdateStage.Failed;
        _errorMessage = message;
        _ringCanvas = null;
        _showToast = false;
        RenderAll();
    }

    private void BuildShell()
    {
        _centerHost.HorizontalAlignment = HorizontalAlignment.Stretch;
        _centerHost.MaxWidth = MaxContentWidth;
        _centerHost.RowDefinitions.Add(new RowDefinition { Height = GridLength.Auto }); // Toast
        _centerHost.RowDefinitions.Add(new RowDefinition { Height = GridLength.Auto }); // Header
        _centerHost.RowDefinitions.Add(new RowDefinition { Height = new GridLength(1, GridUnitType.Star) }); // Body
        _centerHost.RowDefinitions.Add(new RowDefinition { Height = GridLength.Auto }); // Footer

        Grid.SetRow(_toastHost, 0);
        Grid.SetRow(_headerRow, 1);
        _scroll.Content = _bodyPanel;
        Grid.SetRow(_scroll, 2);
        Grid.SetRow(_footerPanel, 3);

        _centerHost.Children.Add(_toastHost);
        _centerHost.Children.Add(_headerRow);
        _centerHost.Children.Add(_scroll);
        _centerHost.Children.Add(_footerPanel);

        _root.Children.Clear();
        _root.Children.Add(_centerHost);
        Content = _root;
    }

    private void ApplyResponsiveLayout()
    {
        double w = ActualWidth > 0 ? ActualWidth : Width;
        double pad = w < 420 ? 14 : 20;
        _headerRow.Margin = new Thickness(pad, 14, pad, 12);
        _bodyPanel.Margin = new Thickness(pad, 4, pad, 12);
        _footerPanel.Margin = new Thickness(pad, 12, pad, 16);
        _toastHost.Margin = new Thickness(pad, 10, pad, 0);
        if (_stage == UpdateStage.Downloading && _ringCanvas is not null)
        {
            UpdateWavyRingVisual();
        }
    }

    private void RenderAll()
    {
        _root.Background = BrushFromHex(_tokens.BackgroundHex);
        RenderToast();
        RenderHeader();
        RenderBody();
        RenderFooter();
        ApplyResponsiveLayout();
    }

    private void RenderToast()
    {
        if (!_showToast || _release is null || _stage != UpdateStage.Available)
        {
            _toastHost.Visibility = Visibility.Collapsed;
            _toastHost.Child = null;
            return;
        }
        _toastHost.Visibility = Visibility.Visible;
        _toastHost.Child = new UpdoraDesktopToast(
            version: _release.Version,
            onClick: () => DownloadRequested?.Invoke(),
            onDismiss: DismissToast,
            themeMode: _themeMode
        );
    }

    private void RenderHeader()
    {
        _headerRow.Children.Clear();
        _headerRow.ColumnDefinitions.Clear();
        _headerRow.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
        _headerRow.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(1, GridUnitType.Star) });
        _headerRow.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
        _headerRow.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });

        // 48px circular icon badge matching mobile UpdateSheetContent
        var badge = new Border
        {
            Width = 48,
            Height = 48,
            CornerRadius = new CornerRadius(24),
            Background = BrushWithAlpha(_tokens.AccentHex, 0.14),
            Margin = new Thickness(0, 0, 14, 0),
            Child = new TextBlock
            {
                Text = "↓",
                FontSize = 20,
                FontWeight = FontWeights.Bold,
                Foreground = BrushFromHex(_tokens.AccentHex),
                HorizontalAlignment = HorizontalAlignment.Center,
                VerticalAlignment = VerticalAlignment.Center
            }
        };
        Grid.SetColumn(badge, 0);
        _headerRow.Children.Add(badge);

        var titleText = _stage switch
        {
            UpdateStage.Downloading => "Downloading update",
            UpdateStage.ReadyToInstall => "Ready to install",
            UpdateStage.Installing => "Installing update",
            UpdateStage.Failed => "Update failed",
            UpdateStage.Installed => "Update completed",
            _ => _release is not null ? "Update available" : "Changelog"
        };
        var versionText = _release?.Version ?? _currentVersion;
        var subtitleText = string.IsNullOrWhiteSpace(versionText) ? _appName : $"{_appName} · v{versionText.TrimStart('v')}";

        var titles = new StackPanel { VerticalAlignment = VerticalAlignment.Center };
        titles.Children.Add(new TextBlock
        {
            Text = titleText,
            FontSize = 20,
            FontWeight = FontWeights.Bold,
            Foreground = BrushFromHex(_tokens.OnBackgroundHex),
            TextTrimming = TextTrimming.CharacterEllipsis
        });
        titles.Children.Add(new TextBlock
        {
            Text = subtitleText,
            FontSize = 13,
            Foreground = BrushFromHex(_tokens.OnSurfaceVariantHex),
            TextTrimming = TextTrimming.CharacterEllipsis
        });
        Grid.SetColumn(titles, 1);
        _headerRow.Children.Add(titles);

        var themeBtn = CreateRoundedButton(
            content: _themeMode == DesktopThemeMode.Dark ? "☀" : "☾",
            bgHex: _tokens.SurfaceElevatedHex,
            fgHex: _tokens.OnSurfaceVariantHex,
            borderHex: _tokens.OutlineHex,
            cornerRadius: 17,
            height: 34,
            width: 34,
            fontSize: 13
        );
        themeBtn.Margin = new Thickness(8, 0, 4, 0);
        themeBtn.ToolTip = "Toggle Dark / Light theme";
        themeBtn.Click += (_, _) => ToggleTheme();
        Grid.SetColumn(themeBtn, 2);
        _headerRow.Children.Add(themeBtn);

        bool isActive = _stage is UpdateStage.Downloading or UpdateStage.Installing or UpdateStage.ReadyToInstall;
        var actionBtn = CreateRoundedButton(
            content: isActive ? "⌄" : "✕",
            bgHex: "transparent",
            fgHex: _tokens.OnSurfaceVariantHex,
            borderHex: null,
            cornerRadius: 17,
            height: 34,
            width: 34,
            fontSize: 15
        );
        actionBtn.Click += (_, _) =>
        {
            if (isActive) { Hide(); MinimizeToDockRequested?.Invoke(); }
            else Close();
        };
        Grid.SetColumn(actionBtn, 3);
        _headerRow.Children.Add(actionBtn);
    }

    private void RenderBody()
    {
        _bodyPanel.Children.Clear();
        _ringCanvas = null;
        _pctText = null;
        _bytesText = null;

        switch (_stage)
        {
            case UpdateStage.Downloading:
                BuildDownloadingBody();
                break;
            case UpdateStage.Installing:
                BuildCenteredState(
                    iconText: "↻",
                    bgHex: _tokens.AccentHex,
                    fgHex: _tokens.AccentHex,
                    title: "Installing update",
                    subtitle: "Preparing package..."
                );
                break;
            case UpdateStage.Installed:
                BuildCenteredState(
                    iconText: "✓",
                    bgHex: _tokens.SuccessHex,
                    fgHex: _tokens.SuccessHex,
                    title: "Update completed",
                    subtitle: _release is not null ? $"Now running v{_release.Version.TrimStart('v')}" : ""
                );
                break;
            case UpdateStage.Failed:
                _bodyPanel.Children.Add(new Border
                {
                    Background = BrushWithAlpha(_tokens.ErrorHex, 0.14),
                    BorderBrush = BrushWithAlpha(_tokens.ErrorHex, 0.45),
                    BorderThickness = new Thickness(1),
                    CornerRadius = new CornerRadius(16),
                    Padding = new Thickness(16),
                    Margin = new Thickness(0, 80, 0, 0),
                    Child = new TextBlock
                    {
                        Text = _errorMessage ?? "Update failed",
                        Foreground = BrushFromHex(_tokens.ErrorHex),
                        FontSize = 14,
                        TextWrapping = TextWrapping.Wrap
                    }
                });
                break;
            default:
                RenderChangelogTimeline();
                break;
        }
    }

    private void BuildCenteredState(string iconText, string bgHex, string fgHex, string title, string subtitle)
    {
        var stack = new StackPanel
        {
            HorizontalAlignment = HorizontalAlignment.Center,
            VerticalAlignment = VerticalAlignment.Center,
            Margin = new Thickness(0, 96, 0, 48)
        };
        stack.Children.Add(new Border
        {
            Width = 84,
            Height = 84,
            CornerRadius = new CornerRadius(42),
            Background = BrushWithAlpha(bgHex, 0.16),
            HorizontalAlignment = HorizontalAlignment.Center,
            Child = new TextBlock
            {
                Text = iconText,
                FontSize = 36,
                FontWeight = FontWeights.Bold,
                Foreground = BrushFromHex(fgHex),
                HorizontalAlignment = HorizontalAlignment.Center,
                VerticalAlignment = VerticalAlignment.Center
            }
        });
        stack.Children.Add(new TextBlock
        {
            Text = title,
            FontSize = 20,
            FontWeight = FontWeights.Bold,
            Foreground = BrushFromHex(_tokens.OnBackgroundHex),
            HorizontalAlignment = HorizontalAlignment.Center,
            Margin = new Thickness(0, 16, 0, 4)
        });
        if (!string.IsNullOrWhiteSpace(subtitle))
        {
            stack.Children.Add(new TextBlock
            {
                Text = subtitle,
                FontSize = 13,
                Foreground = BrushFromHex(_tokens.OnSurfaceVariantHex),
                HorizontalAlignment = HorizontalAlignment.Center
            });
        }
        _bodyPanel.Children.Add(stack);
    }

    private void BuildDownloadingBody()
    {
        var host = new StackPanel
        {
            HorizontalAlignment = HorizontalAlignment.Center,
            Margin = new Thickness(0, 64, 0, 24)
        };
        _ringCanvas = new Canvas { HorizontalAlignment = HorizontalAlignment.Center };
        _pctText = new TextBlock
        {
            FontWeight = FontWeights.Bold,
            Foreground = BrushFromHex(_tokens.OnBackgroundHex),
            TextAlignment = TextAlignment.Center
        };
        _bytesText = new TextBlock
        {
            FontSize = 12,
            Foreground = BrushFromHex(_tokens.OnSurfaceVariantHex),
            TextAlignment = TextAlignment.Center
        };
        host.Children.Add(_ringCanvas);
        _bodyPanel.Children.Add(host);
        UpdateWavyRingVisual();
    }

    private void UpdateWavyRingVisual()
    {
        if (_ringCanvas is null || _pctText is null || _bytesText is null) return;
        double w = ActualWidth > 0 ? ActualWidth : Width;
        double h = ActualHeight > 0 ? ActualHeight : Height;
        double size = Math.Clamp(Math.Min(w, h) * 0.42, 128, 220);
        double stroke = Math.Max(6, size * 0.048);
        double radius = (size - stroke * 2) / 2.0;
        double cx = size / 2.0;
        double cy = size / 2.0;
        double progress = _totalBytes > 0 ? Math.Clamp((double)_downloadedBytes / _totalBytes, 0, 1) : 0;

        _ringCanvas.Width = size;
        _ringCanvas.Height = size;
        _ringCanvas.Children.Clear();

        var track = new Ellipse
        {
            Width = radius * 2,
            Height = radius * 2,
            Stroke = BrushFromHex(_tokens.TrackHex),
            StrokeThickness = stroke
        };
        Canvas.SetLeft(track, cx - radius);
        Canvas.SetTop(track, cy - radius);
        _ringCanvas.Children.Add(track);
        _ringCanvas.Children.Add(BuildWavyArcPath(progress, cx, cy, radius, stroke));

        _pctText.Text = _totalBytes > 0 ? $"{(int)(progress * 100)}%" : UpdoraChangelogHelper.FormatBytes(_downloadedBytes);
        _pctText.FontSize = Math.Max(22, size * 0.17);
        _pctText.Width = size;
        Canvas.SetTop(_pctText, cy - _pctText.FontSize * 0.85);
        _ringCanvas.Children.Add(_pctText);

        _bytesText.Text = _totalBytes > 0
            ? $"{UpdoraChangelogHelper.FormatBytes(_downloadedBytes)} / {UpdoraChangelogHelper.FormatBytes(_totalBytes)}"
            : UpdoraChangelogHelper.FormatBytes(_downloadedBytes);
        _bytesText.Width = size;
        Canvas.SetTop(_bytesText, cy + _pctText.FontSize * 0.45);
        _ringCanvas.Children.Add(_bytesText);
    }

    private Path BuildWavyArcPath(double progress, double cx, double cy, double baseRadius, double stroke)
    {
        var geom = new PathGeometry();
        if (progress <= 0.002) return new Path { Data = geom };
        var fig = new PathFigure();
        int steps = Math.Max(36, (int)(220 * progress));
        double start = -Math.PI / 2;
        double end = start + Math.PI * 2 * progress;
        double amp = Math.Max(2.2, baseRadius * 0.036);
        for (int i = 0; i <= steps; i++)
        {
            double t = (double)i / steps;
            double a = start + (end - start) * t;
            double r = baseRadius + Math.Sin(a * 14) * amp * Math.Min(1.0, Math.Sin(t * Math.PI) * 3.0);
            var pt = new Point(cx + Math.Cos(a) * r, cy + Math.Sin(a) * r);
            if (i == 0) fig.StartPoint = pt;
            else fig.Segments.Add(new LineSegment(pt, true));
        }
        geom.Figures.Add(fig);
        return new Path
        {
            Data = geom,
            Stroke = BrushFromHex(_tokens.AccentHex),
            StrokeThickness = stroke,
            StrokeStartLineCap = PenLineCap.Round,
            StrokeEndLineCap = PenLineCap.Round
        };
    }

    private void RenderChangelogTimeline()
    {
        // Version-transition summary card matching mobile ChangelogUpdateSummary
        if (_release is not null && _entries.Count > 0)
        {
            var summary = new Border
            {
                Background = BrushFromHex(_tokens.SurfaceHex),
                BorderBrush = BrushFromHex(_tokens.OutlineHex),
                BorderThickness = new Thickness(1),
                CornerRadius = new CornerRadius(20),
                Padding = new Thickness(20),
                Margin = new Thickness(0, 0, 0, 18)
            };
            var stack = new StackPanel { HorizontalAlignment = HorizontalAlignment.Center };

            var versionRow = new StackPanel { Orientation = Orientation.Horizontal, HorizontalAlignment = HorizontalAlignment.Center };
            if (!string.IsNullOrWhiteSpace(_currentVersion))
            {
                versionRow.Children.Add(CreatePillBadge($"v{_currentVersion.TrimStart('v')}", _tokens.SurfaceElevatedHex, _tokens.OnSurfaceVariantHex));
                versionRow.Children.Add(new TextBlock
                {
                    Text = "→",
                    FontWeight = FontWeights.Bold,
                    Foreground = BrushFromHex(_tokens.OnSurfaceVariantHex),
                    VerticalAlignment = VerticalAlignment.Center,
                    Margin = new Thickness(10, 0, 10, 0)
                });
            }
            versionRow.Children.Add(CreatePillBadge($"v{_release.Version.TrimStart('v')}", _tokens.AccentHex, _tokens.AccentHex, alphaBg: 0.14));
            stack.Children.Add(versionRow);

            stack.Children.Add(new TextBlock
            {
                Text = _entries.Count == 1 ? "1 new release" : $"{_entries.Count} new releases",
                FontSize = 16,
                FontWeight = FontWeights.Bold,
                Foreground = BrushFromHex(_tokens.OnBackgroundHex),
                HorizontalAlignment = HorizontalAlignment.Center,
                Margin = new Thickness(0, 12, 0, 12)
            });

            var pillRow = new WrapPanel { HorizontalAlignment = HorizontalAlignment.Center };
            var counts = new Dictionary<SectionKind, int>();
            foreach (var sec in _entries.SelectMany(e => e.Sections))
            {
                var k = UpdoraChangelogHelper.ClassifySection(sec.Category);
                counts[k] = counts.GetValueOrDefault(k) + sec.Items.Count;
            }
            foreach (var kind in new[] { SectionKind.Features, SectionKind.Fixes, SectionKind.Security, SectionKind.Breaking, SectionKind.Performance, SectionKind.Improvements })
            {
                if (!counts.TryGetValue(kind, out var cnt) || cnt <= 0) continue;
                var toneHex = ToneColorHex(kind);
                bool selected = _selectedFilter == kind;
                bool dimmed = _selectedFilter is not null && !selected;
                var btn = CreateRoundedButton(
                    content: $"{KindGlyph(kind)}  {cnt} {UpdoraChangelogHelper.PluralLabel(kind, cnt)}",
                    bgHex: ColorWithAlphaHex(toneHex, 0.16),
                    fgHex: toneHex,
                    borderHex: selected ? toneHex : null,
                    cornerRadius: 999,
                    height: 30,
                    padding: new Thickness(12, 0, 12, 0),
                    fontSize: 12
                );
                btn.Opacity = dimmed ? 0.45 : 1.0;
                btn.Margin = new Thickness(4);
                btn.Click += (_, _) =>
                {
                    _selectedFilter = _selectedFilter == kind ? null : kind;
                    RenderAll();
                };
                pillRow.Children.Add(btn);
            }
            if (_selectedFilter is not null)
            {
                var clearBtn = CreateRoundedButton(
                    content: "✕  Clear",
                    bgHex: _tokens.SurfaceElevatedHex,
                    fgHex: _tokens.OnSurfaceVariantHex,
                    borderHex: _tokens.OutlineHex,
                    cornerRadius: 999,
                    height: 30,
                    padding: new Thickness(12, 0, 12, 0),
                    fontSize: 12
                );
                clearBtn.Margin = new Thickness(4);
                clearBtn.Click += (_, _) => { _selectedFilter = null; RenderAll(); };
                pillRow.Children.Add(clearBtn);
            }
            stack.Children.Add(pillRow);
            summary.Child = stack;
            _bodyPanel.Children.Add(summary);
        }

        // Vertical timeline rail + halo/node dots + section icon cards
        var filtered = _entries
            .Select(e => new
            {
                Entry = e,
                Sections = _selectedFilter is null
                    ? e.Sections
                    : e.Sections.Where(s => UpdoraChangelogHelper.ClassifySection(s.Category) == _selectedFilter).ToList()
            })
            .Where(x => x.Sections.Count > 0)
            .ToList();

        for (int idx = 0; idx < filtered.Count; idx++)
        {
            var entry = filtered[idx].Entry;
            var secs = filtered[idx].Sections;
            bool isFirst = idx == 0;
            bool isLast = idx == filtered.Count - 1;

            var row = new Grid();
            row.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(24) });
            row.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(1, GridUnitType.Star) });

            // Left timeline rail
            var rail = new Grid { Margin = new Thickness(0, 0, 12, 0) };
            var line = new Rectangle
            {
                Width = 2,
                Fill = BrushFromHex(_tokens.OutlineHex),
                HorizontalAlignment = HorizontalAlignment.Center,
                VerticalAlignment = VerticalAlignment.Stretch,
                Margin = new Thickness(0, isFirst ? 12 : 0, 0, isLast ? 12 : 0)
            };
            if (!isLast || !isFirst) rail.Children.Add(line);
            var halo = new Border
            {
                Width = 20,
                Height = 20,
                CornerRadius = new CornerRadius(10),
                Background = BrushWithAlpha(_tokens.AccentHex, 0.16),
                HorizontalAlignment = HorizontalAlignment.Center,
                VerticalAlignment = VerticalAlignment.Top,
                Margin = new Thickness(0, 4, 0, 0),
                Child = new Ellipse
                {
                    Width = 10,
                    Height = 10,
                    Fill = BrushFromHex(_tokens.AccentHex),
                    HorizontalAlignment = HorizontalAlignment.Center,
                    VerticalAlignment = VerticalAlignment.Center
                }
            };
            rail.Children.Add(halo);
            Grid.SetColumn(rail, 0);
            row.Children.Add(rail);

            // Right release column
            var right = new StackPanel { Margin = new Thickness(0, 0, 0, isLast ? 0 : 18) };
            var titleRow = new WrapPanel();
            titleRow.Children.Add(new TextBlock
            {
                Text = $"v{entry.Version.TrimStart('v')}",
                FontSize = 17,
                FontWeight = FontWeights.Bold,
                Foreground = BrushFromHex(_tokens.OnBackgroundHex),
                VerticalAlignment = VerticalAlignment.Center,
                Margin = new Thickness(0, 0, 8, 0)
            });
            if (isFirst)
                titleRow.Children.Add(CreatePillBadge("Latest", _tokens.AccentHex, _tokens.AccentHex, alphaBg: 0.14));
            if (entry.IsPrerelease)
                titleRow.Children.Add(CreatePillBadge("Pre-release", _tokens.WarningHex, _tokens.WarningHex, alphaBg: 0.16));
            if (!string.IsNullOrWhiteSpace(_currentVersion) && SemVer.Parse(entry.Version).CompareTo(SemVer.Parse(_currentVersion)) == 0)
                titleRow.Children.Add(CreatePillBadge("Installed", _tokens.SuccessHex, _tokens.SuccessHex, alphaBg: 0.16));
            right.Children.Add(titleRow);

            var relDate = UpdoraChangelogHelper.FormatReleaseDate(entry.Date);
            if (!string.IsNullOrWhiteSpace(relDate))
            {
                right.Children.Add(new TextBlock
                {
                    Text = relDate,
                    FontSize = 12,
                    Foreground = BrushFromHex(_tokens.OnSurfaceVariantHex),
                    Margin = new Thickness(0, 2, 0, 10)
                });
            }

            foreach (var sec in secs)
            {
                right.Children.Add(BuildSectionCard(sec));
            }
            Grid.SetColumn(right, 1);
            row.Children.Add(right);
            _bodyPanel.Children.Add(row);
        }
    }

    private Border BuildSectionCard(ChangelogSection sec)
    {
        var kind = UpdoraChangelogHelper.ClassifySection(sec.Category);
        var toneHex = ToneColorHex(kind);
        var card = new Border
        {
            Background = BrushFromHex(_tokens.SurfaceHex),
            BorderBrush = BrushFromHex(_tokens.OutlineHex),
            BorderThickness = new Thickness(1),
            CornerRadius = new CornerRadius(18),
            Margin = new Thickness(0, 0, 0, 12)
        };
        var stack = new StackPanel();

        var head = new DockPanel { Margin = new Thickness(14, 12, 14, 12) };
        var countBadge = CreatePillBadge(sec.Items.Count.ToString(), _tokens.SurfaceElevatedHex, _tokens.OnSurfaceVariantHex);
        DockPanel.SetDock(countBadge, Dock.Right);
        head.Children.Add(countBadge);

        var left = new StackPanel { Orientation = Orientation.Horizontal };
        left.Children.Add(new Border
        {
            Width = 28,
            Height = 28,
            CornerRadius = new CornerRadius(8),
            Background = BrushWithAlpha(toneHex, 0.16),
            Margin = new Thickness(0, 0, 10, 0),
            Child = new TextBlock
            {
                Text = KindGlyph(kind),
                FontSize = 13,
                Foreground = BrushFromHex(toneHex),
                HorizontalAlignment = HorizontalAlignment.Center,
                VerticalAlignment = VerticalAlignment.Center
            }
        });
        left.Children.Add(new TextBlock
        {
            Text = sec.Category,
            FontSize = 14,
            FontWeight = FontWeights.SemiBold,
            Foreground = BrushFromHex(_tokens.OnBackgroundHex),
            VerticalAlignment = VerticalAlignment.Center
        });
        head.Children.Add(left);
        stack.Children.Add(head);

        foreach (var item in sec.Items)
        {
            stack.Children.Add(new Border { Height = 1, Background = BrushWithAlpha(_tokens.OutlineHex, 0.7) });
            var itemRow = new Grid { Margin = new Thickness(14, 11, 14, 11) };
            itemRow.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
            itemRow.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(1, GridUnitType.Star) });
            var dot = new Ellipse
            {
                Width = 6,
                Height = 6,
                Fill = BrushFromHex(toneHex),
                VerticalAlignment = VerticalAlignment.Top,
                Margin = new Thickness(0, 7, 10, 0)
            };
            Grid.SetColumn(dot, 0);
            itemRow.Children.Add(dot);
            var text = new TextBlock
            {
                Text = item,
                FontSize = 13,
                TextWrapping = TextWrapping.Wrap,
                Foreground = BrushFromHex(_tokens.OnBackgroundHex)
            };
            Grid.SetColumn(text, 1);
            itemRow.Children.Add(text);
            stack.Children.Add(itemRow);
        }

        card.Child = stack;
        return card;
    }

    private void RenderFooter()
    {
        _footerPanel.Children.Clear();
        switch (_stage)
        {
            case UpdateStage.Downloading:
                var row = new Grid();
                row.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(1, GridUnitType.Star) });
                row.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(10) });
                row.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(1, GridUnitType.Star) });
                var minBtn = CreateRoundedButton("⌄  Minimize", "transparent", _tokens.OnBackgroundHex, _tokens.OutlineHex, 999, 50);
                minBtn.Click += (_, _) => { Hide(); MinimizeToDockRequested?.Invoke(); };
                var cancelBtn = CreateRoundedButton("✕  Cancel", "transparent", _tokens.ErrorHex, ColorWithAlphaHex(_tokens.ErrorHex, 0.5), 999, 50);
                cancelBtn.Click += (_, _) => CancelRequested?.Invoke();
                Grid.SetColumn(minBtn, 0);
                Grid.SetColumn(cancelBtn, 2);
                row.Children.Add(minBtn);
                row.Children.Add(cancelBtn);
                _footerPanel.Children.Add(row);
                break;

            case UpdateStage.ReadyToInstall:
                var installBtn = CreateRoundedButton("Install", _tokens.AccentHex, _tokens.OnAccentHex, null, 999, 52);
                installBtn.Click += (_, _) => InstallRequested?.Invoke();
                _footerPanel.Children.Add(installBtn);
                break;

            case UpdateStage.Installing:
                break;

            case UpdateStage.Failed:
                var retryBtn = CreateRoundedButton("↻  Retry", _tokens.AccentHex, _tokens.OnAccentHex, null, 999, 52);
                retryBtn.Click += (_, _) => RetryRequested?.Invoke();
                _footerPanel.Children.Add(retryBtn);
                break;

            case UpdateStage.Installed:
                var closeBtn = CreateRoundedButton("Close", "transparent", _tokens.OnBackgroundHex, _tokens.OutlineHex, 999, 52);
                closeBtn.Click += (_, _) => Close();
                _footerPanel.Children.Add(closeBtn);
                break;

            default:
                if (_release is not null)
                {
                    var label = _release.SizeBytes > 0
                        ? $"↓  Download · {UpdoraChangelogHelper.FormatBytes(_release.SizeBytes)}"
                        : "↓  Download";
                    var dlBtn = CreateRoundedButton(label, _tokens.AccentHex, _tokens.OnAccentHex, null, 999, 52);
                    dlBtn.Click += (_, _) => DownloadRequested?.Invoke();
                    _footerPanel.Children.Add(dlBtn);
                }
                else
                {
                    var doneBtn = CreateRoundedButton("Close", "transparent", _tokens.OnBackgroundHex, _tokens.OutlineHex, 999, 52);
                    doneBtn.Click += (_, _) => Close();
                    _footerPanel.Children.Add(doneBtn);
                }
                break;
        }
    }

    private string ToneColorHex(SectionKind kind) => kind switch
    {
        SectionKind.Breaking => _tokens.ErrorHex,
        SectionKind.Fixes => _tokens.WarningHex,
        SectionKind.Performance => _tokens.SuccessHex,
        SectionKind.Features or SectionKind.Security => _tokens.AccentHex,
        _ => _tokens.OnSurfaceVariantHex
    };

    private static string KindGlyph(SectionKind kind) => kind switch
    {
        SectionKind.Features => "✦",
        SectionKind.Fixes => "●",
        SectionKind.Security => "⛨",
        SectionKind.Breaking => "!",
        SectionKind.Performance => "⚡",
        SectionKind.Improvements => "≡",
        _ => "•"
    };

    private static Border CreatePillBadge(string text, string bgHex, string fgHex, double alphaBg = 1.0) => new()
    {
        Background = alphaBg < 1.0 ? BrushWithAlpha(bgHex, alphaBg) : BrushFromHex(bgHex),
        CornerRadius = new CornerRadius(999),
        Padding = new Thickness(9, 3, 9, 3),
        Margin = new Thickness(0, 0, 6, 0),
        VerticalAlignment = VerticalAlignment.Center,
        Child = new TextBlock
        {
            Text = text,
            FontSize = 11,
            FontWeight = FontWeights.SemiBold,
            Foreground = BrushFromHex(fgHex)
        }
    };

    private static Button CreateRoundedButton(
        string content,
        string bgHex,
        string fgHex,
        string? borderHex,
        double cornerRadius,
        double height,
        double? width = null,
        Thickness? padding = null,
        double fontSize = 14)
    {
        var btn = new Button
        {
            Content = content,
            Height = height,
            Foreground = BrushFromHex(fgHex),
            Background = bgHex == "transparent" ? Brushes.Transparent : BrushFromHex(bgHex),
            BorderBrush = borderHex is null ? Brushes.Transparent : BrushFromHex(borderHex),
            BorderThickness = new Thickness(borderHex is null ? 0 : 1),
            FontWeight = FontWeights.SemiBold,
            FontSize = fontSize,
            Padding = padding ?? new Thickness(16, 0, 16, 0),
            Cursor = System.Windows.Input.Cursors.Hand
        };
        if (width.HasValue) btn.Width = width.Value;

        var borderFactory = new FrameworkElementFactory(typeof(Border));
        borderFactory.SetBinding(Border.BackgroundProperty, new System.Windows.Data.Binding("Background") { RelativeSource = System.Windows.Data.RelativeSource.TemplatedParent });
        borderFactory.SetBinding(Border.BorderBrushProperty, new System.Windows.Data.Binding("BorderBrush") { RelativeSource = System.Windows.Data.RelativeSource.TemplatedParent });
        borderFactory.SetBinding(Border.BorderThicknessProperty, new System.Windows.Data.Binding("BorderThickness") { RelativeSource = System.Windows.Data.RelativeSource.TemplatedParent });
        borderFactory.SetValue(Border.CornerRadiusProperty, new CornerRadius(cornerRadius));
        borderFactory.SetBinding(Border.PaddingProperty, new System.Windows.Data.Binding("Padding") { RelativeSource = System.Windows.Data.RelativeSource.TemplatedParent });

        var presenter = new FrameworkElementFactory(typeof(ContentPresenter));
        presenter.SetValue(FrameworkElement.HorizontalAlignmentProperty, HorizontalAlignment.Center);
        presenter.SetValue(FrameworkElement.VerticalAlignmentProperty, VerticalAlignment.Center);
        borderFactory.AppendChild(presenter);

        btn.Template = new ControlTemplate(typeof(Button)) { VisualTree = borderFactory };
        return btn;
    }

    private static SolidColorBrush BrushFromHex(string hex) =>
        (SolidColorBrush)new BrushConverter().ConvertFromString(hex)!;

    private static SolidColorBrush BrushWithAlpha(string hex, double alpha)
    {
        var baseColor = ((SolidColorBrush)new BrushConverter().ConvertFromString(hex)!).Color;
        var a = (byte)Math.Clamp((int)(alpha * 255), 0, 255);
        return new SolidColorBrush(Color.FromArgb(a, baseColor.R, baseColor.G, baseColor.B));
    }

    private static string ColorWithAlphaHex(string hex, double alpha)
    {
        var baseColor = ((SolidColorBrush)new BrushConverter().ConvertFromString(hex)!).Color;
        var a = (byte)Math.Clamp((int)(alpha * 255), 0, 255);
        return $"#{a:X2}{baseColor.R:X2}{baseColor.G:X2}{baseColor.B:X2}";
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

        var row = new StackPanel { Orientation = Orientation.Horizontal, VerticalAlignment = VerticalAlignment.Center };
        var openBtn = new Button
        {
            Content = $"Downloading v{version} · {percent}%",
            Background = Brushes.Transparent,
            BorderThickness = new Thickness(0),
            Foreground = (SolidColorBrush)new BrushConverter().ConvertFromString(t.OnBackgroundHex)!,
            FontWeight = FontWeights.SemiBold,
            Cursor = System.Windows.Input.Cursors.Hand
        };
        openBtn.Click += (_, _) => onReopen();
        row.Children.Add(openBtn);

        if (onCancel is not null)
        {
            var cancelBtn = new Button
            {
                Content = "✕",
                Margin = new Thickness(10, 0, 0, 0),
                Background = Brushes.Transparent,
                BorderThickness = new Thickness(0),
                Foreground = (SolidColorBrush)new BrushConverter().ConvertFromString(t.OnSurfaceVariantHex)!,
                Cursor = System.Windows.Input.Cursors.Hand
            };
            cancelBtn.Click += (_, _) => onCancel();
            row.Children.Add(cancelBtn);
        }
        Child = row;
    }
}

/// <summary>Top in-app desktop notification bar matching macOS, Linux, and mobile.</summary>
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
        CornerRadius = new CornerRadius(18);
        Padding = new Thickness(14, 10, 10, 10);

        var row = new DockPanel();
        var closeBtn = new Button
        {
            Content = "✕",
            Background = Brushes.Transparent,
            BorderThickness = new Thickness(0),
            Foreground = (SolidColorBrush)new BrushConverter().ConvertFromString(t.OnSurfaceVariantHex)!,
            Cursor = System.Windows.Input.Cursors.Hand
        };
        closeBtn.Click += (_, _) => onDismiss();
        DockPanel.SetDock(closeBtn, Dock.Right);

        var openBtn = new Button
        {
            Content = $"Update available · v{version} · Click to update",
            Background = Brushes.Transparent,
            BorderThickness = new Thickness(0),
            HorizontalContentAlignment = HorizontalAlignment.Left,
            Foreground = (SolidColorBrush)new BrushConverter().ConvertFromString(t.OnBackgroundHex)!,
            FontWeight = FontWeights.SemiBold,
            Cursor = System.Windows.Input.Cursors.Hand
        };
        openBtn.Click += (_, _) => onClick();

        row.Children.Add(closeBtn);
        row.Children.Add(openBtn);
        Child = row;
    }
}

using Updora;

var current = "1.0.0";
var candidate = "1.2.0";
var hasUpdate = SemVer.IsNewer(candidate, current);
var theme = DesktopThemeTokens.For(DesktopThemeMode.Dark);

var notes = """
### Features
- Unified desktop UI matching macOS and Linux
### Security
- Verified SHA-256 downloads
""";

var entry = UpdoraClient.FromReleaseNotes(new ReleaseAsset(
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
));

var extDir = Path.Combine(Path.GetTempPath(), "updora-windows-example-ext");
var host = new UpdoraExtensionHost(extDir);
host.Reload(new UpdoraExtensionContext(current, extDir));

Console.WriteLine($"Updora Windows Example | Update: {hasUpdate} | Sections: {entry.Sections.Count} | Theme bg: {theme.BackgroundHex} | Extensions: {host.Extensions.Count}");

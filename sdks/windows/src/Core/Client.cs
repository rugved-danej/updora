using System.Globalization;
using System.Security.Cryptography;
using System.Text.Json;

namespace Updora;

public enum ChangelogMode
{
    Auto,
    MarkdownOnly,
    ReleaseNotesOnly
}

public enum UpdateStage
{
    Idle,
    Checking,
    Available,
    UpToDate,
    Downloading,
    ReadyToInstall,
    Installing,
    Installed,
    Failed
}

public enum SectionKind
{
    Features,
    Fixes,
    Security,
    Breaking,
    Performance,
    Improvements,
    Other
}

public enum DesktopThemeMode
{
    Dark,
    Light
}

public sealed record DesktopThemeTokens(
    string BackgroundHex,
    string SurfaceHex,
    string SurfaceElevatedHex,
    string OutlineHex,
    string OnBackgroundHex,
    string OnSurfaceVariantHex,
    string AccentHex,
    string OnAccentHex,
    string TrackHex,
    string SuccessHex,
    string WarningHex,
    string ErrorHex
)
{
    public static DesktopThemeTokens Dark { get; } = new(
        BackgroundHex: "#080808",
        SurfaceHex: "#111113",
        SurfaceElevatedHex: "#18181B",
        OutlineHex: "#27272A",
        OnBackgroundHex: "#FAFAFA",
        OnSurfaceVariantHex: "#A1A1AA",
        AccentHex: "#FFFFFF",
        OnAccentHex: "#080808",
        TrackHex: "#27272A",
        SuccessHex: "#22C55E",
        WarningHex: "#F59E0B",
        ErrorHex: "#EF4444"
    );

    public static DesktopThemeTokens Light { get; } = new(
        BackgroundHex: "#F8F9FA",
        SurfaceHex: "#FFFFFF",
        SurfaceElevatedHex: "#F1F3F5",
        OutlineHex: "#E2E8F0",
        OnBackgroundHex: "#0A0A0B",
        OnSurfaceVariantHex: "#64748B",
        AccentHex: "#0A0A0B",
        OnAccentHex: "#FFFFFF",
        TrackHex: "#E2E8F0",
        SuccessHex: "#16A34A",
        WarningHex: "#D97706",
        ErrorHex: "#DC2626"
    );

    public static DesktopThemeTokens For(DesktopThemeMode mode) => mode == DesktopThemeMode.Light ? Light : Dark;
}

public sealed record UpdoraSoundConfig(
    Action? OnUpdateAvailable = null,
    Action? OnUpdateCompleted = null
);

public sealed record ReleaseAsset(
    string Version,
    string Tag,
    string Name,
    string DownloadUrl,
    string PageUrl,
    long SizeBytes,
    string? Sha256,
    string Notes,
    bool IsPrerelease,
    string PublishedAt
);

public sealed record ChangelogSection(string Category, IReadOnlyList<string> Items);

public sealed record ChangelogEntry(
    string Version,
    string Date,
    bool IsPrerelease,
    IReadOnlyList<ChangelogSection> Sections,
    string RawNotes
);

public sealed record UpdateCheckResult(
    bool HasUpdate,
    ReleaseAsset? Release,
    IReadOnlyList<ChangelogEntry> Changelog
);

public static class UpdoraChangelogHelper
{
    public static SectionKind ClassifySection(string category)
    {
        var low = (category ?? "").ToLowerInvariant();
        if (low.Contains("break") || low.Contains("remov") || low.Contains("deprecat")) return SectionKind.Breaking;
        if (low.Contains("secur") || low.Contains("cve") || low.Contains("vuln") || low.Contains("privac")) return SectionKind.Security;
        if (low.Contains("feat") || low.Contains("new") || low.Contains("added")) return SectionKind.Features;
        if (low.Contains("fix") || low.Contains("bug")) return SectionKind.Fixes;
        if (low.Contains("perf") || low.Contains("speed")) return SectionKind.Performance;
        if (low.Contains("improv") || low.Contains("change") || low.Contains("refactor") || low.Contains("ui")) return SectionKind.Improvements;
        return SectionKind.Other;
    }

    public static string PluralLabel(SectionKind kind, int count) => kind switch
    {
        SectionKind.Features => count == 1 ? "feature" : "features",
        SectionKind.Fixes => count == 1 ? "fix" : "fixes",
        SectionKind.Security => count == 1 ? "patch" : "patches",
        SectionKind.Breaking => count == 1 ? "breaking change" : "breaking changes",
        SectionKind.Performance => "perf",
        SectionKind.Improvements => count == 1 ? "improvement" : "improvements",
        _ => count == 1 ? "note" : "notes"
    };

    public static string FormatBytes(long bytes)
    {
        if (bytes <= 0) return "0 B";
        const double kb = 1024.0;
        const double mb = kb * 1024.0;
        const double gb = mb * 1024.0;
        if (bytes >= gb) return $"{bytes / gb:0.00} GB";
        if (bytes >= mb) return $"{bytes / mb:0.0} MB";
        if (bytes >= kb) return $"{bytes / kb:0} KB";
        return $"{bytes} B";
    }

    public static string FormatReleaseDate(string raw, DateTimeOffset? nowOverride = null, CultureInfo? culture = null)
    {
        var trimmed = (raw ?? "").Trim();
        if (trimmed.Length == 0) return "";
        var now = nowOverride ?? DateTimeOffset.Now;
        var cul = culture ?? CultureInfo.CurrentCulture;

        if (trimmed.Contains('T') && DateTimeOffset.TryParse(trimmed, CultureInfo.InvariantCulture, DateTimeStyles.AssumeUniversal, out var instant))
        {
            var localInstant = instant.ToLocalTime();
            var formatted = localInstant.ToString("MMM d, yyyy", cul);
            var elapsed = now - localInstant;
            if (elapsed.TotalSeconds >= 0 && elapsed.TotalHours < 24)
            {
                if (elapsed.TotalMinutes < 1) return $"Just now · {formatted}";
                if (elapsed.TotalMinutes < 60) return $"{(int)elapsed.TotalMinutes}m ago · {formatted}";
                return $"{(int)elapsed.TotalHours}h ago · {formatted}";
            }
            var diffDays = (now.LocalDateTime.Date - localInstant.LocalDateTime.Date).Days;
            return CombineRelative(diffDays, formatted);
        }

        if (DateTime.TryParseExact(trimmed[..Math.Min(10, trimmed.Length)], "yyyy-MM-dd", CultureInfo.InvariantCulture, DateTimeStyles.None, out var dateOnly))
        {
            var formatted = dateOnly.ToString("MMM d, yyyy", cul);
            var diffDays = (now.LocalDateTime.Date - dateOnly.Date).Days;
            return CombineRelative(diffDays, formatted);
        }

        return raw ?? "";
    }

    private static string CombineRelative(int diffDays, string formatted) => diffDays switch
    {
        0 => $"Today · {formatted}",
        1 => $"Yesterday · {formatted}",
        >= 2 and <= 6 => $"{diffDays} days ago · {formatted}",
        >= 7 and <= 29 => $"{(diffDays / 7 == 1 ? "1 week ago" : $"{diffDays / 7} weeks ago")} · {formatted}",
        _ => formatted
    };
}

public sealed class UpdoraClient
{
    private readonly HttpClient _http;
    private readonly ChangelogMode _changelogMode;
    private readonly UpdoraSoundConfig _sounds;

    public UpdoraClient(
        HttpClient? httpClient = null,
        ChangelogMode changelogMode = ChangelogMode.Auto,
        UpdoraSoundConfig? sounds = null)
    {
        _http = httpClient ?? new HttpClient();
        if (!_http.DefaultRequestHeaders.UserAgent.Any())
        {
            _http.DefaultRequestHeaders.UserAgent.ParseAdd("Updora-Windows/1.1");
        }
        _changelogMode = changelogMode;
        _sounds = sounds ?? new UpdoraSoundConfig();
    }

    public async Task<UpdateCheckResult> CheckManifestAsync(
        string manifestUrl,
        string currentVersion,
        CancellationToken ct = default)
    {
        var raw = await _http.GetStringAsync(manifestUrl, ct);
        using var doc = JsonDocument.Parse(raw);
        var root = doc.RootElement;

        JsonElement? win = null;
        if (root.TryGetProperty("platforms", out var platforms) && platforms.TryGetProperty("windows", out var w))
        {
            win = w;
        }

        var ver = win?.TryGetProperty("version", out var wv) == true ? wv.GetString() ?? "" :
            (root.TryGetProperty("version", out var rv) ? rv.GetString() ?? "" : "");
        var url = win?.TryGetProperty("url", out var wu) == true ? wu.GetString() ?? "" :
            (root.TryGetProperty("url", out var ru) ? ru.GetString() ?? "" : "");
        var pageUrl = win?.TryGetProperty("pageUrl", out var wp) == true ? wp.GetString() ?? url :
            (root.TryGetProperty("pageUrl", out var rp) ? rp.GetString() ?? url : url);
        var name = win?.TryGetProperty("name", out var wn) == true ? wn.GetString() ?? "" : "";
        var size = win?.TryGetProperty("sizeBytes", out var ws) == true ? ws.GetInt64() : 0L;
        var sha = win?.TryGetProperty("sha256", out var wh) == true ? wh.GetString() : null;
        var notes = win?.TryGetProperty("notes", out var wno) == true ? wno.GetString() ?? "" :
            (root.TryGetProperty("description", out var rd) ? rd.GetString() ?? "" : "");
        var pub = root.TryGetProperty("publishedAt", out var pa) ? pa.GetString() ?? "" : "";

        var sv = SemVer.Parse(ver);
        var asset = new ReleaseAsset(sv.Normalized, ver, name, url, pageUrl, size, sha, notes, sv.IsPrerelease, pub);
        var entries = new List<ChangelogEntry> { FromReleaseNotes(asset) };
        bool hasUpdate = !string.IsNullOrWhiteSpace(ver) && SemVer.IsNewer(ver, currentVersion);
        if (hasUpdate) _sounds.OnUpdateAvailable?.Invoke();
        return new UpdateCheckResult(hasUpdate, hasUpdate ? asset : null, entries);
    }

    public async Task<UpdateCheckResult> CheckGitHubAsync(
        string owner,
        string repo,
        string currentVersion,
        bool includePrereleases = false,
        string stableBranch = "main",
        string prereleaseBranch = "dev",
        string changelogPath = "CHANGELOG.md",
        CancellationToken ct = default)
    {
        var apiUrl = $"https://api.github.com/repos/{owner}/{repo}/releases?per_page=15";
        using var req = new HttpRequestMessage(HttpMethod.Get, apiUrl);
        req.Headers.Accept.ParseAdd("application/vnd.github+json");
        using var resp = await _http.SendAsync(req, ct);
        resp.EnsureSuccessStatusCode();
        using var doc = JsonDocument.Parse(await resp.Content.ReadAsStringAsync(ct));

        var releases = new List<ReleaseAsset>();
        foreach (var obj in doc.RootElement.EnumerateArray())
        {
            if (obj.TryGetProperty("draft", out var d) && d.GetBoolean()) continue;
            var pre = obj.TryGetProperty("prerelease", out var p) && p.GetBoolean();
            if (!includePrereleases && pre) continue;
            var tag = obj.GetProperty("tag_name").GetString() ?? "";
            if (string.IsNullOrWhiteSpace(tag)) continue;

            JsonElement? chosen = null;
            if (obj.TryGetProperty("assets", out var assets))
            {
                foreach (var a in assets.EnumerateArray())
                {
                    var name = (a.GetProperty("name").GetString() ?? "").ToLowerInvariant();
                    if (name.EndsWith(".exe") || name.EndsWith(".msi") || name.EndsWith(".msix") || name.EndsWith(".zip"))
                    {
                        chosen = a;
                        break;
                    }
                    chosen ??= a;
                }
            }

            string? digest = null;
            if (chosen is { } c && c.TryGetProperty("digest", out var dg) && dg.ValueKind == JsonValueKind.String)
            {
                digest = dg.GetString()?.Replace("sha256:", "", StringComparison.OrdinalIgnoreCase);
            }

            releases.Add(new ReleaseAsset(
                Version: SemVer.Parse(tag).Normalized,
                Tag: tag,
                Name: chosen?.GetProperty("name").GetString() ?? "",
                DownloadUrl: chosen?.GetProperty("browser_download_url").GetString() ?? "",
                PageUrl: obj.TryGetProperty("html_url", out var html) ? html.GetString() ?? "" : "",
                SizeBytes: chosen?.GetProperty("size").GetInt64() ?? 0,
                Sha256: digest,
                Notes: obj.TryGetProperty("body", out var body) ? (body.GetString() ?? "").Trim() : "",
                IsPrerelease: pre,
                PublishedAt: obj.TryGetProperty("published_at", out var pub) ? (pub.GetString() ?? "") : ""
            ));
        }

        var latest = releases.OrderByDescending(r => SemVer.Parse(r.Version)).FirstOrDefault();
        var changelog = await LoadChangelogAsync(owner, repo, releases, latest, includePrereleases, stableBranch, prereleaseBranch, changelogPath, ct);
        bool hasUpdate = latest is not null && SemVer.IsNewer(latest.Version, currentVersion);
        if (hasUpdate) _sounds.OnUpdateAvailable?.Invoke();
        return new UpdateCheckResult(hasUpdate, hasUpdate ? latest : null, changelog);
    }

    public async Task<string> DownloadAndVerifyAsync(
        ReleaseAsset asset,
        string destinationDirectory,
        IProgress<double>? progress = null,
        CancellationToken ct = default)
    {
        Directory.CreateDirectory(destinationDirectory);
        var fileName = string.IsNullOrWhiteSpace(asset.Name) ? $"update-{asset.Version}.exe" : asset.Name;
        var destPath = Path.Combine(destinationDirectory, fileName);
        var partPath = destPath + ".part";

        try
        {
            using (var resp = await _http.GetAsync(asset.DownloadUrl, HttpCompletionOption.ResponseHeadersRead, ct))
            {
                resp.EnsureSuccessStatusCode();
                var total = resp.Content.Headers.ContentLength ?? asset.SizeBytes;
                await using var input = await resp.Content.ReadAsStreamAsync(ct);
                await using var output = File.Create(partPath);
                var buffer = new byte[65536];
                long copied = 0;
                int read;
                while ((read = await input.ReadAsync(buffer, ct)) > 0)
                {
                    await output.WriteAsync(buffer.AsMemory(0, read), ct);
                    copied += read;
                    if (total > 0) progress?.Report((double)copied / total);
                }
            }

            if (!string.IsNullOrWhiteSpace(asset.Sha256))
            {
                await using var fs = File.OpenRead(partPath);
                var hash = Convert.ToHexString(await SHA256.HashDataAsync(fs, ct)).ToLowerInvariant();
                if (!hash.Equals(asset.Sha256.Trim(), StringComparison.OrdinalIgnoreCase))
                {
                    throw new InvalidDataException($"SHA-256 mismatch: expected {asset.Sha256}, got {hash}");
                }
            }

            File.Move(partPath, destPath, overwrite: true);
            return destPath;
        }
        catch
        {
            if (File.Exists(partPath)) File.Delete(partPath);
            throw;
        }
    }

    public void NotifyInstallCompleted() => _sounds.OnUpdateCompleted?.Invoke();

    private async Task<IReadOnlyList<ChangelogEntry>> LoadChangelogAsync(
        string owner,
        string repo,
        IReadOnlyList<ReleaseAsset> releases,
        ReleaseAsset? latest,
        bool includePrereleases,
        string stableBranch,
        string prereleaseBranch,
        string changelogPath,
        CancellationToken ct)
    {
        if (_changelogMode == ChangelogMode.ReleaseNotesOnly)
        {
            return releases.Select(FromReleaseNotes).ToList();
        }

        var mdEntries = new List<ChangelogEntry>();
        try
        {
            var branch = includePrereleases ? prereleaseBranch : stableBranch;
            var rawUrl = $"https://raw.githubusercontent.com/{owner}/{repo}/{branch}/{changelogPath}";
            var md = await _http.GetStringAsync(rawUrl, ct);
            mdEntries = ParseMarkdown(md);
        }
        catch
        {
            if (_changelogMode == ChangelogMode.MarkdownOnly) return mdEntries;
        }

        if (mdEntries.Count > 0 || _changelogMode == ChangelogMode.MarkdownOnly)
        {
            return mdEntries;
        }

        return latest is not null ? [FromReleaseNotes(latest)] : releases.Select(FromReleaseNotes).ToList();
    }

    public static ChangelogEntry FromReleaseNotes(ReleaseAsset asset)
    {
        var sections = new Dictionary<string, List<string>>();
        var category = "Highlights";
        foreach (var rawLine in asset.Notes.Split('\n'))
        {
            var line = rawLine.Trim();
            if (line.StartsWith("### "))
            {
                category = line[4..].Trim();
            }
            else if (line.StartsWith("- ") || line.StartsWith("* "))
            {
                if (!sections.TryGetValue(category, out var list))
                {
                    list = [];
                    sections[category] = list;
                }
                list.Add(line[2..].Trim());
            }
        }
        var built = sections.Count > 0
            ? sections.Select(kv => new ChangelogSection(kv.Key, kv.Value)).ToList()
            : string.IsNullOrWhiteSpace(asset.Notes)
                ? []
                : [new ChangelogSection("Release Notes", [asset.Notes])];
        return new ChangelogEntry(asset.Version, asset.PublishedAt, asset.IsPrerelease, built, asset.Notes);
    }

    public static List<ChangelogEntry> ParseMarkdown(string markdown)
    {
        var entries = new List<ChangelogEntry>();
        string? ver = null;
        string date = "";
        string category = "Changes";
        var sections = new Dictionary<string, List<string>>();
        var raw = new List<string>();

        void Flush()
        {
            if (ver is null) return;
            var sv = SemVer.Parse(ver);
            entries.Add(new ChangelogEntry(
                sv.Normalized,
                date,
                sv.IsPrerelease,
                sections.Where(kv => kv.Value.Count > 0).Select(kv => new ChangelogSection(kv.Key, kv.Value)).ToList(),
                string.Join('\n', raw).Trim()
            ));
            ver = null;
            date = "";
            category = "Changes";
            sections = [];
            raw = [];
        }

        foreach (var line in markdown.Split('\n'))
        {
            var t = line.Trim();
            if (t.StartsWith("# ") || t.StartsWith("## "))
            {
                var header = t.TrimStart('#').Trim();
                var m = System.Text.RegularExpressions.Regex.Match(header, @"^\[?v?([0-9]+(?:\.[0-9]+)*(?:-[A-Za-z0-9._-]+)?)\]?(?:.*?(\d{4}-\d{2}-\d{2}))?");
                if (m.Success)
                {
                    Flush();
                    ver = m.Groups[1].Value;
                    date = m.Groups[2].Success ? m.Groups[2].Value : "";
                    continue;
                }
            }
            if (ver is null) continue;
            raw.Add(line);
            if (t.StartsWith("### "))
            {
                category = t[4..].Trim();
            }
            else if (t.StartsWith("- ") || t.StartsWith("* "))
            {
                if (!sections.TryGetValue(category, out var list))
                {
                    list = [];
                    sections[category] = list;
                }
                list.Add(t[2..].Trim());
            }
        }
        Flush();
        return entries;
    }
}

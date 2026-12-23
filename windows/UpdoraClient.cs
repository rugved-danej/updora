using System.Security.Cryptography;
using System.Text.Json;

namespace Updora;

public enum ChangelogMode
{
    Auto,
    MarkdownOnly,
    ReleaseNotesOnly
}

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

public sealed class UpdoraClient
{
    private readonly HttpClient _http;
    private readonly ChangelogMode _changelogMode;

    public UpdoraClient(HttpClient? httpClient = null, ChangelogMode changelogMode = ChangelogMode.Auto)
    {
        _http = httpClient ?? new HttpClient();
        if (!_http.DefaultRequestHeaders.UserAgent.Any())
        {
            _http.DefaultRequestHeaders.UserAgent.ParseAdd("Updora-Windows/1.0");
        }
        _changelogMode = changelogMode;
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
                PublishedAt: obj.TryGetProperty("published_at", out var pub) ? (pub.GetString() ?? "").Split('T')[0] : ""
            ));
        }

        var latest = releases.OrderByDescending(r => SemVer.Parse(r.Version)).FirstOrDefault();
        var changelog = await LoadChangelogAsync(owner, repo, releases, latest, includePrereleases, stableBranch, prereleaseBranch, changelogPath, ct);
        bool hasUpdate = latest is not null && SemVer.IsNewer(latest.Version, currentVersion);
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
                File.Delete(partPath);
                throw new InvalidDataException($"SHA-256 mismatch: expected {asset.Sha256}, got {hash}");
            }
        }

        File.Move(partPath, destPath, overwrite: true);
        return destPath;
    }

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

    private static ChangelogEntry FromReleaseNotes(ReleaseAsset asset)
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

    private static List<ChangelogEntry> ParseMarkdown(string markdown)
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

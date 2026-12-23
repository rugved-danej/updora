using System.Globalization;
using System.Text.Json;
using Updora;
using Xunit;

namespace Updora.Tests;

public class UpdoraTests
{
    [Fact]
    public void SemVerOrderingMatchesSpec()
    {
        var alpha = SemVer.Parse("v1.0.0-alpha.1+build.9");
        var stable = SemVer.Parse("1.0.0");
        var minor = SemVer.Parse("1.2.0");

        Assert.True(alpha.CompareTo(stable) < 0);
        Assert.True(stable.CompareTo(minor) < 0);
        Assert.True(SemVer.IsNewer("v1.2.0", "1.0.0"));
        Assert.Equal("1.0.0-alpha.1", alpha.Normalized);
    }

    [Fact]
    public void ChangelogParserAndSectionClassifierSupportSecurityAndBreaking()
    {
        var md = """
        # Changelog

        ## [2.1.0] (2026-12-23)

        ### Security
        - Patched TLS validation
        ### Breaking Changes
        - Removed old manifest key
        """;
        var entries = UpdoraClient.ParseMarkdown(md);
        Assert.Single(entries);
        Assert.Equal("2.1.0", entries[0].Version);
        Assert.Equal(SectionKind.Security, UpdoraChangelogHelper.ClassifySection(entries[0].Sections[0].Category));
        Assert.Equal(SectionKind.Breaking, UpdoraChangelogHelper.ClassifySection(entries[0].Sections[1].Category));
    }

    [Fact]
    public void RelativeReleaseDateFormatsAccurately()
    {
        var now = new DateTimeOffset(2026, 12, 23, 8, 0, 0, TimeSpan.Zero);
        var justNow = UpdoraChangelogHelper.FormatReleaseDate("2026-12-23T07:59:30Z", now, CultureInfo.InvariantCulture);
        Assert.StartsWith("Just now ·", justNow);

        var twoDaysAgo = UpdoraChangelogHelper.FormatReleaseDate("2026-12-21", now, CultureInfo.InvariantCulture);
        Assert.StartsWith("2 days ago ·", twoDaysAgo);
    }

    [Fact]
    public void DesktopThemeTokensMatchUnifiedSpec()
    {
        Assert.Equal("#080808", DesktopThemeTokens.Dark.BackgroundHex);
        Assert.Equal("#111113", DesktopThemeTokens.Dark.SurfaceHex);
        Assert.Equal("#F8F9FA", DesktopThemeTokens.Light.BackgroundHex);
        Assert.Equal("#FFFFFF", DesktopThemeTokens.Light.SurfaceHex);
    }

    [Fact]
    public void ExtensionHostDiscoversJsonPluginsInCustomDirectory()
    {
        var dir = Path.Combine(Path.GetTempPath(), $"updora_win_ext_{Guid.NewGuid():N}");
        Directory.CreateDirectory(dir);
        try
        {
            File.WriteAllText(
                Path.Combine(dir, "custom.updora.json"),
                JsonSerializer.Serialize(new
                {
                    id = "win-plugin",
                    name = "Windows Plugin",
                    version = "1.0.0",
                    strings = new { updateAvailableTitle = "Custom Win Title" }
                })
            );
            var host = new UpdoraExtensionHost(dir);
            host.Reload(new UpdoraExtensionContext("1.0.0", dir));
            Assert.Single(host.Extensions);
            Assert.Equal("win-plugin", host.Extensions[0].Id);
            Assert.Equal("Custom Win Title", host.Extensions[0].OverrideTitle("Update available"));
        }
        finally
        {
            Directory.Delete(dir, recursive: true);
        }
    }
}

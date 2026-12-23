package updora

import (
	"os"
	"path/filepath"
	"strings"
	"testing"
	"time"
)

func TestSemVerOrdering(t *testing.T) {
	if !IsNewer("v1.2.0", "1.0.0") {
		t.Fatal("expected 1.2.0 > 1.0.0")
	}
	if !IsNewer("1.0.0", "1.0.0-alpha.1") {
		t.Fatal("expected stable > prerelease")
	}
	if ParseSemVer("v2.3.4+build.9").Normalized() != "2.3.4" {
		t.Fatal("unexpected normalized version")
	}
}

func TestChangelogAndSectionClassifier(t *testing.T) {
	md := "# Changelog\n\n## [2.1.0] (2026-12-23)\n\n### Security\n- Patched TLS\n### Breaking Changes\n- Dropped v1\n"
	entries := ParseChangelogMarkdown(md)
	if len(entries) != 1 || len(entries[0].Sections) != 2 {
		t.Fatalf("unexpected entries: %+v", entries)
	}
	if ClassifySection(entries[0].Sections[0].Category) != SectionSecurity {
		t.Fatal("expected security section")
	}
	if ClassifySection(entries[0].Sections[1].Category) != SectionBreaking {
		t.Fatal("expected breaking section")
	}
}

func TestRelativeReleaseDate(t *testing.T) {
	now := time.Date(2026, 12, 23, 8, 0, 0, 0, time.UTC)
	if got := FormatReleaseDate("2026-12-23T07:59:30Z", now); !strings.HasPrefix(got, "Just now ·") {
		t.Fatalf("got %q", got)
	}
	if got := FormatReleaseDate("2026-12-21", now); !strings.HasPrefix(got, "2 days ago ·") {
		t.Fatalf("got %q", got)
	}
}

func TestExtensionHostFolderDiscovery(t *testing.T) {
	dir := t.TempDir()
	err := os.WriteFile(filepath.Join(dir, "plugin.updora.json"), []byte(`{
		"id": "go-plugin",
		"strings": {"updateAvailableTitle": "Go Update Ready"}
	}`), 0o644)
	if err != nil {
		t.Fatal(err)
	}
	host := &ExtensionHost{Directory: dir}
	if err := host.Reload(); err != nil {
		t.Fatal(err)
	}
	if len(host.Extensions) != 1 || host.Extensions[0].OverrideTitle("x") != "Go Update Ready" {
		t.Fatalf("unexpected extensions: %+v", host.Extensions)
	}
}

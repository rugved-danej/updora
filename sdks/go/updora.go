package updora

import (
	"crypto/sha256"
	"encoding/hex"
	"encoding/json"
	"fmt"
	"io"
	"net/http"
	"os"
	"path/filepath"
	"regexp"
	"sort"
	"strconv"
	"strings"
	"time"
)

type ChangelogMode string

const (
	ChangelogAuto             ChangelogMode = "auto"
	ChangelogMarkdownOnly     ChangelogMode = "markdown_only"
	ChangelogReleaseNotesOnly ChangelogMode = "release_notes_only"
)

type SectionKind string

const (
	SectionFeatures     SectionKind = "features"
	SectionFixes        SectionKind = "fixes"
	SectionSecurity     SectionKind = "security"
	SectionBreaking     SectionKind = "breaking"
	SectionPerformance  SectionKind = "performance"
	SectionImprovements SectionKind = "improvements"
	SectionOther        SectionKind = "other"
)

type DesktopTokens struct {
	Background       string
	Surface          string
	SurfaceElevated  string
	Outline          string
	OnBackground     string
	OnSurfaceVariant string
	Accent           string
	OnAccent         string
}

var (
	DarkDesktopTokens = DesktopTokens{
		Background:       "#080808",
		Surface:          "#111113",
		SurfaceElevated:  "#18181B",
		Outline:          "#27272A",
		OnBackground:     "#FAFAFA",
		OnSurfaceVariant: "#A1A1AA",
		Accent:           "#FFFFFF",
		OnAccent:         "#080808",
	}
	LightDesktopTokens = DesktopTokens{
		Background:       "#F8F9FA",
		Surface:          "#FFFFFF",
		SurfaceElevated:  "#F1F3F5",
		Outline:          "#E2E8F0",
		OnBackground:     "#0A0A0B",
		OnSurfaceVariant: "#64748B",
		Accent:           "#0A0A0B",
		OnAccent:         "#FFFFFF",
	}
)

type SemVer struct {
	Major      int
	Minor      int
	Patch      int
	Prerelease []string
}

func ParseSemVer(raw string) SemVer {
	clean := strings.TrimSpace(raw)
	clean = strings.TrimPrefix(strings.TrimPrefix(clean, "v"), "V")
	if idx := strings.Index(clean, "+"); idx >= 0 {
		clean = clean[:idx]
	}
	parts := strings.SplitN(clean, "-", 2)
	core := strings.Split(parts[0], ".")
	getNum := func(i int) int {
		if i >= len(core) {
			return 0
		}
		n, err := strconv.Atoi(core[i])
		if err != nil {
			return 0
		}
		return n
	}
	var pre []string
	if len(parts) > 1 && parts[1] != "" {
		for _, p := range strings.Split(parts[1], ".") {
			if p != "" {
				pre = append(pre, p)
			}
		}
	}
	return SemVer{Major: getNum(0), Minor: getNum(1), Patch: getNum(2), Prerelease: pre}
}

func (s SemVer) Normalized() string {
	base := fmt.Sprintf("%d.%d.%d", s.Major, s.Minor, s.Patch)
	if len(s.Prerelease) == 0 {
		return base
	}
	return base + "-" + strings.Join(s.Prerelease, ".")
}

func CompareSemVer(a, b SemVer) int {
	if a.Major != b.Major {
		return cmpInt(a.Major, b.Major)
	}
	if a.Minor != b.Minor {
		return cmpInt(a.Minor, b.Minor)
	}
	if a.Patch != b.Patch {
		return cmpInt(a.Patch, b.Patch)
	}
	aPre, bPre := len(a.Prerelease) > 0, len(b.Prerelease) > 0
	if aPre != bPre {
		if aPre {
			return -1
		}
		return 1
	}
	maxLen := len(a.Prerelease)
	if len(b.Prerelease) > maxLen {
		maxLen = len(b.Prerelease)
	}
	for i := 0; i < maxLen; i++ {
		if i >= len(a.Prerelease) {
			return -1
		}
		if i >= len(b.Prerelease) {
			return 1
		}
		xa, xb := a.Prerelease[i], b.Prerelease[i]
		if xa == xb {
			continue
		}
		ia, ea := strconv.Atoi(xa)
		ib, eb := strconv.Atoi(xb)
		if ea == nil && eb == nil {
			return cmpInt(ia, ib)
		}
		if (ea == nil) != (eb == nil) {
			if ea == nil {
				return -1
			}
			return 1
		}
		if xa < xb {
			return -1
		}
		return 1
	}
	return 0
}

func IsNewer(candidate, current string) bool {
	return CompareSemVer(ParseSemVer(candidate), ParseSemVer(current)) > 0
}

func cmpInt(a, b int) int {
	if a < b {
		return -1
	}
	if a > b {
		return 1
	}
	return 0
}

func ClassifySection(category string) SectionKind {
	low := strings.ToLower(category)
	switch {
	case strings.Contains(low, "break") || strings.Contains(low, "remov") || strings.Contains(low, "deprecat"):
		return SectionBreaking
	case strings.Contains(low, "secur") || strings.Contains(low, "cve") || strings.Contains(low, "vuln") || strings.Contains(low, "privac"):
		return SectionSecurity
	case strings.Contains(low, "feat") || strings.Contains(low, "new") || strings.Contains(low, "added"):
		return SectionFeatures
	case strings.Contains(low, "fix") || strings.Contains(low, "bug"):
		return SectionFixes
	case strings.Contains(low, "perf") || strings.Contains(low, "speed"):
		return SectionPerformance
	case strings.Contains(low, "improv") || strings.Contains(low, "change") || strings.Contains(low, "refactor") || strings.Contains(low, "ui"):
		return SectionImprovements
	default:
		return SectionOther
	}
}

type ChangelogSection struct {
	Category string
	Items    []string
}

type ChangelogEntry struct {
	Version      string
	Date         string
	IsPrerelease bool
	Sections     []ChangelogSection
}

var headerRegex = regexp.MustCompile(`^#{1,2}\s+\[?v?([0-9]+(?:\.[0-9]+)*(?:-[A-Za-z0-9._-]+)?)\]?(?:.*?(\d{4}-\d{2}-\d{2}))?`)

func ParseChangelogMarkdown(markdown string) []ChangelogEntry {
	var entries []ChangelogEntry
	var curVer string
	curDate := ""
	curCat := "Changes"
	sections := map[string][]string{}
	order := []string{}

	flush := func() {
		if curVer == "" {
			return
		}
		sv := ParseSemVer(curVer)
		var built []ChangelogSection
		for _, k := range order {
			if len(sections[k]) > 0 {
				built = append(built, ChangelogSection{Category: k, Items: sections[k]})
			}
		}
		entries = append(entries, ChangelogEntry{
			Version:      sv.Normalized(),
			Date:         curDate,
			IsPrerelease: len(sv.Prerelease) > 0,
			Sections:     built,
		})
		curVer = ""
		curDate = ""
		curCat = "Changes"
		sections = map[string][]string{}
		order = nil
	}

	for _, raw := range strings.Split(markdown, "\n") {
		t := strings.TrimSpace(raw)
		if m := headerRegex.FindStringSubmatch(t); len(m) > 1 {
			flush()
			curVer = m[1]
			if len(m) > 2 {
				curDate = m[2]
			}
			continue
		}
		if curVer == "" {
			continue
		}
		if strings.HasPrefix(t, "### ") {
			curCat = strings.TrimSpace(t[4:])
		} else if strings.HasPrefix(t, "- ") || strings.HasPrefix(t, "* ") {
			item := strings.TrimSpace(t[2:])
			if item != "" {
				if _, exists := sections[curCat]; !exists {
					order = append(order, curCat)
				}
				sections[curCat] = append(sections[curCat], item)
			}
		}
	}
	flush()
	return entries
}

func FormatReleaseDate(raw string, now time.Time) string {
	trimmed := strings.TrimSpace(raw)
	if trimmed == "" {
		return ""
	}
	if strings.Contains(trimmed, "T") {
		if inst, err := time.Parse(time.RFC3339, trimmed); err == nil {
			dateStr := inst.In(now.Location()).Format("Jan 2, 2006")
			elapsed := now.Sub(inst)
			if elapsed >= 0 && elapsed < 24*time.Hour {
				if elapsed < time.Minute {
					return "Just now · " + dateStr
				}
				if elapsed < time.Hour {
					return fmt.Sprintf("%dm ago · %s", int(elapsed.Minutes()), dateStr)
				}
				return fmt.Sprintf("%dh ago · %s", int(elapsed.Hours()), dateStr)
			}
		}
	}
	if len(trimmed) >= 10 {
		if day, err := time.ParseInLocation("2006-01-02", trimmed[:10], now.Location()); err == nil {
			dateStr := day.Format("Jan 2, 2006")
			today := time.Date(now.Year(), now.Month(), now.Day(), 0, 0, 0, 0, now.Location())
			diff := int(today.Sub(day).Hours() / 24)
			switch {
			case diff == 0:
				return "Today · " + dateStr
			case diff == 1:
				return "Yesterday · " + dateStr
			case diff >= 2 && diff <= 6:
				return fmt.Sprintf("%d days ago · %s", diff, dateStr)
			case diff >= 7 && diff <= 29:
				w := diff / 7
				if w == 1 {
					return "1 week ago · " + dateStr
				}
				return fmt.Sprintf("%d weeks ago · %s", w, dateStr)
			default:
				return dateStr
			}
		}
	}
	return raw
}

type Extension interface {
	ID() string
	OverrideTitle(current string) string
}

type jsonDeclaredExtension struct {
	id            string
	titleOverride string
}

func (e jsonDeclaredExtension) ID() string { return e.id }
func (e jsonDeclaredExtension) OverrideTitle(current string) string {
	if e.titleOverride != "" {
		return e.titleOverride
	}
	return current
}

type ExtensionHost struct {
	Directory  string
	Extensions []Extension
}

func (h *ExtensionHost) Reload() error {
	if h.Directory == "" {
		return nil
	}
	if err := os.MkdirAll(h.Directory, 0o755); err != nil {
		return err
	}
	entries, err := os.ReadDir(h.Directory)
	if err != nil {
		return err
	}
	sort.Slice(entries, func(i, j int) bool { return entries[i].Name() < entries[j].Name() })
	var loaded []Extension
	for _, entry := range entries {
		if entry.IsDir() {
			continue
		}
		low := strings.ToLower(entry.Name())
		if strings.HasSuffix(low, ".updora.json") || strings.HasSuffix(low, ".json") {
			data, err := os.ReadFile(filepath.Join(h.Directory, entry.Name()))
			if err != nil {
				continue
			}
			var payload struct {
				ID      string            `json:"id"`
				Strings map[string]string `json:"strings"`
			}
			if json.Unmarshal(data, &payload) == nil {
				id := payload.ID
				if id == "" {
					id = entry.Name()
				}
				loaded = append(loaded, jsonDeclaredExtension{
					id:            id,
					titleOverride: payload.Strings["updateAvailableTitle"],
				})
			}
		}
	}
	h.Extensions = loaded
	return nil
}

func DownloadAndVerify(downloadURL, destPath, expectedSHA256 string) error {
	partPath := destPath + ".part"
	defer os.Remove(partPath)

	resp, err := http.Get(downloadURL)
	if err != nil {
		return err
	}
	defer resp.Body.Close()
	if resp.StatusCode < 200 || resp.StatusCode >= 300 {
		return fmt.Errorf("download failed: HTTP %d", resp.StatusCode)
	}
	if err := os.MkdirAll(filepath.Dir(destPath), 0o755); err != nil {
		return err
	}
	f, err := os.Create(partPath)
	if err != nil {
		return err
	}
	h := sha256.New()
	if _, err := io.Copy(io.MultiWriter(f, h), resp.Body); err != nil {
		f.Close()
		return err
	}
	f.Close()
	if expectedSHA256 != "" {
		actual := hex.EncodeToString(h.Sum(nil))
		if !strings.EqualFold(actual, strings.TrimSpace(expectedSHA256)) {
			return fmt.Errorf("sha256 mismatch: expected %s got %s", expectedSHA256, actual)
		}
	}
	return os.Rename(partPath, destPath)
}

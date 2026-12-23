package main

import (
	"fmt"
	updora "github.com/rugved-danej/updora/go"
)

func main() {
	hasUpdate := updora.IsNewer("v1.2.0", "1.0.0")
	entries := updora.ParseChangelogMarkdown("## [1.2.0] (2026-12-23)\n### Features\n- In-app update support\n")
	fmt.Printf("Updora Go Example | Update: %v | Entries: %d | Theme bg: %s\n", hasUpdate, len(entries), updora.DarkDesktopTokens.Background)
}

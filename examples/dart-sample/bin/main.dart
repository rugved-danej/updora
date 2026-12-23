import 'package:updora/updora.dart';

void main() {
  final hasUpdate = SemVer.isNewer('v1.2.0', '1.0.0');
  const md = '''
## [1.2.0] (2026-12-23)
### Features
- Unified obsidian Dark and Light themes
''';
  final entries = parseChangelogMarkdown(md);
  print('Updora Dart Example | Update: $hasUpdate | Entries: ${entries.length} | Theme bg: ${DesktopTokens.dark.background}');
}

import 'dart:convert';
import 'dart:io';
import 'package:updora/updora.dart';

void _assert(bool cond, String msg) {
  if (!cond) {
    throw AssertionError(msg);
  }
}

void main() {
  // 1. SemVer ordering
  final alpha = SemVer.parse('v1.0.0-alpha.1+build.2');
  final stable = SemVer.parse('1.0.0');
  final minor = SemVer.parse('1.2.0');
  _assert(alpha.compareTo(stable) < 0, 'alpha must be < stable');
  _assert(stable.compareTo(minor) < 0, 'stable must be < minor');
  _assert(SemVer.isNewer('v1.2.0', '1.0.0'), '1.2.0 must be newer than 1.0.0');

  // 2. Changelog parser + security/breaking classification
  const md = '''
# Changelog

## [2.1.0] (2026-12-23)

### Security
- Hardened TLS checks
### Breaking Changes
- Removed legacy fields
''';
  final entries = parseChangelogMarkdown(md);
  _assert(entries.length == 1, 'expected 1 entry');
  _assert(classifySection(entries[0].sections[0].category) == SectionKind.security, 'expected security');
  _assert(classifySection(entries[0].sections[1].category) == SectionKind.breaking, 'expected breaking');

  // 3. Desktop tokens parity
  _assert(DesktopTokens.dark.background == '#080808', 'dark bg mismatch');
  _assert(DesktopTokens.light.background == '#F8F9FA', 'light bg mismatch');

  // 4. Folder extension discovery
  final tmp = Directory.systemTemp.createTempSync('updora_dart_ext_');
  try {
    File('${tmp.path}/custom.updora.json').writeAsStringSync(jsonEncode({
      'id': 'dart-plugin',
      'name': 'Dart Plugin',
      'strings': {'updateAvailableTitle': 'Flutter Update Ready'},
    }));
    final host = ExtensionHost(tmp);
    host.reload();
    _assert(host.extensions.length == 1, 'expected 1 extension');
    _assert(host.extensions[0].overrideTitle('Update available') == 'Flutter Update Ready', 'title override failed');
  } finally {
    tmp.deleteSync(recursive: true);
  }

  print('All Dart tests passed (4/4).');
}

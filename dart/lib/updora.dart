library;

import 'dart:convert';
import 'dart:io';

enum ChangelogMode { auto, markdownOnly, releaseNotesOnly }

enum SectionKind { features, fixes, security, breaking, performance, improvements, other }

class DesktopTokens {
  final String background;
  final String surface;
  final String surfaceElevated;
  final String outline;
  final String onBackground;
  final String onSurfaceVariant;
  final String accent;
  final String onAccent;

  const DesktopTokens({
    required this.background,
    required this.surface,
    required this.surfaceElevated,
    required this.outline,
    required this.onBackground,
    required this.onSurfaceVariant,
    required this.accent,
    required this.onAccent,
  });

  static const dark = DesktopTokens(
    background: '#080808',
    surface: '#111113',
    surfaceElevated: '#18181B',
    outline: '#27272A',
    onBackground: '#FAFAFA',
    onSurfaceVariant: '#A1A1AA',
    accent: '#FFFFFF',
    onAccent: '#080808',
  );

  static const light = DesktopTokens(
    background: '#F8F9FA',
    surface: '#FFFFFF',
    surfaceElevated: '#F1F3F5',
    outline: '#E2E8F0',
    onBackground: '#0A0A0B',
    onSurfaceVariant: '#64748B',
    accent: '#0A0A0B',
    onAccent: '#FFFFFF',
  );
}

class SemVer implements Comparable<SemVer> {
  final int major;
  final int minor;
  final int patch;
  final List<String> prerelease;

  const SemVer(this.major, this.minor, this.patch, [this.prerelease = const []]);

  bool get isPrerelease => prerelease.isNotEmpty;

  String get normalized {
    final base = '$major.$minor.$patch';
    return prerelease.isEmpty ? base : '$base-${prerelease.join('.')}';
  }

  factory SemVer.parse(String raw) {
    final clean = raw.trim().replaceFirst(RegExp(r'^[vV]'), '').split('+')[0];
    final parts = clean.split('-');
    final core = parts[0].split('.');
    final ma = core.isNotEmpty ? (int.tryParse(core[0]) ?? 0) : 0;
    final mi = core.length > 1 ? (int.tryParse(core[1]) ?? 0) : 0;
    final pa = core.length > 2 ? (int.tryParse(core[2]) ?? 0) : 0;
    final pre = (parts.length > 1 && parts[1].isNotEmpty)
        ? parts.sublist(1).join('-').split('.').where((s) => s.isNotEmpty).toList()
        : const <String>[];
    return SemVer(ma, mi, pa, pre);
  }

  static bool isNewer(String candidate, String current) =>
      SemVer.parse(candidate).compareTo(SemVer.parse(current)) > 0;

  @override
  int compareTo(SemVer other) {
    if (major != other.major) return major.compareTo(other.major);
    if (minor != other.minor) return minor.compareTo(other.minor);
    if (patch != other.patch) return patch.compareTo(other.patch);
    if (isPrerelease != other.isPrerelease) return isPrerelease ? -1 : 1;
    final maxLen = prerelease.length > other.prerelease.length ? prerelease.length : other.prerelease.length;
    for (var i = 0; i < maxLen; i++) {
      if (i >= prerelease.length) return -1;
      if (i >= other.prerelease.length) return 1;
      final a = prerelease[i];
      final b = other.prerelease[i];
      if (a == b) continue;
      final ai = int.tryParse(a);
      final bi = int.tryParse(b);
      if (ai != null && bi != null) return ai.compareTo(bi);
      if (ai != null || bi != null) return ai != null ? -1 : 1;
      return a.compareTo(b);
    }
    return 0;
  }
}

SectionKind classifySection(String category) {
  final low = category.toLowerCase();
  if (low.contains('break') || low.contains('remov') || low.contains('deprecat')) return SectionKind.breaking;
  if (low.contains('secur') || low.contains('cve') || low.contains('vuln') || low.contains('privac')) {
    return SectionKind.security;
  }
  if (low.contains('feat') || low.contains('new') || low.contains('added')) return SectionKind.features;
  if (low.contains('fix') || low.contains('bug')) return SectionKind.fixes;
  if (low.contains('perf') || low.contains('speed')) return SectionKind.performance;
  if (low.contains('improv') || low.contains('change') || low.contains('refactor') || low.contains('ui')) {
    return SectionKind.improvements;
  }
  return SectionKind.other;
}

class ChangelogSection {
  final String category;
  final List<String> items;
  const ChangelogSection(this.category, this.items);
}

class ChangelogEntry {
  final String version;
  final String date;
  final bool isPrerelease;
  final List<ChangelogSection> sections;
  const ChangelogEntry(this.version, this.date, this.isPrerelease, this.sections);
}

List<ChangelogEntry> parseChangelogMarkdown(String markdown) {
  final headerRe = RegExp(r'^#{1,2}\s+\[?v?([0-9]+(?:\.[0-9]+)*(?:-[A-Za-z0-9._-]+)?)\]?(?:.*?(\d{4}-\d{2}-\d{2}))?');
  final entries = <ChangelogEntry>[];
  String? ver;
  var date = '';
  var cat = 'Changes';
  final sections = <String, List<String>>{};

  void flush() {
    if (ver == null) return;
    final sv = SemVer.parse(ver!);
    entries.add(ChangelogEntry(
      sv.normalized,
      date,
      sv.isPrerelease,
      sections.entries.where((e) => e.value.isNotEmpty).map((e) => ChangelogSection(e.key, List.of(e.value))).toList(),
    ));
    ver = null;
    date = '';
    cat = 'Changes';
    sections.clear();
  }

  for (final raw in markdown.split('\n')) {
    final t = raw.trim();
    final m = headerRe.firstMatch(t);
    if (m != null) {
      flush();
      ver = m.group(1);
      date = m.group(2) ?? '';
      continue;
    }
    if (ver == null) continue;
    if (t.startsWith('### ')) {
      cat = t.substring(4).trim();
    } else if (t.startsWith('- ') || t.startsWith('* ')) {
      final item = t.substring(2).trim();
      if (item.isNotEmpty) {
        sections.putIfAbsent(cat, () => []).add(item);
      }
    }
  }
  flush();
  return entries;
}

abstract class UpdoraExtension {
  String get id;
  String get name => id;
  String overrideTitle(String current) => current;
}

class JsonDeclaredExtension extends UpdoraExtension {
  @override
  final String id;
  @override
  final String name;
  final String? titleOverride;
  JsonDeclaredExtension(this.id, this.name, this.titleOverride);

  @override
  String overrideTitle(String current) =>
      (titleOverride != null && titleOverride!.isNotEmpty) ? titleOverride! : current;
}

class ExtensionHost {
  final Directory? directory;
  final List<UpdoraExtension> _runtime = [];
  final List<UpdoraExtension> _disk = [];

  ExtensionHost([this.directory]);

  List<UpdoraExtension> get extensions {
    final seen = <String>{};
    return [..._runtime, ..._disk].where((e) => seen.add(e.id)).toList();
  }

  void register(UpdoraExtension ext) {
    _runtime.removeWhere((e) => e.id == ext.id);
    _runtime.add(ext);
  }

  void reload() {
    _disk.clear();
    final dir = directory;
    if (dir == null) return;
    if (!dir.existsSync()) dir.createSync(recursive: true);
    final files = dir.listSync().whereType<File>().toList()..sort((a, b) => a.path.compareTo(b.path));
    for (final file in files) {
      final low = file.path.toLowerCase();
      if (low.endsWith('.updora.json') || low.endsWith('.json')) {
        try {
          final obj = jsonDecode(file.readAsStringSync()) as Map<String, dynamic>;
          final id = (obj['id'] as String?) ?? file.uri.pathSegments.last;
          final name = (obj['name'] as String?) ?? id;
          final strings = obj['strings'] as Map<String, dynamic>?;
          _disk.add(JsonDeclaredExtension(id, name, strings?['updateAvailableTitle'] as String?));
        } catch (_) {}
      }
    }
  }
}

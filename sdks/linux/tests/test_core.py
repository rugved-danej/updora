from datetime import datetime, timezone
import json
import os
import tempfile
import unittest

import sys
sys.path.insert(0, os.path.dirname(os.path.dirname(__file__)))

import updora
from updora import ui as updora_ui


class TestUpdoraLinux(unittest.TestCase):
    def test_semver_ordering(self):
        self.assertTrue(updora.is_newer("1.2.0", "v1.0.0"))
        self.assertTrue(updora.is_newer("1.0.0", "1.0.0-alpha.1"))
        self.assertFalse(updora.is_newer("1.0.0-rc.1", "1.0.0"))
        self.assertEqual(updora.normalize_version("v2.3.4+build.1"), "2.3.4")

    def test_changelog_parser_and_filter_sections(self):
        md = """
# Changelog

## [2.1.0] (2026-12-23)

### Security
- Patched signature verification
### Breaking Changes
- Removed legacy cache path
### Features
- Added floating dock
"""
        entries = updora.parse_changelog_markdown(md)
        self.assertEqual(len(entries), 1)
        sec_only = updora.filter_entries_by_kind(entries, "security")
        self.assertEqual(len(sec_only), 1)
        self.assertEqual(len(sec_only[0].sections), 1)
        self.assertEqual(sec_only[0].sections[0].category, "Security")

    def test_relative_release_dates(self):
        now = datetime(2026, 12, 23, 8, 0, 0, tzinfo=timezone.utc)
        self.assertTrue(updora.format_release_date("2026-12-23T07:59:30Z", now=now).startswith("Just now ·"))
        self.assertTrue(updora.format_release_date("2026-12-21", now=now).startswith("2 days ago ·"))

    def test_unified_desktop_theme_tokens(self):
        self.assertEqual(updora.DESKTOP_THEMES["dark"]["background"], "#080808")
        self.assertEqual(updora.DESKTOP_THEMES["dark"]["surface"], "#111113")
        self.assertEqual(updora.DESKTOP_THEMES["light"]["background"], "#F8F9FA")
        self.assertEqual(updora.DESKTOP_THEMES["light"]["surface"], "#FFFFFF")

    def test_wavy_ring_geometry_points(self):
        pts = updora_ui.compute_wavy_ring_points(90.0, 90.0, 80.0, 0.5)
        self.assertGreater(len(pts), 40)
        self.assertEqual(updora_ui.compute_wavy_ring_points(90.0, 90.0, 80.0, 0.0), [])

    def test_extension_host_discovers_json_and_python_plugins(self):
        with tempfile.TemporaryDirectory() as tmp:
            with open(os.path.join(tmp, "custom.updora.json"), "w", encoding="utf-8") as fh:
                json.dump(
                    {
                        "id": "linux-json-ext",
                        "name": "Linux JSON Ext",
                        "version": "1.0.0",
                        "strings": {"updateAvailableTitle": "Custom Linux Update"},
                    },
                    fh,
                )
            with open(os.path.join(tmp, "hook_plugin.py"), "w", encoding="utf-8") as fh:
                fh.write(
                    "import updora\n"
                    "class PyPlugin(updora.UpdoraExtension):\n"
                    "    id = 'linux-py-ext'\n"
                    "    def on_load(self, d):\n"
                    "        self.loaded_dir = d\n"
                    "def create_extension():\n"
                    "    return PyPlugin()\n"
                )
            host = updora.UpdoraExtensionHost(tmp)
            host.reload()
            ids = [e.id for e in host.extensions]
            self.assertIn("linux-json-ext", ids)
            self.assertIn("linux-py-ext", ids)


if __name__ == "__main__":
    unittest.main()

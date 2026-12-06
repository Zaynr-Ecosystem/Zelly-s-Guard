# Copyright (c) 2026 Zar
#
# This file is part of Zelly's Guard <https://github.com/Zaynr-Ecosystem/Zelly-s-Guard>.
#
# Zelly's Guard is free software: you can redistribute it and/or modify it
# under the terms of the GNU General Public License as published by
# the Free Software Foundation, either version 3 of the License, or
# (at your option) any later version. It is distributed WITHOUT ANY
# WARRANTY. See the LICENSE file at the root of this repository.

import re
import unittest
from pathlib import Path

import yaml

REPO_ROOT = Path(__file__).resolve().parents[2]
RESOURCES = REPO_ROOT / "paper" / "src" / "main" / "resources"
JAVA_SRC = REPO_ROOT / "paper" / "src" / "main" / "java"
WIKI_DIR = REPO_ROOT.parent / "web" / "docs" / "guard"


def wiki_text():
    return "\n".join(p.read_text(encoding="utf-8") for p in sorted(WIKI_DIR.rglob("*.md")) if not p.name.endswith(".es.md"))


@unittest.skipUnless(WIKI_DIR.is_dir(), "wiki checkout not present next to the repository")
class GuardDocsConsistencyTest(unittest.TestCase):
    def test_readme_and_commands_avoid_retired_claims(self):
        stale_perm = re.compile(r"\b(?<!z)guard\.(?:admin|user|bypass|t[123]|owner|custom)\b")
        for rel in ("README.md",):
            text = (REPO_ROOT / rel).read_text(encoding="utf-8")
            self.assertNotIn("classic inventory menus", text, f"Stale GUI claim in {rel}")
            self.assertNotIn("Classic Inventory GUIs", text, f"Stale GUI claim in {rel}")
            self.assertIsNone(stale_perm.search(text), f"Stale guard.* permission in {rel}")

    def test_all_subcommands_permissions_and_modules_documented(self):
        mod_dirs = sorted(p.name for p in (RESOURCES / "modules").iterdir() if p.is_dir())
        self.assertEqual(14, len(mod_dirs))

        subcommands = set()
        for path in JAVA_SRC.rglob("*.java"):
            txt = path.read_text(encoding="utf-8", errors="ignore")
            if "Subcommand" in txt:
                m = re.search(r'public\s+String\s+name\(\)\s*\{\s*return\s+"([^"]+)"', txt)
                if m:
                    subcommands.add(m.group(1))

        perms_java = (JAVA_SRC / "dev" / "zellys" / "guard" / "Permissions.java").read_text(encoding="utf-8")
        perms = re.findall(r'"(zguard\.[a-z0-9._-]+)"', perms_java)

        cmds_doc = wiki_text()
        # prank is a hidden switch (pranks_enabled, off by default) and stays out of the public wiki.
        for sub in sorted(subcommands - {"prank"}):
            self.assertIn(f"/zg {sub}", cmds_doc, f"Subcommand /zg {sub} missing in the wiki")
        for perm in perms:
            self.assertIn(perm, cmds_doc, f"Permission {perm} missing in the wiki")

        root_cfg = yaml.safe_load((RESOURCES / "config.yml").read_text(encoding="utf-8"))
        self.assertIs(root_cfg["nexus"]["integrate_command_and_menu"], True)
        self.assertIs(root_cfg["blockprot_recommendation"], True)


if __name__ == "__main__":
    unittest.main()

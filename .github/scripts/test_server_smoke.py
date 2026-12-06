# Copyright (c) 2026 Zar
#
# This file is part of Zelly's Guard <https://github.com/Zaynr-Ecosystem/Zelly-s-Guard>.
#
# Zelly's Guard is free software: you can redistribute it and/or modify it
# under the terms of the GNU General Public License as published by
# the Free Software Foundation, either version 3 of the License, or
# (at your option) any later version. It is distributed WITHOUT ANY
# WARRANTY. See the LICENSE file at the root of this repository.

import tempfile
import unittest
from pathlib import Path

import server_smoke as smoke


class SmokeTest(unittest.TestCase):
    def test_declared_versions(self):
        text = "guardVersion=0.1.0\n# Supported on guardVersion=0.1.0: 26.1, 26.2, 26.3\n"
        self.assertEqual(smoke.declared_versions(text), ["26.1", "26.2", "26.3"])

    def test_matrix_crosses_projects_and_versions(self):
        m = smoke.matrix(["26.1", "26.2"])
        self.assertEqual(len(m["include"]), 6)
        self.assertIn({"project": "folia", "version": "26.2"}, m["include"])

    def test_parse_summary(self):
        log = "x\nGuard diagnostics finished: 12 passed, 1 failed (13 total)\n"
        self.assertEqual(smoke.parse_summary(log), (12, 1, 13))
        self.assertIsNone(smoke.parse_summary("nothing"))

    def test_parse_summary_language_independent(self):
        es_log = "[18:30:00 INFO]: [ZellysGuard] Diagnósticos de Guard finalizados: 201 superados, 0 fallidos (201 en total)\n"
        self.assertEqual(smoke.parse_summary(es_log), (201, 0, 201))
        other_log = "[18:30:00 INFO]: [ZellysGuard] Diagnostics termines: 40 reussis, 2 echoues (42 au total)\n"
        self.assertEqual(smoke.parse_summary(other_log), (40, 2, 42))
        boot_line = "[18:30:00 INFO]: [ZellysGuard] 12/12 módulos cargados en 42ms (0 desactivados, 0 fallidos)\n"
        self.assertIsNone(smoke.parse_summary(boot_line))

    def test_debug_command_uses_canonical_zg(self):
        self.assertEqual(smoke.DEBUG_COMMAND, "zg debug run")

    def test_prepare_workdir_enables_debug_and_language(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            fake_jar = root / "ZellysGuard-0.1.0-alpha.jar"
            fake_jar.write_bytes(b"jar")
            work = root / "server"
            smoke.prepare_workdir(work, fake_jar, language="es")
            debug_cfg = work / "plugins" / "ZellysGuard" / "modules" / "debug" / "config.yml"
            self.assertTrue(debug_cfg.exists())
            self.assertIn("enabled: true", debug_cfg.read_text(encoding="utf-8"))
            root_cfg = work / "plugins" / "ZellysGuard" / "config.yml"
            self.assertTrue(root_cfg.exists())
            self.assertIn('language_file: "es"', root_cfg.read_text(encoding="utf-8"))

    def test_missing_build_is_skipped(self):
        def fetch(url):
            if url.endswith("/projects/folia"):
                return {"versions": {"26": ["26.1"]}}
            raise AssertionError(url)
        self.assertIsNone(smoke.resolve("folia", "26.3", fetch))

    def test_paper_build_url(self):
        def fetch(url):
            if url.endswith("/projects/paper"):
                return {"versions": {"26": ["26.3"]}}
            return [{"id": 7, "downloads": {"server:default": {"url": "https://x/paper.jar"}}}]
        self.assertEqual(smoke.resolve("paper", "26.3", fetch), "https://x/paper.jar")


if __name__ == "__main__":
    unittest.main()
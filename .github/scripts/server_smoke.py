#!/usr/bin/env python3
# Copyright (c) 2026 Zar
#
# This file is part of Zelly's Guard <https://github.com/Zaynr-Ecosystem/Zelly-s-Guard>.
#
# Zelly's Guard is free software: you can redistribute it and/or modify it
# under the terms of the GNU General Public License as published by
# the Free Software Foundation, either version 3 of the License, or
# (at your option) any later version. It is distributed WITHOUT ANY
# WARRANTY. See the LICENSE file at the root of this repository.

import argparse
import json
import re
import subprocess
import sys
import time
import urllib.request
from pathlib import Path

FILL = "https://fill.papermc.io/v3/projects"
PURPUR = "https://api.purpurmc.org/v2/purpur"
PROJECTS = ("paper", "folia", "purpur")
DEBUG_COMMAND = "zg debug run"
SUMMARY = re.compile(
    r"(?:\[ZellysGuard\][^\n]*?|\bGuard\b[^:\n]*):\s*(\d+)\s+[^,\n]+,\s*(\d+)\s+[^(\n]+\((\d+)\s+[^)\n]+\)"
)
ANSI = re.compile(r"\x1b\[[0-9;]*m")


def fetch_json(url):
    request = urllib.request.Request(url, headers={"User-Agent": "Zellys-Guard-CI"})
    with urllib.request.urlopen(request, timeout=60) as response:
        return json.load(response)


def declared_versions(text):
    for line in text.splitlines():
        if line.strip().startswith("# Supported on guardVersion"):
            return [v.strip() for v in line.split(":", 1)[1].split(",") if v.strip()]
    return []


def matrix(versions):
    return {"include": [{"project": p, "version": v} for p in PROJECTS for v in versions]}


def parse_summary(log):
    match = SUMMARY.search(ANSI.sub("", log))
    return tuple(int(g) for g in match.groups()) if match else None


def resolve(project, version, fetch=fetch_json):
    if project == "purpur":
        if version not in fetch(PURPUR)["versions"]:
            return None
        build = fetch(f"{PURPUR}/{version}/latest")["build"]
        return f"{PURPUR}/{version}/{build}/download"
    versions = [v for group in fetch(f"{FILL}/{project}")["versions"].values() for v in group]
    if version not in versions:
        return None
    builds = fetch(f"{FILL}/{project}/versions/{version}/builds")
    return builds[0]["downloads"]["server:default"]["url"] if builds else None


def download(url, target):
    request = urllib.request.Request(url, headers={"User-Agent": "Zellys-Guard-CI"})
    with urllib.request.urlopen(request, timeout=300) as response:
        target.write_bytes(response.read())


def wait(log_file, predicate, timeout):
    end = time.time() + timeout
    while time.time() < end:
        text = log_file.read_text(encoding="utf-8", errors="replace") if log_file.exists() else ""
        if predicate(text):
            return text
        time.sleep(1)
    return None


def prepare_workdir(work, jar_path, language=None):
    work = Path(work)
    jar_path = Path(jar_path)
    (work / "plugins").mkdir(parents=True, exist_ok=True)
    (work / "plugins" / jar_path.name).write_bytes(jar_path.read_bytes())
    debug_cfg = work / "plugins" / "ZellysGuard" / "modules" / "debug" / "config.yml"
    debug_cfg.parent.mkdir(parents=True, exist_ok=True)
    debug_cfg.write_text("enabled: true\n", encoding="utf-8")
    if language:
        root_cfg = work / "plugins" / "ZellysGuard" / "config.yml"
        if root_cfg.exists():
            txt = root_cfg.read_text(encoding="utf-8")
            if re.search(r"^\s*language_file\s*:", txt, re.MULTILINE):
                txt = re.sub(r'^(\s*language_file\s*:\s*).*$', f'\\1"{language}"', txt, flags=re.MULTILINE)
            else:
                txt = f'language_file: "{language}"\n' + txt
            root_cfg.write_text(txt, encoding="utf-8")
        else:
            root_cfg.write_text(f'language_file: "{language}"\n', encoding="utf-8")
    (work / "eula.txt").write_text("eula=true\n", encoding="utf-8")
    (work / "server.properties").write_text(
        "online-mode=false\nlevel-type=minecraft\\:flat\ngenerate-structures=false\nspawn-protection=0\n", encoding="utf-8")


def main():
    parser = argparse.ArgumentParser()
    for name in ("--jar", "--project", "--version", "--java", "--workdir", "--summary"):
        parser.add_argument(name, required=True)
    parser.add_argument("--server-jar", default=None)
    parser.add_argument("--language", default=None)
    args = parser.parse_args()
    row = f"| {args.project} | {args.version} |"
    work = Path(args.workdir)
    prepare_workdir(work, args.jar, language=args.language)
    if args.server_jar:
        (work / "server.jar").write_bytes(Path(args.server_jar).read_bytes())
    else:
        url = resolve(args.project, args.version)
        if url is None:
            Path(args.summary).open("a", encoding="utf-8").write(f"{row} SKIPPED: no server build |\n")
            return 3
        download(url, work / "server.jar")
    log = work / "console.log"
    with log.open("w", encoding="utf-8") as out:
        server = subprocess.Popen([args.java, "-Xmx2G", "-jar", "server.jar", "--nogui"], cwd=work,
                                  stdin=subprocess.PIPE, stdout=out, stderr=subprocess.STDOUT, text=True)
        ready = wait(log, lambda t: "Done (" in t, 600)
        result = None
        if ready is not None:
            server.stdin.write(f"{DEBUG_COMMAND}\n")
            server.stdin.flush()
            text = wait(log, lambda t: parse_summary(t) is not None, 600)
            result = parse_summary(text) if text else None
        server.stdin.write("stop\n")
        server.stdin.flush()
        try:
            server.wait(timeout=120)
        except subprocess.TimeoutExpired:
            server.kill()
    if result is None:
        Path(args.summary).open("a", encoding="utf-8").write(f"{row} FAILED: no diagnostics summary |\n")
        return 1
    passed, failed, total = result
    state = "PASSED" if failed == 0 and total > 0 else "FAILED"
    Path(args.summary).open("a", encoding="utf-8").write(f"{row} {state}: {passed}/{total} |\n")
    return 0 if state == "PASSED" else 1


if __name__ == "__main__":
    sys.exit(main())
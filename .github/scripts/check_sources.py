# Copyright (c) 2026 Zar
#
# This file is part of Zelly's Guard <https://github.com/Zaynr-Ecosystem/Zelly-s-Guard>.
#
# Zelly's Guard is free software: you can redistribute it and/or modify it
# under the terms of the GNU General Public License as published by
# the Free Software Foundation, either version 3 of the License, or
# (at your option) any later version. It is distributed WITHOUT ANY
# WARRANTY. See the LICENSE file at the root of this repository.

import os
import re
import subprocess
import sys
from pathlib import Path

import yaml

ROOT = Path(__file__).resolve().parents[2]
LANG = ROOT / "common" / "src" / "main" / "resources" / "lang"
HEADER_LINES = ("This file is part of Zelly's Guard", "GNU General Public License")
HEADER_TYPES = {".java", ".kts", ".py", ".yml", ".properties"}
HEADER_EXEMPT = re.compile(r"^gradle/wrapper/")
TEXT_TYPES = HEADER_TYPES | {".md", ".txt"}
BANNED = {
    chr(0x2014): "em dash",
    chr(0x2013): "en dash",
    chr(0x2018): "curly single quote",
    chr(0x2019): "curly single quote",
    chr(0x201c): "curly double quote",
    chr(0x201d): "curly double quote",
}


def tracked():
    out = subprocess.run(["git", "ls-files", "-z", "--cached", "--others", "--exclude-standard"], cwd=ROOT, capture_output=True, check=True).stdout
    return [ROOT / name for name in out.decode("utf-8").split("\0") if name and (ROOT / name).is_file()]


def flatten(node, prefix=""):
    flat = {}
    for key, value in (node or {}).items():
        path = f"{prefix}.{key}" if prefix else str(key)
        if isinstance(value, dict):
            flat.update(flatten(value, path))
        else:
            flat[path] = value
    return flat


def yaml_syntax(files):
    problems = []
    for file in files:
        if file.suffix == ".yml":
            try:
                yaml.safe_load(file.read_text(encoding="utf-8"))
            except yaml.YAMLError as error:
                problems.append(f"{file.relative_to(ROOT).as_posix()}: {error}")
    return problems


def translation_parity(_):
    tables = {}
    for code in ("en", "es"):
        tables[code] = flatten(yaml.safe_load((LANG / f"translations_{code}.yml").read_text(encoding="utf-8")))
    problems = []
    for code, other in (("en", "es"), ("es", "en")):
        for key in sorted(tables[other].keys() - tables[code].keys()):
            problems.append(f"translations_{code}.yml is missing {key}")
        for key, value in sorted(tables[code].items()):
            if value is None or str(value).strip() == "":
                problems.append(f"translations_{code}.yml has a blank value for {key}")
    return problems


def typography(files):
    problems = []
    for file in files:
        if file.suffix not in TEXT_TYPES:
            continue
        for number, line in enumerate(file.read_text(encoding="utf-8").splitlines(), 1):
            for char, name in BANNED.items():
                if char in line:
                    problems.append(f"{file.relative_to(ROOT).as_posix()}:{number}: {name}")
    return problems


def license_headers(files):
    problems = []
    for file in files:
        if file.suffix not in HEADER_TYPES or HEADER_EXEMPT.search(file.relative_to(ROOT).as_posix()):
            continue
        lines = file.read_text(encoding="utf-8").splitlines()[:15]
        head = "\n".join(lines)
        if not all(line in head for line in HEADER_LINES):
            problems.append(file.relative_to(ROOT).as_posix())
            continue
        if file.suffix == ".java":
            if not lines or not lines[0].strip().startswith("/*"):
                problems.append(f"{file.relative_to(ROOT).as_posix()}: Java license header must start with /* block comment")
            elif any(line.strip().startswith("//") for line in lines[:10]):
                problems.append(f"{file.relative_to(ROOT).as_posix()}: Java license header must use /* */ block comment, not //")
    return problems


def blockprot_naming(files):
    problems = []
    pattern = re.compile(r"\bBlockProt\b(?![\s-]*Reloaded)", re.IGNORECASE)
    exempt = re.compile(
        r'de\.sean\.blockprot|getPlugin\("BlockProt"\)|class BlockProt|BlockProtSyncListener|'
        r'BlockProtLockEvent|BlockAccessMenuEvent|BlockLockOnPlaceEvent|LOCK_BLOCKPROT_|'
        r'blockprot_integration|isBlockProtPresent|blockProtPresent|blockprot-spigot|BlockProtLink|BlockProtCommand|HUB_BLOCKPROT|"blockprot"|zg blockprot|blockprot_recommendation|HELP_(USAGE|EXAMPLE)_BLOCKPROT'
    )
    for file in files:
        if file.suffix not in TEXT_TYPES or file.name == "check_sources.py" or "BlockProtLink" in file.name:
            continue
        lines = file.read_text(encoding="utf-8").splitlines()
        for number, line in enumerate(lines, 1):
            if pattern.search(line):
                stripped = line.strip()
                if (stripped.startswith("blockprot_") or stripped.startswith("blockprot:")) and ":" in stripped:
                    continue
                if number < len(lines) and lines[number].strip().startswith("Reloaded"):
                    continue
                if not exempt.search(line):
                    problems.append(f"{file.relative_to(ROOT).as_posix()}:{number}: 'BlockProt' without 'Reloaded'")
    return problems


CHECKS = (
    ("YAML syntax", yaml_syntax),
    ("Translation parity (en, es)", translation_parity),
    ("Typography", typography),
    ("License headers", license_headers),
    ("BlockProt naming", blockprot_naming),
)


def main():
    files = tracked()
    failed = False
    rows = []
    for name, check in CHECKS:
        problems = check(files)
        failed |= bool(problems)
        status = "Failed" if problems else "Passed"
        rows.append(f"| {name} | {status} | {len(problems)} |")
        print(f"[{status.upper()}] {name}")
        for problem in problems:
            print(f"  {problem}")
    summary = os.environ.get("GITHUB_STEP_SUMMARY")
    if summary:
        with open(summary, "a", encoding="utf-8") as out:
            out.write("## Source checks\n\n| Check | Status | Problems |\n| :--- | :---: | ---: |\n")
            out.write("\n".join(rows) + "\n\n")
    sys.exit(1 if failed else 0)


if __name__ == "__main__":
    main()

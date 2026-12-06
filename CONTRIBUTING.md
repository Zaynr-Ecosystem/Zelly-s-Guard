<!--
Copyright (c) 2026 Zar

This file is part of Zelly's Guard <https://github.com/Zaynr-Ecosystem/Zelly-s-Guard>.

Zelly's Guard is free software: you can redistribute it and/or modify it
under the terms of the GNU General Public License as published by
the Free Software Foundation, either version 3 of the License, or
(at your option) any later version. It is distributed WITHOUT ANY
WARRANTY. See the LICENSE file at the root of this repository.
-->
# Contributing to Zelly's Guard

[README](README.md) · [Contributing](CONTRIBUTING.md) · [Scope](SCOPE.md) · [History](HISTORY.md) · [Privacy](legal/PRIVACY.md) · [Security](SECURITY.md) · [Third-party notices](legal/THIRD_PARTY_NOTICES.md) · [License](LICENSE)

## Before contributing

Read the [README](README.md), [SCOPE.md](SCOPE.md), and the
[LICENSE](LICENSE), including its project-specific additional terms,
before opening an issue or pull request. Contributions must remain
consistent with the project scope and license.

A pull request must show that its author has actually read
CONTRIBUTING.md, the license terms in LICENSE, README.md, and
SCOPE.md, and has at least a basic working knowledge of this
repository's structure and current state. This does not need to be
extensive, but it must be real: a pull request description that is
clearly disconnected from how the project actually works will be
sent back for correction before review.

## Pull requests

Pull requests are the required path for changes that fit within the intended
scope of Zelly's Guard. This includes improvements to the core plugin,
dialog menus, planned server software support, and compatibility work that
could reasonably be integrated into this repository.

Changes should include a clear description of the problem, the proposed
solution, affected compatibility targets, and the verification performed.

Pull requests are kept small. Add what you want to add gradually,
one focused piece at a time, rather than bundling unrelated changes
into a single large pull request. A larger pull request is only
accepted when the change is genuinely one indivisible piece of work
that does not make sense split apart.

### Testing Requirements

To ensure the stability of the project, all pull requests must adhere to the following testing rules:
- Every new function/feature MUST have a corresponding test.
- Every modified function MUST have its test updated.
- Tests must verify the function is functional (not just that it compiles).
- Debug command must include self-test for new modules.

## Contribution rules

Every contribution follows all of these rules:

- The resulting code is ordered and clean, not a raw, unreviewed
  output.
- The change does not stray from, or attempt to expand, the
  project's scope.
- A changelog entry is always added to docs/, in a file named
  `x.x.x_CHANGELOG.md` for the version it belongs to, following the
  [Keep a Changelog](https://keepachangelog.com/) format and
  categories. Use [docs/0.0.0_CHANGELOG.md](docs/0.0.0_CHANGELOG.md)
  as the required template; propose the changelog entry there before
  writing the actual code change.
- Every file created starts with the required license notice header
  from [HEADER.txt](legal/HEADER.txt).
- No explanatory text, comments, or narration are added inside a
  created or modified file. Files contain pure, clean code, since
  the changelog entry and a basic reading of the code already
  explain what changed. If useful, a short note describing the
  file's own purpose and how it connects to other files may be
  placed at the end of the file, but nowhere else.
- Pull requests stay small and incremental as described above.

## Independent projects

An independent project based on Zelly's Guard is permitted only when its
primary functionality is outside the project's intended scope. Features
that could reasonably be integrated must be proposed here through an issue or
pull request instead of being maintained as a separate competing project.

Being outside the project's scope does not exempt an independent
project from the project policy on names and forks, and the
license (GPL-3.0-or-later) still applies in full. Before starting a fork or an independent project, open an
issue first to clarify the intended changes. That issue is where it
gets decided whether the work proceeds as a fork, as a pull request
against this repository, or by hand directly against this repository
if the idea has no code yet.

This is kept strict because having several forks of the same project
scattered across different places, each drifting from the others, is
considered an unnecessary and unwanted outcome for this project.

## Forks

The license allows forks. The project asks that a fork keeps the copyright and license notices, says it is a fork, links to the original repository and uses its own name and logo. See the [project policy](https://zaynr-ecosystem.github.io/policy/).

## Commercial use

The GPL allows running, selling and charging for the software as long as the source stays open under the same license. The project only asks, without binding terms, that nobody sells it as their own. See the [project policy](https://zaynr-ecosystem.github.io/policy/).

## Builds counter

Every repository keeps `build-counter.properties` in its root, tracked by git, with two counters per version:

- `compiled.<version>` grows by one with every release build, run as `.\gradlew.bat build -PreleaseBuild`. Plain builds and test runs never touch it.
- `published.<version>` grows by one every time `.\gradlew.bat recordPublish` runs, which is done right after a build is published.

A new version starts at zero because its keys do not exist yet. The numbers are written to `build-info.properties` inside the jar, to the `Build-Compiled` and `Build-Published` manifest attributes, to the boot log, and to the output of the debug command (`/zn debug`, `/zg debug`). Only Gradle writes the file; do not edit it by hand.

## Communication

Using a translator to write an issue, a pull request
description, or any other communication with this project is fine,
provided the result is clean, easy to read, and describes exactly what
is actually meant. Unedited machine output can wander from the point and
become hard to follow, so review it before submitting.

I am a native Spanish speaker and always welcome contact in Spanish,
but English or any other language is accepted without any problem; I
do my best to understand every message received, even when
communicating in another language is difficult for me.

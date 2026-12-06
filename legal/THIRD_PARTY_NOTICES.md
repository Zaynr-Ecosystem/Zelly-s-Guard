# Third-party notices: Zelly's Guard

[README](../README.md) · [Contributing](../CONTRIBUTING.md) · [Scope](../SCOPE.md) · [History](../HISTORY.md) · [Privacy](PRIVACY.md) · [Security](../SECURITY.md) · [Third-party notices](THIRD_PARTY_NOTICES.md) · [License](../LICENSE)

Each component stays under its own licence. Zelly's Guard is licensed under the terms in [LICENSE](../LICENSE), which do not replace the licence of any component listed here. Versions are the ones declared in the Gradle build.

## Included in the jar

Copyright notices and licence texts: [THIRD_PARTY_LICENSES.txt](THIRD_PARTY_LICENSES.txt).

| Component | Version | Licence | Use |
|---|---|---|---|
| [bStats](https://github.com/Bastian/bStats-Metrics) (bstats-bukkit, bstats-base) | 3.2.1 | [MIT](https://github.com/Bastian/bStats-Metrics/blob/master/LICENSE), Copyright (c) 2021 Bastian Oppermann | Anonymous statistics |

## Downloaded by the server at startup (not included)

The server downloads these from Maven Central, with the libraries they declare.

| Component | Version | Licence | Use |
|---|---|---|---|
| [HikariCP](https://github.com/brettwooldridge/HikariCP) | 6.3.0 | [Apache-2.0](https://github.com/brettwooldridge/HikariCP/blob/dev/LICENSE) | Database connection pool |
| [sqlite-jdbc](https://github.com/xerial/sqlite-jdbc) | 3.49.1.0 | [Apache-2.0](https://github.com/xerial/sqlite-jdbc/blob/master/LICENSE); the jar also carries a BSD-style licence of David Crawshaw (`LICENSE.zentus`) | SQLite storage |
| [MariaDB Connector/J](https://github.com/mariadb-corporation/mariadb-connector-j) | 3.5.11 | [LGPL-2.1-or-later](https://github.com/mariadb-corporation/mariadb-connector-j/blob/master/LICENSE) | MariaDB and MySQL storage |
| [SLF4J API](https://github.com/qos-ch/slf4j) | declared by HikariCP | [MIT](https://github.com/qos-ch/slf4j/blob/master/LICENSE.txt) | Logging interface of HikariCP |

## Provided by the server (not included)

| Component | Version | Licence | Use |
|---|---|---|---|
| [Paper API](https://github.com/PaperMC/Paper) | `26.3.build.+` | [GPL-3.0, with parts under MIT](https://github.com/PaperMC/Paper/blob/main/LICENSE.md) | Compiled against |
| [SnakeYAML](https://bitbucket.org/snakeyaml/snakeyaml) | 2.4 | [Apache-2.0](https://bitbucket.org/snakeyaml/snakeyaml/raw/master/LICENSE.txt) | Compiled against |

## Optional plugins (not included)

| Component | Version | Licence | Use |
|---|---|---|---|
| [WorldGuard](https://github.com/EngineHub/WorldGuard) | 7.0.12 | [LGPL-3.0](https://github.com/EngineHub/WorldGuard/blob/version/7.0.x/LICENSE.txt) | Compiled against |
| [WorldEdit](https://github.com/EngineHub/WorldEdit) | 7.3.0 | [GPL-3.0](https://github.com/EngineHub/WorldEdit/blob/version/7.4.x/LICENSE.txt) | Compiled against |
| [PlaceholderAPI](https://github.com/PlaceholderAPI/PlaceholderAPI) | 2.11.6 | [GPL-3.0](https://github.com/PlaceholderAPI/PlaceholderAPI/blob/master/LICENSE) | Compiled against |
| [BlockProt Reloaded](https://github.com/Zaynr-Ecosystem/BlockProt-Reloaded) API | 1.4.7, built from its source (not in this repository) | [GPL-3.0](https://github.com/Zaynr-Ecosystem/BlockProt-Reloaded/blob/main/LICENSE) | Compiled against |
| [BlueMapAPI](https://github.com/BlueMap-Minecraft/BlueMapAPI) | 2.7.2 | [MIT](https://github.com/BlueMap-Minecraft/BlueMapAPI/blob/master/LICENSE) | Compiled against |
| [squaremap API](https://github.com/jpenilla/squaremap) | 1.4.4 | [MIT](https://github.com/jpenilla/squaremap/blob/master/LICENSE) | Compiled against |
| [Dynmap Core API](https://github.com/webbukkit/dynmap) | 3.8 | [Apache-2.0](https://github.com/webbukkit/dynmap/blob/v3.0/LICENSE) | Compiled against |
| [Floodgate API](https://github.com/GeyserMC/Floodgate) | 2.2.4-SNAPSHOT | [MIT](https://github.com/GeyserMC/Floodgate/blob/master/LICENSE) | Compiled against |
| [Cumulus](https://github.com/GeyserMC/Cumulus) | 1.1.2 | [MIT](https://github.com/GeyserMC/Cumulus/blob/master/LICENSE) | Compiled against (Bedrock forms) |
| Zelly's Nexus API | built from its source (not in this repository) | same author | Compiled against |
| [LuckPerms](https://github.com/LuckPerms/LuckPerms) | any installed | [MIT](https://github.com/LuckPerms/LuckPerms/blob/master/LICENSE.txt) | Used by reflection |
| [ViaVersion](https://github.com/ViaVersion/ViaVersion) | any installed | [GPL-3.0, API under MIT](https://github.com/ViaVersion/ViaVersion/blob/master/LICENSE) | Used by reflection |

`/zg import griefprevention` reads the claim files of GriefPrevention. No GriefPrevention code is used.

## Files in this repository

| File | Licence |
|---|---|
| `item-sprites.txt` | A generated list of item and texture names read from the Minecraft client jars; it holds no images |

## Build and test tools (not included in the jar)

| Component | Version | Licence | Use |
|---|---|---|---|
| [Gradle](https://github.com/gradle/gradle) and its wrapper | 9.7.1 | [Apache-2.0](https://github.com/gradle/gradle/blob/master/LICENSE) | Build; the wrapper is in this repository |
| [Shadow](https://github.com/GradleUp/shadow) | 9.6.1 | [Apache-2.0](https://github.com/GradleUp/shadow/blob/main/LICENSE) | Packaging the jar |
| [run-paper](https://github.com/jpenilla/run-task) | 3.1.0 | [Apache-2.0](https://github.com/jpenilla/run-task/blob/master/LICENSE) | Test server |
| [JUnit](https://github.com/junit-team/junit-framework) | 6.1.3 | [EPL-2.0](https://github.com/junit-team/junit-framework/blob/main/LICENSE.md) | Tests |

## Artwork

`images/banner.png` (README banner) is a flat banner drawn in code by Zar.

Minecraft textures, fonts and lettering belong to Mojang Studios; none is used in this artwork, and the licence of this project does not cover them.

Not an official Minecraft product. Not approved by or associated with Mojang or Microsoft.

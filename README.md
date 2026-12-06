<div align="center">

<!-- BANNER: 640px wide. Replace the src below with the project banner; keep the image in this place. -->
<img src="images/banner.png" alt="Zaynr Ecosystem banner" width="640" />

# Zelly's Guard

![Version 0.1.0-alpha](https://img.shields.io/badge/version-0.1.0--alpha-blue?style=flat-square) ![Java 25](https://img.shields.io/badge/Java-25-orange?style=flat-square) ![Paper, Purpur and Folia 26.1.2 to 26.3](https://img.shields.io/badge/Paper%20%7C%20Purpur%20%7C%20Folia-26.1.2--26.3-informational?style=flat-square) ![License](https://img.shields.io/badge/license-GPL--3.0--or--later-blue?style=flat-square)

**Land protection in one modular plugin: claims, regions, protection stones, block logging, PvP rules, graves and anti-xray.**

</div>

## Features

- 13 feature modules (`antixray`, `blacklist`, `claims`, `combat`, `database`, `debug`, `graves`, `integrations`, `logging`, `pvp`, `regions`, `stones`, `updater`) plus per-world profiles.
- Golden shovel claims with trust lists, regions and protection stones.
- Block logging with lookup and rollback (on by default).
- Native Paper dialogs on Java and Floodgate forms on Bedrock.
- English and Spanish built in.
- Container locking is left to BlockProt Reloaded.

## Install

Download the jar from [Releases](https://github.com/Zaynr-Ecosystem/Zelly-s-Guard/releases), or build from source. `libs/` already holds the two compile-only APIs Guard builds against: the Zelly's Nexus API and BlockProt Reloaded 1.4.7.

Build from source with Java 25:

```bash
./gradlew :paper:shadowJar
```

```powershell
.\gradlew.bat :paper:shadowJar
```

Copy `paper/build/libs/ZellysGuard-0.1.0-alpha.jar` into the server's `plugins/` folder and restart. On first start the server downloads the database libraries.

## Quick start

Administrators:

1. Run `/zg recommended all`, then `/zg reload`.
2. Open `/zg admin` to change any setting from its menu.

Players:

1. Run `/zg claim wand` and take the golden shovel.
2. Right-click one corner, then the opposite corner, and run `/zg claim confirm`.
3. Add a friend with `/zg claim trust <player>`.

More: [wiki quick starts](https://zaynr-ecosystem.github.io/guard/).

## Commands and permissions

Everything runs under `/zg <subcommand>`; `/zg help <command>` shows arguments and an example. Players have `zguard.user` by default and operators have `zguard.admin`. Full list: [commands and permissions](https://zaynr-ecosystem.github.io/guard/commands/).

## Configuration

Files live in `plugins/ZellysGuard/`: `config.yml`, `modules/<group>/<module>/config.yml`, `lang/`, `data/`, `logs/` and `backups/`. Settings can be edited in game with `/zg config`. Switching modules or the database backend needs a restart. Reference: [configuration](https://zaynr-ecosystem.github.io/guard/configuration/).

## Integrations

| Plugin | What Guard does with it |
|---|---|
| BlockProt Reloaded | Keeps container locks consistent with claims and regions |
| Zelly's Nexus | Adds Guard to the `/zn` menu and shares language and recommended setup |
| Geyser and Floodgate | Bedrock players get forms |
| WorldGuard | No claims or stones over its regions; `/zg import worldguard` |
| GriefPrevention | `/zg import griefprevention` turns its claims into Guard claims |
| BlueMap, squaremap | Draws claims on the web map |
| LuckPerms, PlaceholderAPI | Detected at startup |

Guard sends anonymous statistics to bStats; turn them off in `plugins/bStats/config.yml`.

## Compatibility

| Server | Minecraft | Java | Status |
|---|---|---|---|
| Paper | 26.1.2 to 26.3 | 25 | Supported |
| Purpur | 26.1.2 to 26.3 | 25 | Supported |
| Folia | 26.1.2 to 26.3 | 25 | Supported (`folia-supported: true`) |
| Spigot, CraftBukkit | any | n/a | Not supported |
| Older than 26.1.2 | n/a | n/a | Not supported |

## Wiki

[English](https://zaynr-ecosystem.github.io/guard/) · [Español](https://zaynr-ecosystem.github.io/es/guard/)

## Support

Run `/zg debug all` and check the [wiki](https://zaynr-ecosystem.github.io/guard/) first. Report bugs and ideas in this repository's [issue tracker](https://github.com/Zaynr-Ecosystem/Zelly-s-Guard/issues) with the server version, plugin version and the report, without player data. You can support development through [GitHub Sponsors](https://github.com/sponsors/Zaynr-Ecosystem). Donations give nothing in return.

Publisher: Zar. Contact: vgomez89@outlook.com.

## Contributing

Read [CONTRIBUTING.md](CONTRIBUTING.md) and [SCOPE.md](SCOPE.md) before opening a pull request. `./gradlew build` must pass.

## Security

Report vulnerabilities privately as described in [SECURITY.md](SECURITY.md). What is stored and sent: [PRIVACY.md](legal/PRIVACY.md).

## License

Zelly's Guard is free software under the GNU GPL v3 (GPL-3.0-or-later); see [LICENSE](LICENSE). The names, logos and the project's requests on forks and money are in the [project policy](https://zaynr-ecosystem.github.io/policy/).

Third-party components keep their own licences: [third-party notices](legal/THIRD_PARTY_NOTICES.md) and [licence texts](legal/THIRD_PARTY_LICENSES.txt).

## Credits

Made by Zar, the author.

- Library in the jar: [bStats](https://github.com/Bastian/bStats-Metrics) by Bastian Oppermann.
- Downloaded at startup: [HikariCP](https://github.com/brettwooldridge/HikariCP), [sqlite-jdbc](https://github.com/xerial/sqlite-jdbc), [MariaDB Connector/J](https://github.com/mariadb-corporation/mariadb-connector-j).
- Built on the [Paper API](https://github.com/PaperMC/Paper). Optional integrations and their licences are in the [third-party notices](legal/THIRD_PARTY_NOTICES.md).
- Banners and icons: flat artwork drawn in code by Zar, with no Minecraft textures or lettering.

Not an official Minecraft product. Not approved by or associated with Mojang or Microsoft.

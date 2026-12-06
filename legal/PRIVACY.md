# Privacy: Zelly's Guard

[README](../README.md) · [Contributing](../CONTRIBUTING.md) · [Scope](../SCOPE.md) · [History](../HISTORY.md) · [Privacy](PRIVACY.md) · [Security](../SECURITY.md) · [Third-party notices](THIRD_PARTY_NOTICES.md) · [License](../LICENSE)

Zelly's Guard runs on a Minecraft server that someone else may operate. The **server operator** decides what is collected and for how long, and is the person to contact about your data. The author of Zelly's Guard receives no player data from your server. The outside services it contacts are listed below, each with its off switch.

## What is stored on the server

Everything is stored under `plugins/ZellysGuard/` (`guard.db`, or a MySQL or MariaDB database the operator configures).

| Data | Use |
|---|---|
| Player UUID and claim names, trust lists, claim blocks | claims, regions and protection stones |
| Player UUID and name, block, action, position and time (logging module) | lookup and rollback; purged after `retention_days` (30 by default) |
| Grave contents and position | graves module |

Guard does not collect or store IP addresses, email addresses or passwords: it has no field for them. The logging module stores chat messages and commands as typed (the commands in `track.command_redact` are stored as `<redacted>`), so an address or other personal text that someone types there is kept with that entry until it expires.

## Outside services

Guard makes these outgoing calls and no others. `/zg data network` (Admin hub > Privacy and player data > Outgoing connections) shows them with their state, and the console prints one line each at start. A source scan in the test suite fails the build when code reaches the network without an entry here.

| Call | Host | What is sent | Switch (default) |
|---|---|---|---|
| Update check | `api.github.com` | a request for the public list of releases; no player or server data | `network.update_checks` (on); the `updater` module can also be disabled; applies on `/zg reload` |
| bStats statistics | `bstats.org` | anonymous server statistics (server software and version, Java, operating system, player count) and these plugin charts: language, interface mode, Bedrock support, build channel, storage backend, enabled modules, detected integrations (plugin `35469`) | `network.metrics_enabled` (on); applies on restart; the whole server can also be switched off in `plugins/bStats/config.yml` |
| Remote database | `storage.mysql.host` | everything Guard stores, to the MySQL or MariaDB server the operator configures; no call is made with the default SQLite file | `storage.type` (`sqlite`) |
| Library download | `repo.maven.apache.org` | nothing about the server or players: Paper downloads the database drivers once and keeps them in its library cache | none; Paper's library loader runs before Guard starts |

## Your data rights

- `/zg mydata` (User menu > My data) shows what Guard stored about you, and `/zg mydata export` writes it to a file in `data/exports/` that the operator can give you. The operator can turn the export off with `privacy.export_enabled`.
- Administrators use `/zg data view <player>` and `/zg data export <player>` for any player, online or offline.
- The export holds claim names, claim blocks, the regions you own or are trusted in, the count and dates of logged actions and the count of graves. It holds no password, address or other player's data.

## Retention and deletion

- Logged actions older than `retention_days` of the logging module (30 by default) are deleted automatically; `/zg log purge t:<time>` deletes older entries on demand.
- Log files in `logs/` older than `logs.keep_days` (14 by default) and lines of `logs/data-deletions.log` older than `privacy.audit_days` (365 by default, 0 keeps them) are deleted daily; `/zg data purge` (Admin hub > Privacy and player data > Purge expired data now) does it at once and reports how many.
- Claims and trust entries stay until removed.
- `/zg data delete <player> -y` (or Admin hub > Delete player data) erases everything Guard stored about one player, online or offline: their claims and protection stones, trust entries, claim blocks and name, logged actions, graves with the items inside, anti-xray statistics, queued lock transfers and PvP switches (stored switches only while online). Each deletion is recorded with the date, who ran it and the UUID in `logs/data-deletions.log`.
- Not erased by that command: BlockProt Reloaded locks, the server's own files, Guard's `logs/` and `backups/` folders (they expire by `logs.keep_days`, `privacy.audit_days` and `backups.keep`), the files already written to `data/exports/` and the player's name inside other players' logged text.

To access or delete your data, ask the server operator.

## Questions

Write to the publisher, Zar, at vgomez89@outlook.com, without personal data in the message. Never post personal data in a public issue.

---

*Last updated: 2026-12-03.*

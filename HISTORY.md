# History: Zelly's Guard

[README](README.md) · [Contributing](CONTRIBUTING.md) · [Scope](SCOPE.md) · [History](HISTORY.md) · [Privacy](legal/PRIVACY.md) · [Security](SECURITY.md) · [Third-party notices](legal/THIRD_PARTY_NOTICES.md) · [License](LICENSE)

Modular protection, claims, regions, combat, PvP, graves, and BlockProt Reloaded integration plugin (Java 25, Minecraft 26.1 to 26.3).

This file summarizes the public milestone history of this repository.

## 2026-10-16 to 2026-11-01: Modular Runtime and Paper Dialogs Baseline

- Established 15 module configuration folders under `modules/<module>/config.yml` and SQLite storage (`guard.db`).
- Shipped Paper Dialog menus, Floodgate/Cumulus form bridge, LuckPerms integration, and BlockProt Reloaded bridge.

## 2026-11-13 to 2026-11-15: Folia Safety, SQLite Async Offload, and Module Parity

- Enforced explicit user, admin, and dialog permission checks and localized user-facing messages.
- Hardened Folia thread routing (`ThreadRouter`), offloaded SQLite log lookups off the main thread, and made `LockStorage` lazy per loaded chunk.
- Added unauthenticated player guards when paired with Zelly's Nexus, `ui/v1` dialog forwarding, BlockProt Reloaded startup menu check, and `/zg recommended` integration.
- Disabled incomplete stub modules (`antixray`, `blacklist`) by default and wired PvP default/cooldown and logging batch-size settings.

## 2026-11-17 to 2026-11-18: Zero-Alias `/zg` Commands, Dialog Hardening, and Shutdown Safety

- Removed all subcommand aliases so every command routes strictly under `/zg <subcommand>`.
- Preserved `use_dialogs: true` as a reserved configuration switch and verified Floodgate/Cumulus bridge detection on boot.
- Switched dialog callbacks to `ClickCallback.UNLIMITED_USES` with `DialogActionGuard` double-click idempotency, direct `Audience#closeDialog()`, automatic legacy config cleanup, bounded queues, and language-independent UI/smoke diagnostics.

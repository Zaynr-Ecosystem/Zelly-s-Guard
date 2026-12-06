/*
 * Copyright (c) 2026 Zar
 *
 * This file is part of Zelly's Guard <https://github.com/Zaynr-Ecosystem/Zelly-s-Guard>.
 *
 * Zelly's Guard is free software: you can redistribute it and/or modify it
 * under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version. It is distributed WITHOUT ANY
 * WARRANTY. See the LICENSE file at the root of this repository.
 */
package dev.zellys.guard.logging;

import dev.zellys.guard.text.Messages;
import dev.zellys.guard.Permissions;
import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.command.Subcommand;
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.dialog.DialogActionGuard;
import dev.zellys.guard.dialog.DialogOrigin;
import dev.zellys.guard.link.NexusLink;
import dev.zellys.guard.menu.MenuOpener;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class LogCommand implements Subcommand {
    private static final int DEFAULT_LOOKUP_LIMIT = 10;
    private static final int DEFAULT_ROLLBACK_LIMIT = 50;

    private final ZellysGuard plugin;
    private final LoggingModule overrideModule;
    private final RollbackEngine rollbackEngine = new RollbackEngine();

    public LogCommand(ZellysGuard plugin) {
        this(plugin, null);
    }

    public LogCommand(ZellysGuard plugin, LoggingModule overrideModule) {
        this.plugin = plugin;
        this.overrideModule = overrideModule;
    }

    @Override
    public String name() {
        return "log";
    }

    @Override
    public Permissions permission() {
        return Permissions.ADMIN_T1;
    }

    @Override
    public boolean playerOnly() {
        return false;
    }

    @Override
    public void run(CommandSender sender, String[] args) {
        if (sender instanceof Player player && NexusLink.shouldSkipAuth(player)) {
            NexusLink.notifyAuthRequired(plugin, player);
            return;
        }
        LoggingModule module = resolveModule();
        boolean enabled = module != null && module.isEnabled();

        if (args.length == 0) {
            if (sender instanceof Player player) {
                MenuOpener.openLoggingMenu(plugin, player, DialogOrigin.NONE);
                return;
            }
            if (!enabled) {
                Messages.send(sender, plugin.translator(), TranslationKey.LOG_UNAVAILABLE);
                return;
            }
            handleLookup(sender, new String[] {"lookup"}, module);
            return;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        if ("menu".equals(sub) && sender instanceof Player player) {
            MenuOpener.openLoggingMenu(plugin, player, DialogOrigin.NONE);
            return;
        }

        if (!enabled) {
            switch (sub) {
                case "inspect", "lookup", "rollback", "restore", "apply", "cancel", "purge" -> Messages.send(sender, plugin.translator(), TranslationKey.LOG_UNAVAILABLE);
                default -> Messages.send(sender, plugin.translator(), TranslationKey.CMD_UNKNOWN);
            }
            return;
        }

        switch (sub) {
            case "inspect" -> handleInspect(sender, args, module);
            case "lookup" -> handleLookup(sender, args, module);
            case "rollback" -> handleUndo(sender, args, module, false);
            case "restore" -> handleUndo(sender, args, module, true);
            case "apply" -> handleApply(sender, module);
            case "cancel" -> handleCancel(sender, module);
            case "purge" -> handlePurge(sender, args, module);
            default -> Messages.send(sender, plugin.translator(), TranslationKey.CMD_UNKNOWN);
        }
    }

    private void handleInspect(CommandSender sender, String[] args, LoggingModule module) {
        if (!(sender instanceof Player player)) {
            Messages.send(sender, plugin.translator(), TranslationKey.CMD_PLAYERS_ONLY);
            return;
        }
        boolean active;
        if (args.length >= 2) {
            String mode = args[1].toLowerCase(Locale.ROOT);
            if ("on".equals(mode)) {
                module.setInspecting(player.getUniqueId(), true);
                active = true;
            } else if ("off".equals(mode)) {
                module.setInspecting(player.getUniqueId(), false);
                active = false;
            } else {
                active = module.toggleInspector(player.getUniqueId());
            }
        } else {
            active = module.toggleInspector(player.getUniqueId());
        }
        Messages.send(sender, plugin.translator(), active ? TranslationKey.LOG_INSPECT_ON : TranslationKey.LOG_INSPECT_OFF);
    }

    private void handleLookup(CommandSender sender, String[] args, LoggingModule module) {
        LogDatabase.LookupFilter filter = parseFilter(sender, args, 1, DEFAULT_LOOKUP_LIMIT);
        module.runAsyncLookup(() -> {
            module.flush();
            List<LogDatabase.LogEntry> entries = module.database().lookup(filter);
            module.replyToSender(sender, () -> {
                Messages.send(sender, plugin.translator(), TranslationKey.LOG_EXECUTED);
                for (LogDatabase.LogEntry entry : entries) {
                    sender.sendMessage(Component.text(LoggingModule.formatEntry(entry)));
                }
                int page = filter.offset() / Math.max(1, filter.limit()) + 1;
                if (entries.size() >= filter.limit()) {
                    Messages.send(sender, plugin.translator(), TranslationKey.LOG_PAGE_MORE, page, page + 1);
                } else if (page > 1 || !entries.isEmpty()) {
                    Messages.send(sender, plugin.translator(), TranslationKey.LOG_PAGE_LAST, page);
                }
            });
        });
    }

    private void handleUndo(CommandSender sender, String[] args, LoggingModule module, boolean restore) {
        boolean preview = java.util.Arrays.stream(args).anyMatch("#preview"::equalsIgnoreCase);
        if (preview && !(sender instanceof Player)) {
            Messages.send(sender, plugin.translator(), TranslationKey.CMD_PLAYERS_ONLY);
            return;
        }
        java.util.UUID actorId = sender instanceof Player p ? p.getUniqueId() : null;
        if (actorId != null && !DialogActionGuard.tryAcquire(actorId, "log_rollback")) {
            return;
        }
        try {
            LogDatabase.LookupFilter filter = parseFilter(sender, args, 1,
                    plugin != null && plugin.guardConfig() != null ? plugin.guardConfig().loggingRollbackLimit() : DEFAULT_ROLLBACK_LIMIT);
            World world = sender instanceof Player p ? p.getWorld() : null;
            module.runAsyncLookup(() -> {
                try {
                    module.flush();
                    List<RollbackEngine.Change> changes = rollbackEngine.plan(module.database(), filter, world, restore);
                    if (preview && sender instanceof Player player) {
                        module.setPendingPreview(player.getUniqueId(), new LoggingModule.PendingPreview(changes, restore));
                        rollbackEngine.preview(plugin, player, changes, true);
                        module.replyToSender(sender, () -> Messages.send(sender, 
                                plugin.translator(), TranslationKey.LOG_PREVIEW_READY, changes.size()));
                        return;
                    }
                    int applied = rollbackEngine.apply(plugin, module.database(), changes, restore);
                    module.replyToSender(sender, () -> Messages.send(sender, plugin.translator(), restore ? TranslationKey.LOG_RESTORE_DONE : TranslationKey.LOG_ROLLBACK_DONE, applied));
                } finally {
                    if (actorId != null) {
                        DialogActionGuard.release(actorId, "log_rollback");
                    }
                }
            });
        } catch (RuntimeException | Error e) {
            if (actorId != null) {
                DialogActionGuard.release(actorId, "log_rollback");
            }
            throw e;
        }
    }

    private void handleApply(CommandSender sender, LoggingModule module) {
        if (!(sender instanceof Player player)) {
            Messages.send(sender, plugin.translator(), TranslationKey.CMD_PLAYERS_ONLY);
            return;
        }
        LoggingModule.PendingPreview pending = module.takePendingPreview(player.getUniqueId());
        if (pending == null) {
            Messages.send(sender, plugin.translator(), TranslationKey.LOG_PREVIEW_NONE);
            return;
        }
        module.runAsyncLookup(() -> {
            int applied = rollbackEngine.apply(plugin, module.database(), pending.changes(), pending.restore());
            module.replyToSender(sender, () -> Messages.send(sender, plugin.translator(), pending.restore() ? TranslationKey.LOG_RESTORE_DONE : TranslationKey.LOG_ROLLBACK_DONE, applied));
        });
    }

    private void handleCancel(CommandSender sender, LoggingModule module) {
        if (!(sender instanceof Player player)) {
            Messages.send(sender, plugin.translator(), TranslationKey.CMD_PLAYERS_ONLY);
            return;
        }
        LoggingModule.PendingPreview pending = module.takePendingPreview(player.getUniqueId());
        if (pending == null) {
            Messages.send(sender, plugin.translator(), TranslationKey.LOG_PREVIEW_NONE);
            return;
        }
        rollbackEngine.preview(plugin, player, pending.changes(), false);
        Messages.send(sender, plugin.translator(), TranslationKey.LOG_PREVIEW_CANCELLED);
    }

    private void handlePurge(CommandSender sender, String[] args, LoggingModule module) {
        if (!Permissions.ADMIN_T3.has(sender, plugin)) {
            Messages.send(sender, plugin.translator(), TranslationKey.CMD_NO_PERMISSION);
            return;
        }
        long duration = args.length >= 2 && args[1].toLowerCase(Locale.ROOT).startsWith("t:")
                ? parseDurationMillis(args[1].substring(2)) : 0L;
        if (duration <= 0L) {
            Messages.send(sender, plugin.translator(), TranslationKey.CMD_USAGE, "/zg log purge t:<time>");
            return;
        }
        long cutoff = System.currentTimeMillis() - duration;
        module.runAsyncLookup(() -> {
            module.flush();
            int removed = module.database().purgeOlderThan(cutoff);
            module.replyToSender(sender, () -> Messages.send(sender, 
                    plugin.translator(), TranslationKey.LOG_PURGE_DONE, removed));
        });
    }

    static LogDatabase.LookupFilter parseFilter(CommandSender sender, String[] args, int startIndex, int defaultLimit) {
        String actor = null;
        long sinceMillis = 0L;
        Integer radius = null;
        String action = null;
        int page = 1;

        for (int i = startIndex; i < args.length; i++) {
            String token = args[i];
            if (token == null || token.isBlank()) {
                continue;
            }
            String lower = token.toLowerCase(Locale.ROOT);
            if (lower.startsWith("u:")) {
                String value = token.substring(2).trim();
                if (!value.isEmpty()) {
                    actor = value;
                }
            } else if (lower.startsWith("t:")) {
                long duration = parseDurationMillis(token.substring(2));
                if (duration > 0L) {
                    sinceMillis = System.currentTimeMillis() - duration;
                }
            } else if (lower.startsWith("r:")) {
                try {
                    int parsed = Integer.parseInt(token.substring(2).trim());
                    if (parsed >= 0) {
                        radius = parsed;
                    }
                } catch (NumberFormatException ignored) {
                }
            } else if (lower.startsWith("p:")) {
                try {
                    page = Math.max(1, Integer.parseInt(token.substring(2).trim()));
                } catch (NumberFormatException invalidPage) {
                    page = 1;
                }
            } else if (lower.startsWith("a:")) {
                String value = token.substring(2).trim();
                if (!value.isEmpty()) {
                    action = value;
                }
            } else if (!token.contains(":") && actor == null) {
                actor = token;
            }
        }

        String worldName = null;
        Integer cx = null;
        Integer cy = null;
        Integer cz = null;
        if (radius != null && sender instanceof Player player) {
            Location loc = player.getLocation();
            if (loc != null) {
                worldName = loc.getWorld() != null ? loc.getWorld().getName()
                        : (player.getWorld() != null ? player.getWorld().getName() : null);
                cx = loc.getBlockX();
                cy = loc.getBlockY();
                cz = loc.getBlockZ();
            }
        }

        return new LogDatabase.LookupFilter(actor, sinceMillis, worldName, cx, cy, cz, radius, action, defaultLimit, (page - 1) * defaultLimit);
    }

    static long parseDurationMillis(String raw) {
        if (raw == null || raw.isBlank()) {
            return 0L;
        }
        String trimmed = raw.trim().toLowerCase(Locale.ROOT);
        char unit = trimmed.charAt(trimmed.length() - 1);
        long multiplier;
        String numPart;
        if (Character.isLetter(unit)) {
            numPart = trimmed.substring(0, trimmed.length() - 1);
            multiplier = switch (unit) {
                case 's' -> 1000L;
                case 'm' -> 60_000L;
                case 'h' -> 3_600_000L;
                case 'd' -> 86_400_000L;
                case 'w' -> 604_800_000L;
                default -> 0L;
            };
        } else {
            numPart = trimmed;
            multiplier = 60_000L;
        }
        if (multiplier == 0L || numPart.isEmpty()) {
            return 0L;
        }
        try {
            long value = Long.parseLong(numPart);
            return value > 0L ? value * multiplier : 0L;
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    private LoggingModule resolveModule() {
        if (overrideModule != null) {
            return overrideModule;
        }
        return plugin != null ? plugin.loggingModule() : null;
    }

    @Override
    public List<String> complete(CommandSender sender, String[] args) {
        if (args.length == 1) {
            List<String> options = Permissions.ADMIN_T3.has(sender, plugin)
                    ? List.of("apply", "cancel", "inspect", "lookup", "menu", "purge", "restore", "rollback")
                    : List.of("apply", "cancel", "inspect", "lookup", "menu", "restore", "rollback");
            return options.stream()
                    .filter(s -> s.startsWith(args[0].toLowerCase(Locale.ROOT)))
                    .toList();
        }
        if (args.length == 2) {
            String sub = args[0].toLowerCase(Locale.ROOT);
            String prefix = args[1].toLowerCase(Locale.ROOT);
            if ("inspect".equals(sub)) {
                return List.of("on", "off").stream().filter(s -> s.startsWith(prefix)).toList();
            }
            if ("purge".equals(sub)) {
                return List.of("t:30d", "t:7d").stream().filter(s -> s.startsWith(prefix)).toList();
            }
            if ("lookup".equals(sub) || "rollback".equals(sub) || "restore".equals(sub)) {
                List<String> suggestions = new ArrayList<>(List.of("u:", "t:", "r:", "a:", "p:"));
                if (!"lookup".equals(sub)) {
                    suggestions.add("#preview");
                }
                if (org.bukkit.Bukkit.getServer() != null) {
                    for (Player p : org.bukkit.Bukkit.getOnlinePlayers()) {
                        suggestions.add(p.getName());
                    }
                }
                return suggestions.stream().filter(s -> s.toLowerCase(Locale.ROOT).startsWith(prefix)).toList();
            }
        }
        if (args.length > 2) {
            String sub = args[0].toLowerCase(Locale.ROOT);
            if ("lookup".equals(sub) || "rollback".equals(sub) || "restore".equals(sub)) {
                String prefix = args[args.length - 1].toLowerCase(Locale.ROOT);
                List<String> options = "lookup".equals(sub) ? List.of("u:", "t:", "r:", "a:", "p:") : List.of("u:", "t:", "r:", "a:", "#preview");
                return options.stream().filter(s -> s.startsWith(prefix)).toList();
            }
        }
        return List.of();
    }
}

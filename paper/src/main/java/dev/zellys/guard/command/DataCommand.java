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
package dev.zellys.guard.command;

import dev.zellys.guard.Permissions;
import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.network.NetworkReport;
import dev.zellys.guard.player.PlayerDataEraser;
import dev.zellys.guard.privacy.PlayerDataExport;
import dev.zellys.guard.privacy.Retention;
import dev.zellys.guard.text.Messages;
import dev.zellys.guard.thread.ThreadRouter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public final class DataCommand implements Subcommand {
    private static final String CONFIRM = "-y";

    private final ZellysGuard plugin;

    public DataCommand(ZellysGuard plugin) {
        this.plugin = plugin;
    }

    @Override
    public String name() {
        return "data";
    }

    @Override
    public Permissions permission() {
        return Permissions.ADMIN_OWNER;
    }

    @Override
    public boolean playerOnly() {
        return false;
    }

    @Override
    public void run(CommandSender sender, String[] args) {
        if (!Permissions.ADMIN_OWNER.has(sender, plugin)) {
            send(sender, TranslationKey.CMD_NO_PERMISSION);
            return;
        }
        if (args.length == 0 && sender instanceof Player player) {
            dev.zellys.guard.dialog.PrivacyDialog.show(plugin, player, dev.zellys.guard.dialog.DialogOrigin.NONE);
            return;
        }
        if (args.length == 1 && args[0].equalsIgnoreCase("network")) {
            NetworkReport.send(plugin, sender);
            return;
        }
        if (args.length == 1 && args[0].equalsIgnoreCase("purge")) {
            Retention.Result result = Retention.run(plugin);
            send(sender, TranslationKey.DATA_PURGED, result.logFiles(), result.auditLines());
            return;
        }
        if (args.length > 0 && (args[0].equalsIgnoreCase("view") || args[0].equalsIgnoreCase("export"))) {
            if (args.length != 2) {
                send(sender, TranslationKey.DATA_USAGE);
                return;
            }
            lookup(sender, args[1], (id, name) -> report(sender, id, name, args[0].equalsIgnoreCase("export")));
            return;
        }
        if (args.length < 2 || args.length > 3 || !args[0].equalsIgnoreCase("delete")) {
            send(sender, TranslationKey.DATA_USAGE);
            return;
        }
        String target = args[1];
        if (args.length < 3 || !args[2].equalsIgnoreCase(CONFIRM)) {
            send(sender, TranslationKey.DATA_DELETE_HINT, target, "/zg data delete " + target + " " + CONFIRM);
            return;
        }
        lookup(sender, target, (id, name) -> erase(sender, id, name));
    }

    private void lookup(CommandSender sender, String target, java.util.function.BiConsumer<UUID, String> then) {
        UUID known = knownId(target);
        if (known != null) {
            then.accept(known, plugin.getServer().getOfflinePlayer(known).getName());
            return;
        }
        plugin.database().query(connection -> PlayerDataEraser.findStored(connection, target))
                .whenComplete((found, failed) -> ThreadRouter.global(plugin, () -> {
                    if (failed != null) {
                        failed(sender, failed);
                    } else if (found == null) {
                        send(sender, TranslationKey.DATA_UNKNOWN_PLAYER, target);
                    } else {
                        then.accept(found, target);
                    }
                }));
    }

    private void report(CommandSender sender, UUID id, String name, boolean export) {
        if (export && !plugin.guardConfig().flagAt("privacy.export_enabled", true)) {
            send(sender, TranslationKey.DATA_EXPORT_DISABLED);
            return;
        }
        PlayerDataExport.collect(plugin, id, name).whenComplete((data, failed) -> {
            if (failed != null) {
                failed(sender, failed);
                return;
            }
            ThreadRouter.owner(plugin, sender, () -> {
                if (!export) {
                    MyDataCommand.show(plugin, sender, data);
                    return;
                }
                try {
                    Path file = PlayerDataExport.write(plugin.getDataFolder().toPath(), data);
                    send(sender, TranslationKey.DATA_EXPORTED, name == null ? id : name,
                            plugin.getDataFolder().toPath().relativize(file));
                } catch (IOException failedWrite) {
                    failed(sender, failedWrite);
                }
            });
        });
    }

    private UUID knownId(String target) {
        Player online = plugin.getServer().getPlayerExact(target);
        if (online != null) {
            return online.getUniqueId();
        }
        try {
            return UUID.fromString(target);
        } catch (IllegalArgumentException notAnId) {
            OfflinePlayer cached = plugin.getServer().getOfflinePlayerIfCached(target);
            return cached == null ? null : cached.getUniqueId();
        }
    }

    private void erase(CommandSender sender, UUID id, String name) {
        ThreadRouter.global(plugin, () -> {
            try {
                PlayerDataEraser.Report report = PlayerDataEraser.erase(plugin, id, name);
                audit(plugin.getDataFolder().toPath(), sender.getName(), id, report);
                plugin.getLogger().info(plugin.translator().get(TranslationKey.DATA_AUDIT, sender.getName(), id));
                ThreadRouter.owner(plugin, sender, () -> send(sender, TranslationKey.DATA_DELETED,
                        name == null ? id : name, report.claimsRemoved(), report.regionsEdited(), report.graves()));
            } catch (SQLException | IOException | RuntimeException failed) {
                failed(sender, failed);
            }
        });
    }

    static void audit(Path dataFolder, String actor, UUID id, PlayerDataEraser.Report report) throws IOException {
        Path file = dataFolder.resolve("logs").resolve("data-deletions.log");
        Files.createDirectories(file.getParent());
        Files.writeString(file, Instant.now() + " actor=" + actor + " player=" + id + " claims_removed="
                        + report.claimsRemoved() + " regions_edited=" + report.regionsEdited() + " graves="
                        + report.graves() + System.lineSeparator(),
                StandardOpenOption.CREATE, StandardOpenOption.APPEND);
    }

    private void failed(CommandSender sender, Throwable cause) {
        plugin.getLogger().log(Level.WARNING, plugin.translator().get(TranslationKey.DATA_FAILED), cause);
        ThreadRouter.owner(plugin, sender, () -> send(sender, TranslationKey.DATA_FAILED));
    }

    private void send(CommandSender sender, TranslationKey key, Object... args) {
        Messages.send(sender, plugin.translator(), key, args);
    }

    @Override
    public List<String> complete(CommandSender sender, String[] args) {
        String typed = args.length == 0 ? "" : args[args.length - 1].toLowerCase(Locale.ROOT);
        List<String> options = switch (args.length) {
            case 0, 1 -> List.of("view", "export", "delete", "network", "purge");
            case 2 -> args[0].equalsIgnoreCase("network") || args[0].equalsIgnoreCase("purge") ? List.<String>of() : Bukkit.getServer() == null ? List.of()
                    : Bukkit.getOnlinePlayers().stream().map(Player::getName).toList();
            case 3 -> args[0].equalsIgnoreCase("delete") ? List.of(CONFIRM) : List.<String>of();
            default -> List.of();
        };
        return options.stream().filter(option -> option.toLowerCase(Locale.ROOT).startsWith(typed)).toList();
    }
}

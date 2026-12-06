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

import dev.zellys.guard.thread.ThreadRouter;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.block.BlockState;
import org.bukkit.block.Container;
import org.bukkit.block.Sign;
import org.bukkit.block.sign.Side;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

public class RollbackEngine {
    public record Change(LogDatabase.LogEntry source, World world, int x, int y, int z,
                         String block, ItemStack item, boolean addItem, org.bukkit.entity.EntityType entity, String signText) {}

    public List<Change> plan(LogDatabase database, LogDatabase.LookupFilter filter, World fallbackWorld, boolean restore) {
        List<Change> changes = new ArrayList<>();
        if (database == null) {
            return changes;
        }
        for (LogDatabase.LogEntry entry : database.lookupForUndo(filter, restore)) {
            World world = resolveWorld(entry.world(), fallbackWorld);
            if (world == null) {
                continue;
            }
            Change change = switch (entry.action()) {
                case "break" -> restore ? block(entry, world, air()) : withSignText(block(entry, world, stored(entry)), database);
                case "place" -> block(entry, world, restore ? stored(entry) : air());
                case "container-add" -> item(entry, world, restore);
                case "container-remove" -> item(entry, world, !restore);
                case "kill" -> restore ? null : respawn(entry, world);
                default -> null;
            };
            if (change != null) {
                changes.add(change);
            }
        }
        return changes;
    }

    public int apply(Plugin plugin, LogDatabase database, List<Change> changes, boolean restore) {
        if (plugin != null && plugin.getServer() != null) {
            Server server = plugin.getServer();
            for (Change change : changes) {
                Location loc = new Location(change.world(), change.x(), change.y(), change.z());
                ThreadRouter.region(plugin, loc, () -> applyOne(server, change));
            }
        }
        List<LogDatabase.LogEntry> sources = changes.stream().map(Change::source).toList();
        database.markRolledBack(sources, !restore);
        return changes.size();
    }

    private static void applyOne(Server server, Change change) {
        World world = change.world();
        if (change.entity() != null) {
            world.spawnEntity(new Location(world, change.x() + 0.5, change.y(), change.z() + 0.5), change.entity());
            return;
        }
        if (change.block() != null) {
            BlockData data = blockData(server, change.block());
            if (data != null) {
                world.getBlockAt(change.x(), change.y(), change.z()).setBlockData(data, false);
                if (change.signText() != null && world.getBlockAt(change.x(), change.y(), change.z()).getState(false) instanceof Sign sign) {
                    String[] lines = change.signText().split(" \\| ", -1);
                    for (int i = 0; i < Math.min(4, lines.length); i++) {
                        sign.getSide(Side.FRONT).line(i, net.kyori.adventure.text.Component.text(lines[i]));
                    }
                    sign.update(true, false);
                }
            }
            return;
        }
        BlockState state = world.getBlockAt(change.x(), change.y(), change.z()).getState(false);
        if (!(state instanceof Container container) || change.item() == null) {
            return;
        }
        if (change.addItem()) {
            container.getInventory().addItem(change.item().clone());
        } else {
            container.getInventory().removeItem(change.item().clone());
        }
    }

    public void preview(Plugin plugin, Player player, List<Change> changes, boolean show) {
        ThreadRouter.owner(plugin, player, () -> {
            for (Change change : changes) {
                if (change.block() == null || !player.getWorld().getName().equals(change.world().getName())) {
                    continue;
                }
                Location loc = new Location(player.getWorld(), change.x(), change.y(), change.z());
                BlockData data = show ? blockData(plugin.getServer(), change.block()) : player.getWorld().getBlockAt(loc).getBlockData();
                if (data != null) {
                    player.sendBlockChange(loc, data);
                }
            }
        });
    }

    private static Change block(LogDatabase.LogEntry entry, World world, String data) {
        return data == null ? null : new Change(entry, world, entry.x(), entry.y(), entry.z(), data, null, false, null, null);
    }

    static Change withSignText(Change change, LogDatabase database) {
        LogDatabase.LogEntry entry = change == null ? null : change.source();
        if (entry == null || entry.material() == null || !entry.material().endsWith("SIGN")) {
            return change;
        }
        String text = database.lookupAt(entry.world(), entry.x(), entry.y(), entry.z(), 50).stream()
                .filter(row -> "sign".equals(row.action()) && row.createdAt() <= entry.createdAt())
                .map(LogDatabase.LogEntry::details)
                .findFirst().orElse(null);
        return text == null ? change : new Change(entry, change.world(), change.x(), change.y(), change.z(), change.block(),
                null, false, null, text);
    }

    private static Change item(LogDatabase.LogEntry entry, World world, boolean add) {
        ItemStack stack = decodeItem(entry.details());
        return stack == null ? null : new Change(entry, world, entry.x(), entry.y(), entry.z(), null, stack, add, null, null);
    }

    private static Change respawn(LogDatabase.LogEntry entry, World world) {
        org.bukkit.entity.EntityType type;
        try {
            type = org.bukkit.entity.EntityType.valueOf(entry.material());
        } catch (IllegalArgumentException unknownType) {
            return null;
        }
        if (type == org.bukkit.entity.EntityType.PLAYER || !type.isSpawnable() || !type.isAlive()) {
            return null;
        }
        return new Change(entry, world, entry.x(), entry.y(), entry.z(), null, null, false, type, null);
    }

    private static String air() {
        return "minecraft:air";
    }

    static String stored(LogDatabase.LogEntry entry) {
        String details = entry.details();
        if (details != null && details.startsWith("minecraft:")) {
            return details;
        }
        Material material = Material.matchMaterial(entry.material());
        return material != null ? "minecraft:" + material.name().toLowerCase(java.util.Locale.ROOT) : null;
    }

    static BlockData blockData(Server server, String text) {
        try {
            return server.createBlockData(text);
        } catch (IllegalArgumentException invalid) {
            int state = text.indexOf('[');
            Material material = Material.matchMaterial(state > 0 ? text.substring(0, state) : text);
            return material != null && material.isBlock() ? server.createBlockData(material) : null;
        }
    }

    public static String encodeItem(ItemStack item, int amount) {
        return amount + ":" + Base64.getEncoder().encodeToString(item.asOne().serializeAsBytes());
    }

    static ItemStack decodeItem(String details) {
        if (details == null) {
            return null;
        }
        int split = details.indexOf(':');
        if (split <= 0) {
            return null;
        }
        try {
            int amount = Integer.parseInt(details.substring(0, split));
            ItemStack stack = ItemStack.deserializeBytes(Base64.getDecoder().decode(details.substring(split + 1)));
            stack.setAmount(amount);
            return stack;
        } catch (IllegalArgumentException invalid) {
            return null;
        }
    }

    private static World resolveWorld(String worldName, World fallbackWorld) {
        if (fallbackWorld != null && (worldName == null || worldName.equals(fallbackWorld.getName()))) {
            return fallbackWorld;
        }
        if (worldName != null && Bukkit.getServer() != null) {
            World resolved = Bukkit.getWorld(worldName);
            if (resolved != null) {
                return resolved;
            }
        }
        return fallbackWorld;
    }
}

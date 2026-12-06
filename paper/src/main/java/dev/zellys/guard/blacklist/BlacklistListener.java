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
package dev.zellys.guard.blacklist;

import dev.zellys.guard.text.Messages;
import dev.zellys.guard.Permissions;
import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.common.translation.TranslationKey;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import net.kyori.adventure.text.Component;

public class BlacklistListener implements Listener {
    private final ZellysGuard plugin;
    private final BlacklistSchema schema;

    public BlacklistListener(ZellysGuard plugin, BlacklistSchema schema) {
        this.plugin = plugin;
        this.schema = schema;
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        if (denied(event.getPlayer(), event.getBlockPlaced().getType(), event.getBlockPlaced().getLocation())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onUse(PlayerInteractEvent event) {
        if (event.getItem() == null || (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK)) {
            return;
        }
        Location at = event.getClickedBlock() != null ? event.getClickedBlock().getLocation() : event.getPlayer().getLocation();
        if (denied(event.getPlayer(), event.getItem().getType(), at)) {
            event.setCancelled(true);
        }
    }

    boolean denied(Player player, Material material, Location at) {
        if (!schema.isDenied(material) || player.hasPermission(Permissions.BYPASS.node())) {
            return false;
        }
        Messages.send(player, plugin.translator(), TranslationKey.BLACKLIST_DENIED, material.name());
        if (schema.notifyAdmins) {
            String where = at.getWorld().getName() + " " + at.getBlockX() + "," + at.getBlockY() + "," + at.getBlockZ();
            Component alert = Component.text(plugin.translator().get(TranslationKey.BLACKLIST_ALERT, player.getName(), material.name(), where));
            for (Player staff : Bukkit.getOnlinePlayers()) {
                if (staff != player && Permissions.ADMIN_T1.has(staff, plugin)) {
                    staff.sendMessage(alert);
                }
            }
        }
        return true;
    }
}

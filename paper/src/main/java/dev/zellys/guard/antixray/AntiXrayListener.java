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
package dev.zellys.guard.antixray;

import dev.zellys.guard.Permissions;
import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.common.translation.TranslationKey;
import java.util.EnumSet;
import java.util.Set;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;

public class AntiXrayListener implements Listener {
    static final Set<Material> STONE = EnumSet.of(Material.STONE, Material.DEEPSLATE, Material.NETHERRACK, Material.TUFF,
            Material.ANDESITE, Material.DIORITE, Material.GRANITE, Material.BASALT, Material.BLACKSTONE);

    private final ZellysGuard plugin;
    private final AntiXrayModule module;

    public AntiXrayListener(ZellysGuard plugin, AntiXrayModule module) {
        this.plugin = plugin;
        this.module = module;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        if (player.getGameMode() != GameMode.SURVIVAL || player.hasPermission(Permissions.BYPASS.node())) {
            return;
        }
        Block block = event.getBlock();
        boolean ore = module.trackedOres().contains(block.getType());
        if (!ore && !STONE.contains(block.getType())) {
            return;
        }
        long now = System.currentTimeMillis();
        long window = module.windowMillis();
        SuspicionModel model = module.model();
        model.record(player.getUniqueId(), player.getName(), block.getWorld().getName(),
                block.getX(), block.getY(), block.getZ(), ore, now, window);
        if (!ore || !module.alertStaff()) {
            return;
        }
        SuspicionModel.Stats stats = model.stats(player.getUniqueId(), now, window);
        if (model.shouldAlert(player.getUniqueId(), stats, module.threshold(), module.minVeins(), now, window)) {
            Component alert = Component.text(plugin.translator().get(TranslationKey.ANTIXRAY_ALERT,
                    player.getName(), stats.veins(), stats.stone(), window / 60_000L));
            for (Player staff : Bukkit.getOnlinePlayers()) {
                if (Permissions.ADMIN_T1.has(staff, plugin)) {
                    staff.sendMessage(alert);
                }
            }
            plugin.getLogger().info(plugin.translator().get(TranslationKey.ANTIXRAY_ALERT,
                    player.getName(), stats.veins(), stats.stone(), window / 60_000L));
        }
    }
}

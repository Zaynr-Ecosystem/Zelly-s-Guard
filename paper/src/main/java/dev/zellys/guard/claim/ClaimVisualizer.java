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
package dev.zellys.guard.claim;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

public class ClaimVisualizer implements Listener {
    private record VisualizedBlock(Location location, BlockData originalData) {
    }

    private final Map<UUID, List<VisualizedBlock>> visualizedBlocks = new ConcurrentHashMap<>();
    private final java.util.function.Supplier<String> cornerParticle;
    private final java.util.function.Supplier<Material> toolMaterial;

    public ClaimVisualizer() {
        this(null);
    }

    public ClaimVisualizer(java.util.function.Supplier<String> cornerParticle) {
        this(cornerParticle, () -> Material.GOLDEN_SHOVEL);
    }

    public ClaimVisualizer(java.util.function.Supplier<String> cornerParticle, java.util.function.Supplier<Material> toolMaterial) {
        this.cornerParticle = cornerParticle;
        this.toolMaterial = toolMaterial;
    }

    public void visualizePoint(Player player, Location loc) {
        BlockData original = loc.getWorld() != null ? loc.getBlock().getBlockData() : Material.AIR.createBlockData();
        player.sendBlockChange(loc, Material.GOLD_BLOCK.createBlockData());
        if (cornerParticle != null) {
            player.spawnParticle(dev.zellys.guard.region.RegionOutline.particle(cornerParticle.get(), org.bukkit.Particle.HAPPY_VILLAGER),
                    loc.clone().add(0.5, 1.2, 0.5), 12, 0.3, 0.3, 0.3, 0);
        }
        visualizedBlocks.computeIfAbsent(player.getUniqueId(), k -> new CopyOnWriteArrayList<>())
                .add(new VisualizedBlock(loc.clone(), original));
    }

    public void clearVisualization(Player player) {
        if (player == null) {
            return;
        }
        List<VisualizedBlock> locs = visualizedBlocks.remove(player.getUniqueId());
        if (locs != null) {
            for (VisualizedBlock entry : locs) {
                player.sendBlockChange(entry.location(), entry.originalData());
            }
        }
    }

    public void clearAll() {
        visualizedBlocks.clear();
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        clearVisualization(event.getPlayer());
    }

    @EventHandler
    public void onItemSwitch(PlayerItemHeldEvent event) {
        Player player = event.getPlayer();
        ItemStack newItem = player.getInventory().getItem(event.getNewSlot());
        
        if (newItem == null || newItem.getType() != toolMaterial.get()) {
            clearVisualization(player);
        }
    }
}

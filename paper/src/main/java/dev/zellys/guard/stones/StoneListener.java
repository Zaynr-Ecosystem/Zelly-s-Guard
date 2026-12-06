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
package dev.zellys.guard.stones;

import dev.zellys.guard.text.Messages;
import dev.zellys.guard.Permissions;
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.common.translation.Translator;
import dev.zellys.guard.link.NexusLink;
import dev.zellys.guard.region.Region;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;
import org.bukkit.GameMode;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.inventory.ItemStack;

public class StoneListener implements Listener {
    private final StoneManager manager;
    private final Supplier<Translator> translator;
    private final Function<ItemStack, String> tagOf;
    private final Function<StoneTier, ItemStack> itemOf;

    public StoneListener(StoneManager manager, Supplier<Translator> translator) {
        this(manager, translator, StoneItems::tierOf, tier -> StoneItems.create(translator.get(), tier, 1));
    }

    StoneListener(StoneManager manager, Supplier<Translator> translator, Function<ItemStack, String> tagOf,
            Function<StoneTier, ItemStack> itemOf) {
        this.manager = manager;
        this.translator = translator;
        this.tagOf = tagOf;
        this.itemOf = itemOf;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        if (NexusLink.shouldSkipAuth(event.getPlayer())) {
            return;
        }
        Block block = event.getBlockPlaced();
        StoneManager.Placement placement = manager.placement(tagOf.apply(event.getItemInHand()), block.getType());
        Player player = event.getPlayer();
        if (placement.unknown()) {
            event.setCancelled(true);
            Messages.send(player, translator.get(), Messages.Tone.ERROR, TranslationKey.STONE_UNKNOWN_TIER);
            return;
        }
        if (placement.tier() == null) {
            return;
        }
        switch (manager.create(player, block, placement.tier())) {
            case CREATED -> send(player, TranslationKey.STONE_CREATED);
            case OVERLAP -> {
                event.setCancelled(true);
                send(player, TranslationKey.STONE_OVERLAP);
            }
            case LIMIT -> {
                event.setCancelled(true);
                send(player, TranslationKey.STONE_LIMIT, manager.maxPerPlayer());
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        if (NexusLink.shouldSkipAuth(event.getPlayer())) {
            return;
        }
        Block block = event.getBlock();
        Region region = manager.regionAt(block);
        if (region == null) {
            return;
        }
        Player player = event.getPlayer();
        if (!region.owners().contains(player.getUniqueId()) && !player.hasPermission(Permissions.BYPASS.node())) {
            event.setCancelled(true);
            send(player, TranslationKey.STONE_NOT_OWNER);
            return;
        }
        event.setDropItems(false);
        event.setExpToDrop(0);
        manager.remove(region);
        StoneTier tier = manager.tierFor(block.getType());
        if (tier != null && manager.dropOnBreak() && player.getGameMode() != GameMode.CREATIVE) {
            block.getWorld().dropItemNaturally(block.getLocation(), itemOf.apply(tier));
        }
        send(player, TranslationKey.STONE_REMOVED);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        event.blockList().removeIf(this::isStone);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        event.blockList().removeIf(this::isStone);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent event) {
        if (moves(event.getBlocks(), event.getDirection())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent event) {
        if (moves(event.getBlocks(), event.getDirection())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEntityChange(EntityChangeBlockEvent event) {
        if (isStone(event.getBlock())) {
            event.setCancelled(true);
        }
    }

    private boolean isStone(Block block) {
        return manager.regionAt(block) != null;
    }

    private boolean moves(List<Block> blocks, BlockFace direction) {
        return blocks.stream().anyMatch(block -> isStone(block) || isStone(block.getRelative(direction)));
    }

    private void send(Player player, TranslationKey key, Object... args) {
        Messages.send(player, translator.get(), key, args);
    }
}

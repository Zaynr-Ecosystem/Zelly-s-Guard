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

import dev.zellys.guard.common.translation.TranslationKey;
import java.util.function.BiConsumer;
import java.util.function.Predicate;
import org.bukkit.block.BlockState;
import org.bukkit.block.Crafter;
import org.bukkit.block.Furnace;
import org.bukkit.entity.HumanEntity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.CrafterCraftEvent;
import org.bukkit.event.inventory.FurnaceBurnEvent;
import org.bukkit.event.inventory.FurnaceSmeltEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.event.inventory.PrepareGrindstoneEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.inventory.PrepareSmithingEvent;
import org.bukkit.inventory.FurnaceInventory;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

public class StoneItemGuard implements Listener {
    private final Predicate<ItemStack> tagged;
    private final BiConsumer<HumanEntity, TranslationKey> notice;

    public StoneItemGuard(Predicate<ItemStack> tagged, BiConsumer<HumanEntity, TranslationKey> notice) {
        this.tagged = tagged;
        this.notice = notice;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onCraft(PrepareItemCraftEvent event) {
        if (any(event.getInventory().getMatrix())) {
            event.getInventory().setResult(null);
            tell(event.getInventory(), TranslationKey.STONE_CANNOT_CRAFT);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onCrafter(CrafterCraftEvent event) {
        if (event.getBlock().getState() instanceof Crafter crafter && any(crafter.getInventory().getContents())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBurn(FurnaceBurnEvent event) {
        BlockState state = event.getBlock().getState();
        Furnace furnace = state instanceof Furnace found ? found : null;
        if (tagged.test(event.getFuel()) || furnace != null && tagged.test(furnace.getInventory().getSmelting())) {
            event.setCancelled(true);
            if (furnace != null) {
                tell(furnace.getInventory(), TranslationKey.STONE_CANNOT_SMELT);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onSmelt(FurnaceSmeltEvent event) {
        if (tagged.test(event.getSource())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onHopper(InventoryMoveItemEvent event) {
        if (event.getDestination() instanceof FurnaceInventory && tagged.test(event.getItem())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onAnvil(PrepareAnvilEvent event) {
        Inventory inventory = event.getInventory();
        ItemStack first = inventory.getItem(0);
        ItemStack second = inventory.getItem(1);
        if (tagged.test(second) || tagged.test(first) && second != null && !second.isEmpty()) {
            event.setResult(null);
            tell(inventory, TranslationKey.STONE_CANNOT_CRAFT);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onGrindstone(PrepareGrindstoneEvent event) {
        if (any(event.getInventory().getContents())) {
            event.setResult(null);
            tell(event.getInventory(), TranslationKey.STONE_CANNOT_CRAFT);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onSmithing(PrepareSmithingEvent event) {
        if (any(event.getInventory().getContents())) {
            event.setResult(null);
            tell(event.getInventory(), TranslationKey.STONE_CANNOT_CRAFT);
        }
    }

    private boolean any(ItemStack[] items) {
        for (ItemStack item : items) {
            if (tagged.test(item)) {
                return true;
            }
        }
        return false;
    }

    private void tell(Inventory inventory, TranslationKey key) {
        for (HumanEntity viewer : inventory.getViewers()) {
            notice.accept(viewer, key);
        }
    }
}

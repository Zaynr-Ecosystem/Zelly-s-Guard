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
package dev.zellys.guard.graves;

import dev.zellys.guard.text.Messages;
import dev.zellys.guard.Permissions;
import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.common.world.WorldProfile;
import dev.zellys.guard.link.NexusLink;
import java.util.List;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.CompassMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

public class GraveListener implements Listener {
    public static final org.bukkit.NamespacedKey COMPASS_KEY = new org.bukkit.NamespacedKey("zellysguard", "grave_compass");
    private final ZellysGuard plugin;
    private final GraveManager manager;

    public GraveListener(GraveManager manager) {
        this(manager != null ? manager.plugin() : null, manager);
    }

    public GraveListener(ZellysGuard plugin, GraveManager manager) {
        this.plugin = plugin;
        this.manager = manager;
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        if (NexusLink.shouldSkipAuth(e.getEntity())) {
            return;
        }
        Player player = e.getEntity();
        Location loc = player.getLocation();
        ZellysGuard activePlugin = plugin != null ? plugin : (manager != null ? manager.plugin() : null);
        if (activePlugin != null && activePlugin.worldProfileService() != null && loc != null && loc.getWorld() != null) {
            var opt = activePlugin.worldProfileService().getProfile(loc.getWorld().getName());
            WorldProfile profile = opt != null ? opt.orElse(null) : null;
            if (profile != null && profile.keepInventory()) {
                e.setKeepInventory(true);
                if (e.getDrops() != null) {
                    e.getDrops().clear();
                }
                e.setDroppedExp(0);
                return;
            }
        }
        if (e.getKeepInventory()) {
            return;
        }
        int percent = activePlugin == null || activePlugin.guardConfig() == null ? 80 : activePlugin.guardConfig().graveRetainXpPercent();
        int xp = Math.max(player.calculateTotalExperiencePoints(), e.getDroppedExp()) * Math.max(0, Math.min(100, percent)) / 100;
        List<ItemStack> items = new java.util.ArrayList<>(e.getDrops());
        if (items.isEmpty() && xp <= 0) {
            return;
        }
        e.getDrops().clear();
        e.setDroppedExp(0);
        manager.create(player.getUniqueId(), player.getName(), loc, items, xp);
        if (activePlugin != null && activePlugin.translator() != null) {
            Messages.send(player, activePlugin.translator(), TranslationKey.GRAVE_CREATED);
        }
    }

    @EventHandler
    public void onOpen(PlayerInteractEntityEvent e) {
        GraveManager.Grave grave = manager.byEntity(e.getRightClicked().getUniqueId());
        if (grave == null) {
            if (manager.plugin() != null && orphan(e.getRightClicked())) {
                e.getRightClicked().remove();
            }
            return;
        }
        e.setCancelled(true);
        open(e.getPlayer(), grave);
    }

    @EventHandler
    public void onEntitiesLoad(EntitiesLoadEvent e) {
        if (manager.plugin() == null) {
            return;
        }
        for (Entity entity : e.getEntities()) {
            if (orphan(entity)) {
                entity.remove();
            }
        }
    }

    private boolean orphan(Entity entity) {
        var data = entity.getPersistentDataContainer();
        String id = data == null ? null : data.get(manager.key(), PersistentDataType.STRING);
        return id != null && !manager.known(id);
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent e) {
        Player player = e.getPlayer();
        if (NexusLink.shouldSkipAuth(player)) {
            return;
        }
        ZellysGuard activePlugin = plugin != null ? plugin : (manager != null ? manager.plugin() : null);
        if (activePlugin == null || activePlugin.guardConfig() == null || !activePlugin.guardConfig().graveGiveCompass()) {
            return;
        }
        List<Location> graves = manager.getGraves(player.getUniqueId());
        if (graves.isEmpty()) {
            return;
        }
        Location latest = graves.get(graves.size() - 1);
        if (latest != null && activePlugin.worldProfileService() != null && latest.getWorld() != null) {
            var opt = activePlugin.worldProfileService().getProfile(latest.getWorld().getName());
            WorldProfile profile = opt != null ? opt.orElse(null) : null;
            if (profile != null && profile.keepInventory()) {
                return;
            }
        }
        try {
            ItemStack compass = new ItemStack(Material.COMPASS);
            ItemMeta meta = compass.getItemMeta();
            if (meta instanceof CompassMeta cm && latest != null) {
                cm.setLodestone(latest);
                cm.setLodestoneTracked(false);
                List<GraveManager.Grave> mine = manager.of(player.getUniqueId());
                if (!mine.isEmpty()) {
                    cm.getPersistentDataContainer().set(COMPASS_KEY, PersistentDataType.STRING, mine.get(mine.size() - 1).id().toString());
                }
                if (activePlugin.translator() != null) {
                    cm.displayName(Component.text(activePlugin.translator().get(TranslationKey.GRAVE_COMPASS_NAME))
                            .decoration(net.kyori.adventure.text.format.TextDecoration.ITALIC, false));
                    cm.lore(List.of(Component.text(activePlugin.translator().get(TranslationKey.GRAVE_COMPASS_LORE),
                            Messages.color(Messages.Tone.HINT)).decoration(net.kyori.adventure.text.format.TextDecoration.ITALIC, false)));
                }
                compass.setItemMeta(cm);
            }
            if (player.getInventory() != null) {
                player.getInventory().addItem(compass).values()
                        .forEach(left -> player.getWorld().dropItemNaturally(player.getLocation(), left));
            }
        } catch (RuntimeException | LinkageError failure) {
            java.util.logging.Logger.getLogger("ZellysGuard").log(java.util.logging.Level.FINE, "Could not give the grave compass to " + player.getName(), failure);
        }
        if (latest != null && latest.getWorld() != null && latest.getWorld().equals(player.getWorld())) {
            player.setCompassTarget(latest);
        }
        if (activePlugin.translator() != null && latest != null) {
            String msg = activePlugin.translator().get(TranslationKey.GRAVE_COMPASS_GIVEN)
                    .replace("%x%", String.valueOf(latest.getBlockX()))
                    .replace("%y%", String.valueOf(latest.getBlockY()))
                    .replace("%z%", String.valueOf(latest.getBlockZ()));
            player.sendMessage(Messages.prefixed(Component.text(msg, Messages.color(Messages.Tone.INFO))));
        }
    }

    @EventHandler
    public void onCompass(org.bukkit.event.player.PlayerInteractEvent e) {
        if (e.getHand() != org.bukkit.inventory.EquipmentSlot.HAND || !e.getPlayer().isSneaking()) {
            return;
        }
        if (e.getAction() != org.bukkit.event.block.Action.RIGHT_CLICK_AIR && e.getAction() != org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        String id = compassGrave(e.getPlayer().getInventory().getItemInMainHand());
        if (id == null || manager.plugin() == null) {
            return;
        }
        var cfg = manager.plugin().guardConfig();
        if (cfg != null && !cfg.gravesBool("compass_menu.enabled", true)) {
            return;
        }
        e.setCancelled(true);
        GraveManager.Grave grave = manager.byId(id);
        if (grave == null) {
            Messages.send(e.getPlayer(), manager.plugin().translator(), TranslationKey.GRAVE_GONE);
            return;
        }
        dev.zellys.guard.dialog.GravesMenuDialog.showGrave(manager.plugin(), e.getPlayer(), grave, dev.zellys.guard.dialog.DialogOrigin.NONE);
    }

    static String compassGrave(ItemStack item) {
        if (item == null || item.getType() != Material.COMPASS || !item.hasItemMeta()) {
            return null;
        }
        return item.getItemMeta().getPersistentDataContainer().get(COMPASS_KEY, PersistentDataType.STRING);
    }

    @EventHandler(priority = org.bukkit.event.EventPriority.LOW, ignoreCancelled = true)
    public void onGraveBreak(org.bukkit.event.block.BlockBreakEvent e) {
        GraveManager.Grave grave = manager.byBlock(e.getBlock().getLocation());
        if (grave == null) {
            return;
        }
        e.setCancelled(true);
        open(e.getPlayer(), grave);
    }

    @EventHandler(priority = org.bukkit.event.EventPriority.LOW)
    public void onGraveClick(org.bukkit.event.player.PlayerInteractEvent e) {
        if (e.getAction() != org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK || e.getClickedBlock() == null
                || e.getHand() != org.bukkit.inventory.EquipmentSlot.HAND || compassGrave(e.getItem()) != null) {
            return;
        }
        GraveManager.Grave grave = manager.byBlock(e.getClickedBlock().getLocation());
        if (grave != null) {
            e.setCancelled(true);
            open(e.getPlayer(), grave);
        }
    }

    @EventHandler(priority = org.bukkit.event.EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEntityExplode(org.bukkit.event.entity.EntityExplodeEvent e) {
        e.blockList().removeIf(b -> manager.byBlock(b.getLocation()) != null);
    }

    @EventHandler(priority = org.bukkit.event.EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockExplode(org.bukkit.event.block.BlockExplodeEvent e) {
        e.blockList().removeIf(b -> manager.byBlock(b.getLocation()) != null);
    }

    @EventHandler(ignoreCancelled = true)
    public void onPistonExtend(org.bukkit.event.block.BlockPistonExtendEvent e) {
        if (moves(e.getBlocks(), e.getDirection())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPistonRetract(org.bukkit.event.block.BlockPistonRetractEvent e) {
        if (moves(e.getBlocks(), e.getDirection())) {
            e.setCancelled(true);
        }
    }

    private boolean moves(List<org.bukkit.block.Block> blocks, org.bukkit.block.BlockFace direction) {
        for (org.bukkit.block.Block block : blocks) {
            if (manager.byBlock(block.getLocation()) != null || manager.byBlock(block.getRelative(direction).getLocation()) != null) {
                return true;
            }
        }
        return false;
    }

    @EventHandler(ignoreCancelled = true)
    public void onChange(org.bukkit.event.entity.EntityChangeBlockEvent e) {
        if (manager.byBlock(e.getBlock().getLocation()) != null) {
            e.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onFlow(org.bukkit.event.block.BlockFromToEvent e) {
        if (manager.byBlock(e.getToBlock().getLocation()) != null) {
            e.setCancelled(true);
        }
    }

    private void open(Player player, GraveManager.Grave grave) {
        ZellysGuard activePlugin = manager.plugin();
        if (!GraveManager.mayOpen(grave, player.getUniqueId(), player.hasPermission(Permissions.BYPASS.node()))) {
            if (activePlugin != null) {
                Messages.send(player, activePlugin.translator(), TranslationKey.GRAVE_NOT_OWNER, grave.ownerName());
            }
            return;
        }
        manager.loot(player, grave);
        if (activePlugin != null) {
            Messages.send(player, activePlugin.translator(), TranslationKey.GRAVE_RESTORED);
        }
    }
}

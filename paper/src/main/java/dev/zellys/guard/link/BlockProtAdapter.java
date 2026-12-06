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
package dev.zellys.guard.link;

import de.sean.blockprot.bukkit.BlockProtAPI;
import de.sean.blockprot.bukkit.events.BlockAccessEvent;
import de.sean.blockprot.bukkit.events.BlockAccessMenuEvent;
import de.sean.blockprot.bukkit.events.BlockLockOnPlaceEvent;
import de.sean.blockprot.bukkit.events.BlockProtLockEvent;
import de.sean.blockprot.bukkit.events.BlockProtUnlockEvent;
import de.sean.blockprot.bukkit.integrations.LockScope;
import de.sean.blockprot.bukkit.integrations.LockScopeProvider;
import de.sean.blockprot.bukkit.nbt.BlockNBTHandler;
import dev.zellys.guard.Permissions;
import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.claim.ClaimInfo;
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.common.world.WorldProfile;
import dev.zellys.guard.region.Region;
import dev.zellys.guard.region.RegionListener;
import dev.zellys.guard.region.TrustLevel;
import dev.zellys.guard.text.Messages;
import dev.zellys.guard.world.WorldRules;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.util.BoundingBox;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

final class BlockProtAdapter implements ClaimLockBridge.Locks, LockScopeProvider, Listener {
    private final ZellysGuard plugin;
    private final Map<UUID, Long> menuNotices = new ConcurrentHashMap<>();
    private ClaimLockBridge bridge;

    BlockProtAdapter(ZellysGuard plugin) {
        this.plugin = plugin;
    }

    void register(ClaimLockBridge owner) {
        this.bridge = owner;
        BlockProtAPI.getInstance().registerScopeProvider(this);
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
    }

    void unregister() {
        HandlerList.unregisterAll(this);
        BlockProtAPI.getInstance().unregisterScopeProvider(this);
    }

    @Override
    public CompletableFuture<List<ClaimLockBridge.Entry>> area(String world, BoundingBox box) {
        return BlockProtAPI.getInstance().locksInArea(world, box).thenApply(found -> found.stream()
                .map(lock -> new ClaimLockBridge.Entry(lock.location(), lock.owner())).toList());
    }

    @Override
    public UUID owner(Block block) {
        return BlockProtAPI.getInstance().isLockable(block) ? BlockProtAPI.getInstance().getOwner(block) : null;
    }

    @Override
    public String name(Block block) {
        return BlockProtAPI.getInstance().isLockable(block) ? new BlockNBTHandler(block).getName() : "";
    }

    @Override
    public boolean transfer(Block block, UUID from, UUID to) {
        return BlockProtAPI.getInstance().moveLock(block, from, to);
    }

    @Override
    public boolean unlock(Block block) {
        return BlockProtAPI.getInstance().unlock(block);
    }

    @Override
    public boolean open(Player player, Block block) {
        return BlockProtAPI.getInstance().openLockDialog(player, block);
    }

    @Override
    public boolean lockable(Block block) {
        return BlockProtAPI.getInstance().isLockable(block);
    }

    @Override
    public boolean lockableEntity(Material type, World world) {
        return de.sean.blockprot.bukkit.BlockProt.getDefaultConfig().isLockableEntity(type, world);
    }

    @Override
    public @Nullable LockScope scopeAt(@NotNull Location location) {
        Region claim = bridge.follows() ? bridge.claimAt(location) : null;
        if (claim == null || claim.owners().isEmpty()) {
            return null;
        }
        Map<UUID, String> members = claim.trust().entrySet().stream()
                .filter(e -> e.getValue() != TrustLevel.NONE && e.getValue() != TrustLevel.OWNER)
                .collect(Collectors.toMap(Map.Entry::getKey, e -> e.getValue().name().toLowerCase(Locale.ROOT)));
        return new LockScope(claim.id().toString(), ClaimInfo.label(plugin, claim), claim.owners().iterator().next(), members);
    }

    @Override
    public @NotNull String pluginName() {
        return plugin.getName();
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onLock(BlockProtLockEvent event) {
        Player player = event.getPlayer();
        Block block = event.getBlock();
        if (denyStranger(player, block) || denyWorld(player, block)) {
            event.setCancelled(true);
            return;
        }
        UUID owner = bridge.bindTarget(player.getUniqueId(), block.getLocation());
        plugin.getServer().getRegionScheduler().runDelayed(plugin, block.getLocation(), task -> {
            if (owner != null) {
                transfer(block, player.getUniqueId(), owner);
            }
            bridge.changed(block.getLocation());
        }, 1L);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onLockOnPlace(BlockLockOnPlaceEvent event) {
        if (denyStranger(event.getPlayer(), event.getBlock()) || denyWorld(event.getPlayer(), event.getBlock())) {
            event.setCancelled(true);
        }
    }

    private boolean denyWorld(Player player, Block block) {
        if (plugin.worldProfileService() == null || Permissions.BYPASS.has(player, plugin)) {
            return false;
        }
        String world = block.getWorld().getName();
        WorldProfile profile = plugin.worldProfileService().forWorld(world).orElse(null);
        TranslationKey reason = WorldRules.lockDenial(profile, () -> BlockProtAPI.getInstance()
                .countLocks(player.getUniqueId(), at -> at.getWorld() != null && at.getWorld().getName().equals(world)));
        if (reason == null) {
            return false;
        }
        Messages.send(player, plugin.translator(), reason, profile.maxLocks());
        return true;
    }

    private boolean denyStranger(Player player, Block block) {
        Region region = bridge.strangerRegion(player, block.getLocation());
        if (region == null) {
            return false;
        }
        RegionListener.protectedNotice(plugin.translator(), plugin.guardConfig(), player, region,
                TranslationKey.REGION_PROTECTED_BLOCKS_LOCK_DENIED, block.getType());
        return true;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onAccess(BlockAccessEvent event) {
        Block block = event.getBlock();
        if (bridge.grantsAccess(event.getPlayer().getUniqueId(), block.getLocation(), owner(block),
                block.getState(false) instanceof InventoryHolder)) {
            event.setBypassProtections(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onMenu(BlockAccessMenuEvent event) {
        Player player = event.getPlayer();
        Block block = event.getBlock();
        boolean admin = player.hasPermission(Permissions.BYPASS.node()) || player.hasPermission(BlockProtLink.ADMIN_PERMISSION);
        switch (bridge.menuRule(player.getUniqueId(), block.getLocation(), owner(block), admin)) {
            case GRANT_MANAGER -> event.addPermissions(BlockAccessMenuEvent.MenuPermission.INFO, BlockAccessMenuEvent.MenuPermission.MANAGER);
            case DENY -> {
                event.setCancelled(true);
                long now = System.currentTimeMillis();
                Long last = menuNotices.put(player.getUniqueId(), now);
                if (last == null || now - last > 1000L) {
                    Messages.send(player, plugin.translator(), TranslationKey.CLAIM_LOCKS_MANAGE_DENIED);
                }
            }
            case PASS -> {
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onUnlock(BlockProtUnlockEvent event) {
        Location location = event.getBlock().getLocation();
        plugin.getServer().getRegionScheduler().runDelayed(plugin, location, task -> bridge.changed(location), 1L);
    }
}

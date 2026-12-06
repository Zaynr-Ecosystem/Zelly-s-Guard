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

import dev.zellys.guard.text.Messages;
import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.common.region.Bounds;
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.common.world.WorldProfile;
import dev.zellys.guard.link.NexusLink;
import dev.zellys.guard.region.Cuboid;
import dev.zellys.guard.region.Region;
import dev.zellys.guard.region.RegionFlags;
import dev.zellys.guard.region.RegionManager;
import dev.zellys.guard.region.RegionStore;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;

public class ClaimTool implements Listener {
    private final ZellysGuard plugin;
    private final RegionManager regionManager;
    private final RegionStore regionStore;
    private final ClaimVisualizer visualizer;
    private final Map<UUID, ClaimSession> sessions = new ConcurrentHashMap<>();

    public ClaimTool(ZellysGuard plugin, RegionManager regionManager, RegionStore regionStore, ClaimVisualizer visualizer) {
        this.plugin = plugin;
        this.regionManager = regionManager;
        this.regionStore = regionStore;
        this.visualizer = visualizer;
    }

    public ClaimSession getSession(Player player) {
        return sessions.computeIfAbsent(player.getUniqueId(), ClaimSession::new);
    }

    public void removeSession(Player player) {
        if (player == null) {
            return;
        }
        sessions.remove(player.getUniqueId());
        if (visualizer != null) {
            visualizer.clearVisualization(player);
        }
    }

    public void clearSessions() {
        sessions.clear();
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        if (event != null && event.getPlayer() != null) {
            removeSession(event.getPlayer());
        }
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;

        Player player = event.getPlayer();
        if (NexusLink.shouldSkipAuth(player)) {
            return;
        }
        if (!isWand(plugin, player.getInventory().getItemInMainHand())) {
            return;
        }

        Action action = event.getAction();
        if (player.isSneaking() && action != Action.PHYSICAL) {
            ClaimSession session = getSession(player);
            if (action.isRightClick()) {
                event.setCancelled(true);
                if (session.repeated("sneak", System.currentTimeMillis())) {
                    return;
                }
                ClaimModule module = ClaimModule.of(plugin);
                if (session.getSecondPoint() != null && module != null && module.getCommand() != null) {
                    module.getCommand().confirm(player);
                } else {
                    showProgress(player, session);
                }
            } else if (session.isSelecting()) {
                event.setCancelled(true);
                ClaimCommand.cancelSelection(plugin, player);
            }
            return;
        }
        if (action == Action.RIGHT_CLICK_BLOCK) {
            Block clickedBlock = event.getClickedBlock();
            if (clickedBlock != null) {
                ClaimSession session = getSession(player);
                Location at = clickedBlock.getLocation();
                if (session.repeated(at.getBlockX() + " " + at.getBlockY() + " " + at.getBlockZ(), System.currentTimeMillis())) {
                    event.setCancelled(true);
                    return;
                }
                if (session.getFirstPoint() != null && System.currentTimeMillis() - session.getLastInteractTime() > SELECTION_TTL_MS) {
                    session.reset();
                    visualizer.clearVisualization(player);
                }
                if (session.getResizing() != null) {
                    Region target = session.getResizing();
                    Location anchor = session.getResizeAnchor();
                    session.stopResize();
                    visualizer.clearVisualization(player);
                    if (resizeClaim(plugin, regionManager, regionStore, player, target, anchor, clickedBlock.getLocation())) {
                        showDone(plugin, player);
                    }
                    event.setCancelled(true);
                    return;
                }
                if (session.getFirstPoint() == null && !session.isSubdivide()) {
                    Region owned = ownedClaimCorner(player, clickedBlock.getLocation());
                    if (owned != null) {
                        Cuboid c = (Cuboid) owned.shape();
                        int ax = clickedBlock.getX() == c.minX() ? c.maxX() : c.minX();
                        int az = clickedBlock.getZ() == c.minZ() ? c.maxZ() : c.minZ();
                        session.startResize(owned, new Location(c.world(), ax, clickedBlock.getY(), az));
                        visualizer.visualizePoint(player, clickedBlock.getLocation());
                        Messages.send(player, plugin.translator(), TranslationKey.CLAIM_RESIZE_START);
                        track(player, session);
                        event.setCancelled(true);
                        return;
                    }
                }
                if (session.getFirstPoint() == null) {
                    session.setFirstPoint(clickedBlock.getLocation());
                    visualizer.visualizePoint(player, clickedBlock.getLocation());
                    Messages.send(player, plugin.translator(), TranslationKey.CLAIM_FIRST_POINT);
                    track(player, session);
                } else if (session.getSecondPoint() == null) {
                    session.setSecondPoint(clickedBlock.getLocation());
                    Location a = session.getFirstPoint();
                    Location b = session.getSecondPoint();
                    if (session.isSubdivide()) {
                        boolean created = createSubdivision(plugin, regionManager, regionStore, player, a, b);
                        if (created) {
                            showDone(plugin, player);
                        }
                        if (created || !a.getWorld().equals(b.getWorld())) {
                            session.reset();
                            visualizer.clearVisualization(player);
                        } else {
                            session.setSecondPoint(null);
                        }
                    } else if (tooFar(plugin, player, a, b)) {
                        session.setSecondPoint(null);
                    } else if (createClaimFromCorners(plugin, regionManager, regionStore, player, a, b, false)) {
                        visualizer.visualizePoint(player, b);
                        visualizer.visualizePoint(player, new Location(a.getWorld(), a.getBlockX(), a.getBlockY(), b.getBlockZ()));
                        visualizer.visualizePoint(player, new Location(a.getWorld(), b.getBlockX(), a.getBlockY(), a.getBlockZ()));
                        showProgress(player, session);
                    } else if (!a.getWorld().equals(b.getWorld())) {
                        session.reset();
                        visualizer.clearVisualization(player);
                    } else {
                        session.setSecondPoint(null);
                    }
                } else {
                    visualizer.clearVisualization(player);
                    session.reset();
                    session.setFirstPoint(clickedBlock.getLocation());
                    visualizer.visualizePoint(player, clickedBlock.getLocation());
                    Messages.send(player, plugin.translator(), TranslationKey.CLAIM_RESET);
                    track(player, session);
                }
                event.setCancelled(true);
            }
        }
    }

    private static final long REMIND_TICKS = 40L;

    private void track(Player player, ClaimSession session) {
        showProgress(player, session);
        if (session.isReminding() || player.getScheduler() == null) {
            return;
        }
        session.setReminding(true);
        player.getScheduler().runAtFixedRate(plugin, task -> {
            if (sessions.get(player.getUniqueId()) != session || !session.isSelecting()
                    || System.currentTimeMillis() - session.getLastInteractTime() > SELECTION_TTL_MS) {
                session.setReminding(false);
                task.cancel();
            } else if (isWand(plugin, player.getInventory().getItemInMainHand())) {
                showProgress(player, session);
            }
        }, () -> session.setReminding(false), REMIND_TICKS, REMIND_TICKS);
    }

    private void showProgress(Player player, ClaimSession session) {
        if (!session.isSelecting()) {
            return;
        }
        TranslationKey key = session.getResizing() != null ? TranslationKey.CLAIM_PROGRESS_RESIZE
                : session.getSecondPoint() != null ? TranslationKey.CLAIM_PROGRESS_READY : TranslationKey.CLAIM_PROGRESS_FIRST;
        actionBar(plugin, player, key);
    }

    static void showDone(ZellysGuard plugin, Player player) {
        actionBar(plugin, player, TranslationKey.CLAIM_PROGRESS_DONE);
    }

    private static void actionBar(ZellysGuard plugin, Player player, TranslationKey key) {
        if (plugin.guardConfig() == null || plugin.guardConfig().claimsBool("wand.selection_action_bar", true)) {
            player.sendActionBar(Messages.of(plugin.translator(), key));
        }
    }

    public static boolean createClaimFromCorners(
            ZellysGuard plugin,
            RegionManager regionManager,
            RegionStore regionStore,
            Player player,
            org.bukkit.Location p1,
            org.bukkit.Location p2) {
        return createClaimFromCorners(plugin, regionManager, regionStore, player, p1, p2, true);
    }

    public static boolean createClaimFromCorners(
            ZellysGuard plugin,
            RegionManager regionManager,
            RegionStore regionStore,
            Player player,
            org.bukkit.Location p1,
            org.bukkit.Location p2,
            boolean commit) {
        java.util.Objects.requireNonNull(plugin, "plugin");
        if (p1 == null || p2 == null || p1.getWorld() == null || p2.getWorld() == null) {
            return false;
        }
        if (!p1.getWorld().equals(p2.getWorld())) {
            Messages.send(player, plugin.translator(), TranslationKey.CLAIM_WORLD_MISMATCH);
            return false;
        }

        WorldProfile profile = resolveWorldProfile(plugin, p1.getWorld().getName());
        if (profile != null && !profile.claimsEnabled()) {
            Messages.send(player, plugin.translator(), TranslationKey.CLAIM_DISABLED_WORLD);
            return false;
        }

        int minX = Math.min(p1.getBlockX(), p2.getBlockX());
        int maxX = Math.max(p1.getBlockX(), p2.getBlockX());
        int minZ = Math.min(p1.getBlockZ(), p2.getBlockZ());
        int maxZ = Math.max(p1.getBlockZ(), p2.getBlockZ());
        boolean fullHeight = plugin.guardConfig() == null || plugin.guardConfig().regionAutoExpandVertical();
        int minY = claimFloor(fullHeight, p1.getWorld().getMinHeight(), Math.min(p1.getBlockY(), p2.getBlockY()));
        int maxY = p1.getWorld().getMaxHeight() - 1;

        int width = maxX - minX + 1;
        int length = maxZ - minZ + 1;
        int minSize = plugin.guardConfig() != null
                ? Math.max(1, plugin.guardConfig().regionMinSize())
                : 4;
        if (width < minSize || length < minSize) {
            Messages.send(player, plugin.translator(), TranslationKey.CLAIM_TOO_SMALL, minSize);
            return false;
        }

        int maxSize = resolveEffectiveMaxSize(plugin, profile);
        if (maxSize > 0 && (width > maxSize || length > maxSize)) {
            Messages.send(player, plugin.translator(), TranslationKey.CLAIM_TOO_LARGE, maxSize);
            return false;
        }

        int maxClaims = resolveEffectiveMaxPerPlayer(plugin, profile);
        if (maxClaims > 0) {
            int ownedCount = countOwnedRegions(regionManager, player.getUniqueId(), profile != null ? p1.getWorld() : null);
            if (ownedCount >= maxClaims) {
                Messages.send(player, plugin.translator(), TranslationKey.CLAIM_LIMIT_REACHED, maxClaims);
                return false;
            }
        }

        Bounds bounds = new Bounds(minX, minY, minZ, maxX, maxY, maxZ);
        if (dev.zellys.guard.link.WorldGuardLink.overlapsForeignRegion(player, p1.getWorld(), bounds)) {
            Messages.send(player, plugin.translator(), TranslationKey.CLAIM_OVERLAP);
            return false;
        }
        for (Region existing : regionManager.all()) {
            if (overlaps(existing.shape(), p1.getWorld(), bounds)) {
                Messages.send(player, plugin.translator(), TranslationKey.CLAIM_OVERLAP);
                return false;
            }
        }

        ClaimBlocks blocks = ClaimModule.blocks(plugin);
        if (blocks != null && blocks.enabled() && !player.hasPermission(dev.zellys.guard.Permissions.BYPASS.node())) {
            int available = blocks.available(regionManager, player.getUniqueId());
            if (width * length > available) {
                Messages.send(player, plugin.translator(), TranslationKey.CLAIM_BLOCKS_INSUFFICIENT, width * length, Math.max(0, available));
                return false;
            }
        }

        if (!commit) {
            int left = blocks != null && blocks.enabled() ? Math.max(0, blocks.available(regionManager, player.getUniqueId()) - width * length) : -1;
            Messages.send(player, plugin.translator(), TranslationKey.CLAIM_PREVIEW, width, length, width * length,
                    left < 0 ? "∞" : String.valueOf(left));
            return true;
        }
        UUID claimId = UUID.randomUUID();
        String name = "claim|" + player.getName() + "|" + minX + "_" + minZ;
        Set<UUID> owners = ConcurrentHashMap.newKeySet();
        owners.add(player.getUniqueId());
        java.util.Map<UUID, dev.zellys.guard.region.TrustLevel> members = new ConcurrentHashMap<>();
        long now = System.currentTimeMillis();

        Region claim = new Region(claimId, name, 5, null, owners, members, new RegionFlags(),
                new Cuboid(minX, minY, minZ, maxX, maxY, maxZ, p1.getWorld()), now, now, null);

        regionManager.addRegion(claim);
        if (regionStore != null) {
            regionStore.save(claim);
        }

        Messages.send(player, plugin.translator(), TranslationKey.CLAIM_CREATED, width * length);
        return true;
    }

    /** True when an existing cuboid or polygon region in {@code world} touches {@code bounds}; the global region never does. */
    static boolean overlaps(dev.zellys.guard.region.RegionShape shape, org.bukkit.World world, Bounds bounds) {
        if (shape instanceof Cuboid cuboid && java.util.Objects.equals(cuboid.world(), world)) {
            return cuboid.bounds().intersects(bounds);
        }
        if (shape instanceof dev.zellys.guard.region.Polygon polygon && java.util.Objects.equals(polygon.world(), world)) {
            return polygon.bounds().intersects(bounds);
        }
        return false;
    }

    public static org.bukkit.NamespacedKey wandKey(ZellysGuard plugin) {
        return new org.bukkit.NamespacedKey(plugin, "claim_wand");
    }

    public static boolean isWand(ZellysGuard plugin, org.bukkit.inventory.ItemStack item) {
        return plugin != null && item != null && !item.isEmpty() && item.hasItemMeta()
            && item.getItemMeta().getPersistentDataContainer().has(wandKey(plugin), org.bukkit.persistence.PersistentDataType.BYTE);
    }

    public static org.bukkit.inventory.ItemStack wandItem(ZellysGuard plugin) {
        org.bukkit.inventory.ItemStack item = org.bukkit.inventory.ItemStack.of(resolveToolMaterial(plugin));
        item.editMeta(meta -> {
            meta.getPersistentDataContainer().set(wandKey(plugin), org.bukkit.persistence.PersistentDataType.BYTE, (byte) 1);
            meta.customName(net.kyori.adventure.text.Component.text(plugin.translator().get(TranslationKey.CLAIM_WAND_NAME),
                Messages.role("highlight", dev.zellys.guard.common.palette.GuardPalette.HIGHLIGHT))
                .decoration(net.kyori.adventure.text.format.TextDecoration.ITALIC, false));
            meta.lore(java.util.List.of(net.kyori.adventure.text.Component.text(plugin.translator().get(TranslationKey.CLAIM_WAND_LORE),
                Messages.color(Messages.Tone.HINT)).decoration(net.kyori.adventure.text.format.TextDecoration.ITALIC, false)));
        });
        return item;
    }

    public static boolean hasWand(ZellysGuard plugin, Player player) {
        for (org.bukkit.inventory.ItemStack item : player.getInventory().getContents()) {
            if (isWand(plugin, item)) {
                return true;
            }
        }
        return false;
    }

    public static void removeWandAfterUse(ZellysGuard plugin, Player player) {
        if (plugin == null || plugin.guardConfig() == null || !plugin.guardConfig().claimsBool("wand.remove_after_use", true)) {
            return;
        }
        org.bukkit.inventory.PlayerInventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            if (isWand(plugin, inventory.getItem(slot))) {
                inventory.setItem(slot, null);
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrop(org.bukkit.event.player.PlayerDropItemEvent event) {
        if (isWand(plugin, event.getItemDrop().getItemStack())) {
            event.getItemDrop().remove();
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onInventoryClick(org.bukkit.event.inventory.InventoryClickEvent event) {
        boolean wandMoved = isWand(plugin, event.getCurrentItem()) || isWand(plugin, event.getCursor())
            || (event.getHotbarButton() >= 0 && isWand(plugin, event.getWhoClicked().getInventory().getItem(event.getHotbarButton())));
        if (!wandMoved) {
            return;
        }
        boolean foreign = event.getView().getTopInventory().getType() != org.bukkit.event.inventory.InventoryType.CRAFTING
            && event.getView().getTopInventory().getType() != org.bukkit.event.inventory.InventoryType.CREATIVE;
        if (foreign || event.getClick() == org.bukkit.event.inventory.ClickType.MIDDLE
            || event instanceof org.bukkit.event.inventory.InventoryCreativeEvent) {
            event.setCancelled(true);
        }
    }

    public static final int MAX_REACH = 128;
    public static final long SELECTION_TTL_MS = 120_000L;

    public static boolean tooFar(ZellysGuard plugin, Player player, Location... points) {
        for (Location point : points) {
            if (point.getWorld() == null || !point.getWorld().equals(player.getWorld())
                    || point.distanceSquared(player.getLocation()) > (double) MAX_REACH * MAX_REACH) {
                Messages.send(player, plugin.translator(), TranslationKey.CLAIM_TOO_FAR, MAX_REACH);
                return true;
            }
        }
        return false;
    }

    private Region ownedClaimCorner(Player player, Location at) {
        boolean bypass = player.hasPermission(dev.zellys.guard.Permissions.BYPASS.node());
        for (Region region : regionManager.getRegionsAt(at)) {
            if (region.name().startsWith("claim|") && region.shape() instanceof Cuboid c
                    && (bypass || region.owners().contains(player.getUniqueId()))
                    && (at.getBlockX() == c.minX() || at.getBlockX() == c.maxX())
                    && (at.getBlockZ() == c.minZ() || at.getBlockZ() == c.maxZ())) {
                return region;
            }
        }
        return null;
    }

    public static boolean resizeClaim(ZellysGuard plugin, RegionManager regionManager, RegionStore regionStore,
                                      Player player, Region claim, Location anchor, Location corner) {
        Cuboid old = (Cuboid) claim.shape();
        if (!old.world().equals(corner.getWorld())) {
            Messages.send(player, plugin.translator(), TranslationKey.CLAIM_WORLD_MISMATCH);
            return false;
        }
        int minX = Math.min(anchor.getBlockX(), corner.getBlockX());
        int maxX = Math.max(anchor.getBlockX(), corner.getBlockX());
        int minZ = Math.min(anchor.getBlockZ(), corner.getBlockZ());
        int maxZ = Math.max(anchor.getBlockZ(), corner.getBlockZ());
        int width = maxX - minX + 1;
        int length = maxZ - minZ + 1;
        int minSize = plugin.guardConfig() != null ? Math.max(1, plugin.guardConfig().regionMinSize()) : 4;
        if (width < minSize || length < minSize) {
            Messages.send(player, plugin.translator(), TranslationKey.CLAIM_TOO_SMALL, minSize);
            return false;
        }
        int maxSize = resolveEffectiveMaxSize(plugin, resolveWorldProfile(plugin, old.world().getName()));
        if (maxSize > 0 && (width > maxSize || length > maxSize)) {
            Messages.send(player, plugin.translator(), TranslationKey.CLAIM_TOO_LARGE, maxSize);
            return false;
        }
        UUID owner = claim.owners().isEmpty() ? player.getUniqueId() : claim.owners().iterator().next();
        ClaimBlocks blocks = ClaimModule.blocks(plugin);
        if (blocks != null && blocks.enabled() && !player.hasPermission(dev.zellys.guard.Permissions.BYPASS.node())) {
            int available = blocks.available(regionManager, owner) + ClaimBlocks.area(old);
            if (width * length > available) {
                Messages.send(player, plugin.translator(), TranslationKey.CLAIM_BLOCKS_INSUFFICIENT, width * length, Math.max(0, available));
                return false;
            }
        }
        Bounds bounds = new Bounds(minX, old.minY(), minZ, maxX, old.maxY(), maxZ);
        if (dev.zellys.guard.link.WorldGuardLink.overlapsForeignRegion(player, old.world(), bounds)) {
            Messages.send(player, plugin.translator(), TranslationKey.CLAIM_OVERLAP);
            return false;
        }
        for (Region existing : regionManager.all()) {
            if (existing.id().equals(claim.id()) || claim.id().equals(existing.parent())) {
                continue;
            }
            if (overlaps(existing.shape(), old.world(), bounds)) {
                Messages.send(player, plugin.translator(), TranslationKey.CLAIM_OVERLAP);
                return false;
            }
        }
        for (Region child : regionManager.childrenOf(claim.id())) {
            if (child.shape() instanceof Cuboid sub && (sub.minX() < minX || sub.maxX() > maxX || sub.minZ() < minZ || sub.maxZ() > maxZ)) {
                Messages.send(player, plugin.translator(), TranslationKey.CLAIM_RESIZE_CUTS_SUBDIVISION);
                return false;
            }
        }
        Region resized = new Region(claim.id(), claim.name(), claim.priority(), claim.parent(), claim.owners(), claim.trust(),
                claim.flags(), new Cuboid(minX, old.minY(), minZ, maxX, old.maxY(), maxZ, old.world()),
                claim.createdAt(), System.currentTimeMillis(), claim.welcomeText());
        regionManager.removeRegion(claim.id());
        regionManager.addRegion(resized);
        if (regionStore != null) {
            regionStore.save(resized);
        }
        Messages.send(player, plugin.translator(), TranslationKey.CLAIM_RESIZED, width * length);
        return true;
    }

    public static boolean createSubdivision(ZellysGuard plugin, RegionManager regionManager, RegionStore regionStore,
                                            Player player, Location p1, Location p2) {
        if (!p1.getWorld().equals(p2.getWorld())) {
            Messages.send(player, plugin.translator(), TranslationKey.CLAIM_WORLD_MISMATCH);
            return false;
        }
        boolean bypass = player.hasPermission(dev.zellys.guard.Permissions.BYPASS.node());
        Region parent = null;
        for (Region region : regionManager.getRegionsAt(p1)) {
            if (region.name().startsWith("claim|") && (bypass || region.owners().contains(player.getUniqueId()))) {
                parent = region;
            }
        }
        if (parent == null || !(parent.shape() instanceof Cuboid outer)) {
            Messages.send(player, plugin.translator(), TranslationKey.CLAIM_NOT_IN_CLAIM);
            return false;
        }
        int minX = Math.min(p1.getBlockX(), p2.getBlockX());
        int maxX = Math.max(p1.getBlockX(), p2.getBlockX());
        int minZ = Math.min(p1.getBlockZ(), p2.getBlockZ());
        int maxZ = Math.max(p1.getBlockZ(), p2.getBlockZ());
        if (minX < outer.minX() || maxX > outer.maxX() || minZ < outer.minZ() || maxZ > outer.maxZ()) {
            Messages.send(player, plugin.translator(), TranslationKey.CLAIM_SUBDIVIDE_OUTSIDE);
            return false;
        }
        Bounds bounds = new Bounds(minX, outer.minY(), minZ, maxX, outer.maxY(), maxZ);
        for (Region sibling : regionManager.childrenOf(parent.id())) {
            if (sibling.shape() instanceof Cuboid other && other.bounds().intersects(bounds)) {
                Messages.send(player, plugin.translator(), TranslationKey.CLAIM_OVERLAP);
                return false;
            }
        }
        Set<UUID> owners = ConcurrentHashMap.newKeySet();
        owners.addAll(parent.owners());
        long now = System.currentTimeMillis();
        String ownerName = parent.name().split("[|]").length > 1 ? parent.name().split("[|]")[1] : player.getName();
        Region child = new Region(UUID.randomUUID(), "subclaim|" + ownerName + "|" + minX + "_" + minZ, parent.priority() + 1,
                parent.id(), owners, new ConcurrentHashMap<>(), new RegionFlags(),
                new Cuboid(minX, outer.minY(), minZ, maxX, outer.maxY(), maxZ, outer.world()), now, now, null);
        regionManager.addRegion(child);
        if (regionStore != null) {
            regionStore.save(child);
        }
        Messages.send(player, plugin.translator(), TranslationKey.CLAIM_SUBDIVIDED, (maxX - minX + 1) * (maxZ - minZ + 1));
        return true;
    }

    static final int CLAIM_DEPTH_BELOW_CORNER = 5;

    static int claimFloor(boolean fullHeight, int worldMin, int lowestCornerY) {
        return fullHeight ? worldMin : Math.max(worldMin, lowestCornerY - CLAIM_DEPTH_BELOW_CORNER);
    }

    public static Material resolveToolMaterial(ZellysGuard plugin) {
        String configured = plugin != null && plugin.guardConfig() != null
                ? plugin.guardConfig().claimsToolMaterial()
                : null;
        if (configured != null && !configured.isBlank()) {
            Material matched = Material.matchMaterial(configured.trim());
            if (matched != null) {
                return matched;
            }
        }
        return Material.GOLDEN_SHOVEL;
    }

    public static WorldProfile resolveWorldProfile(ZellysGuard plugin, String worldName) {
        if (plugin == null || plugin.worldProfileService() == null || worldName == null) {
            return null;
        }
        var opt = plugin.worldProfileService().getProfile(worldName);
        return opt != null ? opt.orElse(null) : null;
    }

    public static int resolveEffectiveMaxSize(ZellysGuard plugin, WorldProfile profile) {
        int cfgMax = (plugin != null && plugin.guardConfig() != null) ? plugin.guardConfig().regionMaxSize() : 0;
        if (profile == null) {
            return cfgMax <= 0 ? 0 : cfgMax;
        }
        int worldMax = profile.maxClaimSize();
        if (worldMax <= 0 || cfgMax <= 0) {
            return 0;
        }
        if (cfgMax == 500) {
            return worldMax;
        }
        return Math.min(cfgMax, worldMax);
    }

    public static int resolveEffectiveMaxPerPlayer(ZellysGuard plugin, WorldProfile profile) {
        int cfgMax = (plugin != null && plugin.guardConfig() != null) ? plugin.guardConfig().regionMaxPerPlayer() : 0;
        if (profile == null) {
            return cfgMax <= 0 ? 0 : cfgMax;
        }
        int worldMax = profile.maxClaims();
        if (worldMax <= 0 || cfgMax <= 0) {
            return 0;
        }
        if (cfgMax == 3) {
            return worldMax;
        }
        return Math.min(cfgMax, worldMax);
    }

    public static int countOwnedRegions(RegionManager regionManager, UUID playerId, World worldFilter) {
        if (regionManager == null || playerId == null) {
            return 0;
        }
        int count = 0;
        for (Region region : regionManager.all()) {
            if (region != null && region.owners() != null && region.owners().contains(playerId)) {
                if (worldFilter == null || (region.shape() != null && worldFilter.equals(region.shape().world()))) {
                    count++;
                }
            }
        }
        return count;
    }
}

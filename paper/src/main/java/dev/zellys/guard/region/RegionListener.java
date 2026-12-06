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
package dev.zellys.guard.region;

import dev.zellys.guard.text.Messages;
import dev.zellys.guard.Permissions;
import dev.zellys.guard.api.GuardProtectedBlockEvent;
import dev.zellys.guard.claim.ClaimCommand;
import dev.zellys.guard.common.region.AccessRules;
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.common.translation.Translator;
import dev.zellys.guard.config.GuardConfig;
import dev.zellys.guard.link.ClaimLockBridge;
import dev.zellys.guard.link.NexusLink;
import java.util.UUID;
import java.util.function.Supplier;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.event.Cancellable;
import org.bukkit.event.entity.EntityPlaceEvent;
import org.bukkit.event.hanging.HangingPlaceEvent;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockIgniteEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Hanging;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.hanging.HangingBreakByEntityEvent;
import org.bukkit.event.player.PlayerArmorStandManipulateEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;

public class RegionListener implements Listener {
    private final RegionManager regionManager;
    private final Supplier<Translator> translator;

    private java.util.function.BooleanSupplier entryTitles = () -> false;

    public RegionListener(RegionManager regionManager, Supplier<Translator> translator, java.util.function.BooleanSupplier entryTitles) {
        this(regionManager, translator);
        this.entryTitles = entryTitles;
    }

    public RegionListener(RegionManager regionManager, Supplier<Translator> translator) {
        this.regionManager = regionManager;
        this.translator = translator;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        if (NexusLink.shouldSkipAuth(event.getPlayer())) {
            return;
        }
        if (denied(event.getPlayer(), event.getBlock().getLocation(), TrustLevel.BUILD, "build")) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        if (NexusLink.shouldSkipAuth(event.getPlayer())) {
            return;
        }
        if (protectedPlaceDenied(event.getPlayer(), event.getBlockPlaced())
                || denied(event.getPlayer(), event.getBlockPlaced().getLocation(), TrustLevel.BUILD, "build")) {
            event.setCancelled(true);
        }
    }

    private boolean protectedPlaceDenied(Player player, Block block) {
        Region region = protectedBlocksRegion(regionManager, player, block.getLocation());
        if (region == null) {
            return false;
        }
        ProtectedBlocks rules = ProtectedBlocks.from(announceConfig.get());
        if (!rules.matches(block.getType(), block.getState(false) instanceof InventoryHolder, ClaimLockBridge.lockable(block))
                && !(rules.pluginHooks() && deniedByHook(player, block, region))) {
            return false;
        }
        protectedNotice(translator.get(), announceConfig.get(), player, region,
                TranslationKey.REGION_PROTECTED_BLOCKS_PLACE_DENIED, block.getType());
        return true;
    }

    private static boolean deniedByHook(Player player, Block block, Region region) {
        GuardProtectedBlockEvent event = new GuardProtectedBlockEvent(player, block, region.id(),
                region.owners().stream().findFirst().orElse(null));
        Bukkit.getPluginManager().callEvent(event);
        return event.isCancelled();
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHangingPlace(HangingPlaceEvent event) {
        protectEntity(event, event.getPlayer(), event.getEntity());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityPlace(EntityPlaceEvent event) {
        protectEntity(event, event.getPlayer(), event.getEntity());
    }

    private void protectEntity(Cancellable event, Player player, Entity entity) {
        if (player == null || NexusLink.shouldSkipAuth(player) || !ProtectedBlocks.from(announceConfig.get()).entities()) {
            return;
        }
        Region region = protectedBlocksRegion(regionManager, player, entity.getLocation());
        Material type = Material.getMaterial(entity.getType().name());
        if (region != null && type != null && ClaimLockBridge.lockableEntity(type, entity.getWorld())) {
            event.setCancelled(true);
            protectedNotice(translator.get(), announceConfig.get(), player, region,
                    TranslationKey.REGION_PROTECTED_BLOCKS_PLACE_DENIED, type);
        }
    }

    public static Region protectedBlocksRegion(RegionManager manager, Player player, Location location) {
        if (player.hasPermission(Permissions.BYPASS.node())) {
            return null;
        }
        Object value = manager.flagAt(location, "protected-blocks");
        if (value == null || AccessRules.flag(value, false)) {
            return null;
        }
        Region region = manager.highestAt(location);
        return region == null || manager.allows(region, player.getUniqueId(), TrustLevel.BUILD) ? null : region;
    }

    private static final java.util.Map<UUID, Long> PROTECTED_NOTICES = new java.util.concurrent.ConcurrentHashMap<>();

    public static void protectedNotice(Translator t, GuardConfig config, Player player, Region region, TranslationKey key, Material block) {
        long now = System.currentTimeMillis();
        long cooldown = ProtectedBlocks.from(config).noticeCooldownSeconds() * 1000L;
        Long last = PROTECTED_NOTICES.get(player.getUniqueId());
        if (last != null && now - last < cooldown) {
            return;
        }
        PROTECTED_NOTICES.put(player.getUniqueId(), now);
        String owner = region.owners().stream().findFirst().map(id -> ClaimCommand.nameOf(null, id)).orElse("-");
        Messages.deliver(player, key, Messages.of(t, key, "{block}", displayName(t, region), owner)
                .replaceText(b -> b.matchLiteral("{block}").replacement(Component.translatable(block.translationKey()))));
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getClickedBlock() == null || NexusLink.shouldSkipAuth(event.getPlayer())) {
            return;
        }
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK && event.getAction() != Action.LEFT_CLICK_BLOCK) {
            return;
        }
        TrustLevel needed = event.getClickedBlock().getState(false) instanceof InventoryHolder ? TrustLevel.CONTAINER : TrustLevel.ACCESS;
        if (denied(event.getPlayer(), event.getClickedBlock().getLocation(), needed, "interact",
                needed == TrustLevel.CONTAINER ? "chest-access" : "use")) {
            event.setUseInteractedBlock(Event.Result.DENY);
            event.setUseItemInHand(Event.Result.DENY);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPvP(EntityDamageByEntityEvent event) {
        Player attacker = attacker(event.getDamager());
        if (!(event.getEntity() instanceof Player victim) || attacker == null) {
            return;
        }
        if (NexusLink.shouldSkipAuth(victim) || NexusLink.shouldSkipAuth(attacker)) {
            return;
        }
        if (flagDenied(victim.getLocation(), "pvp")) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBucketEmpty(PlayerBucketEmptyEvent event) {
        if (!NexusLink.shouldSkipAuth(event.getPlayer())
                && denied(event.getPlayer(), event.getBlock().getLocation(), TrustLevel.BUILD, "build")) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBucketFill(PlayerBucketFillEvent event) {
        if (!NexusLink.shouldSkipAuth(event.getPlayer())
                && denied(event.getPlayer(), event.getBlock().getLocation(), TrustLevel.BUILD, "build")) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHangingBreak(HangingBreakByEntityEvent event) {
        Player player = attacker(event.getRemover());
        if (player != null && !NexusLink.shouldSkipAuth(player)
                && denied(player, event.getEntity().getLocation(), TrustLevel.BUILD, "build")) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityInteract(PlayerInteractEntityEvent event) {
        Entity target = event.getRightClicked();
        if (target instanceof Player || NexusLink.shouldSkipAuth(event.getPlayer())) {
            return;
        }
        TrustLevel needed = target instanceof Hanging || target instanceof ArmorStand ? TrustLevel.BUILD : TrustLevel.CONTAINER;
        if (denied(event.getPlayer(), target.getLocation(), needed, "interact",
                needed == TrustLevel.CONTAINER ? "chest-access" : "use")) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onArmorStand(PlayerArmorStandManipulateEvent event) {
        if (!NexusLink.shouldSkipAuth(event.getPlayer())
                && denied(event.getPlayer(), event.getRightClicked().getLocation(), TrustLevel.BUILD, "build")) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityDamage(EntityDamageByEntityEvent event) {
        Player attacker = attacker(event.getDamager());
        Entity victim = event.getEntity();
        if (attacker == null || victim instanceof Player || victim instanceof Enemy || NexusLink.shouldSkipAuth(attacker)) {
            return;
        }
        TrustLevel needed = victim instanceof Hanging || victim instanceof ArmorStand ? TrustLevel.BUILD : TrustLevel.CONTAINER;
        if (denied(attacker, victim.getLocation(), needed, "build")) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onLiquidFlow(BlockFromToEvent event) {
        if (crossesInto(event.getBlock().getLocation(), event.getToBlock().getLocation())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent event) {
        if (pistonCrosses(event.getBlock(), event.getBlocks(), event.getDirection())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent event) {
        if (pistonCrosses(event.getBlock(), event.getBlocks(), event.getDirection())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onMobGrief(EntityChangeBlockEvent event) {
        if (event.getEntity() instanceof Enemy && flagDenied(event.getBlock().getLocation(), "mob-griefing")) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onExplosionDamage(org.bukkit.event.entity.EntityDamageEvent event) {
        org.bukkit.event.entity.EntityDamageEvent.DamageCause cause = event.getCause();
        if ((cause == org.bukkit.event.entity.EntityDamageEvent.DamageCause.BLOCK_EXPLOSION
                || cause == org.bukkit.event.entity.EntityDamageEvent.DamageCause.ENTITY_EXPLOSION)
                && flagDenied(event.getEntity().getLocation(), "explosions")) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHangingExplode(org.bukkit.event.hanging.HangingBreakEvent event) {
        if (event.getCause() == org.bukkit.event.hanging.HangingBreakEvent.RemoveCause.EXPLOSION
                && flagDenied(event.getEntity().getLocation(), "explosions")) {
            event.setCancelled(true);
        }
    }

    private boolean pistonCrosses(Block piston, java.util.List<Block> moved, BlockFace direction) {
        Location origin = piston.getLocation();
        for (Block block : moved) {
            if (crossesInto(origin, block.getLocation()) || crossesInto(origin, block.getRelative(direction).getLocation())) {
                return true;
            }
        }
        return false;
    }

    boolean crossesInto(Location from, Location to) {
        Region target = regionManager.highestAt(to);
        if (target == null) {
            return false;
        }
        Region source = regionManager.highestAt(from);
        return source == null || !source.id().equals(target.id());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSpawn(CreatureSpawnEvent event) {
        if (!(event.getEntity() instanceof Enemy)) {
            return;
        }
        switch (event.getSpawnReason()) {
            case NATURAL, REINFORCEMENTS, PATROL, VILLAGE_INVASION -> {
                if (flagDenied(event.getLocation(), "mob-spawning")) {
                    event.setCancelled(true);
                }
            }
            default -> {
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onIgnite(BlockIgniteEvent event) {
        Player player = event.getPlayer();
        if (player != null) {
            Region region = regionManager.highestAt(event.getBlock().getLocation());
            if (region == null || regionManager.allows(region, player.getUniqueId(), TrustLevel.BUILD)
                    || player.hasPermission(Permissions.BYPASS.node())) {
                return;
            }
        }
        if (flagDenied(event.getBlock().getLocation(), "fire")) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBurn(BlockBurnEvent event) {
        if (flagDenied(event.getBlock().getLocation(), "fire")) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        event.blockList().removeIf(this::explosionDenied);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        event.blockList().removeIf(this::explosionDenied);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        Location to = event.getTo();
        Location from = event.getFrom();
        if (to.getBlockX() == from.getBlockX() && to.getBlockZ() == from.getBlockZ() && to.getWorld() == from.getWorld()) {
            return;
        }
        Player player = event.getPlayer();
        if (NexusLink.shouldSkipAuth(player)) {
            return;
        }
        Region region = regionManager.highestAt(to);
        Region origin = regionManager.highestAt(from);
        boolean changed = !java.util.Objects.equals(region == null ? null : region.id(), origin == null ? null : origin.id());
        if (changed && entryDenied(player, region, to)) {
            event.setCancelled(true);
            Messages.send(player, translator.get(), TranslationKey.CLAIM_ENTRY_DENIED);
            return;
        }
        if (changed) {
            if (!sameTree(origin, region)) {
                announce(player, origin, "farewell");
                announce(player, region, "greeting");
            }
            if (region != null && entryTitles.getAsBoolean()) {
                player.showTitle(net.kyori.adventure.title.Title.title(Component.text(displayName(translator.get(), region)), Component.empty(),
                        net.kyori.adventure.title.Title.Times.times(java.time.Duration.ofMillis(250), java.time.Duration.ofMillis(1500),
                                java.time.Duration.ofMillis(500))));
            }
        }
    }

    static boolean sameTree(Region a, Region b) {
        if (a == null || b == null) {
            return false;
        }
        return a.id().equals(b.parent()) || b.id().equals(a.parent()) || (a.parent() != null && a.parent().equals(b.parent()));
    }

    private boolean entryDenied(Player player, Region region, Location to) {
        if (region == null || player.hasPermission(Permissions.BYPASS.node())
                || regionManager.allows(region, player.getUniqueId(), TrustLevel.ACCESS)) {
            return false;
        }
        return flagDenied(to, "entry");
    }

    static String displayName(Translator t, Region region) {
        String[] parts = region.name().split("[|]");
        if (region.flags().get(dev.zellys.guard.claim.ClaimInfo.NAME_FLAG) != null) {
            return dev.zellys.guard.claim.ClaimInfo.label(region);
        }
        if (parts.length > 1 && "claim".equals(parts[0])) {
            return t.get(TranslationKey.REGION_TITLE_CLAIM, parts[1]);
        }
        if (parts.length > 1 && "subclaim".equals(parts[0])) {
            return t.get(TranslationKey.REGION_TITLE_SUBCLAIM, parts[1]);
        }
        if (parts.length > 1 && "stone".equals(parts[0])) {
            return t.get(TranslationKey.REGION_TITLE_STONE);
        }
        return region.name();
    }

    private Supplier<dev.zellys.guard.config.GuardConfig> announceConfig = () -> null;
    private final java.util.Map<UUID, Long> lastAnnounce = new java.util.concurrent.ConcurrentHashMap<>();

    public void setAnnounceConfig(Supplier<dev.zellys.guard.config.GuardConfig> config) {
        this.announceConfig = config;
    }

    private void announce(Player player, Region region, String flag) {
        Object text = region == null ? null : region.flags().get(flag);
        if (text == null || text.toString().isBlank() || !region.flags().bool(flag + "-enabled", true)) {
            return;
        }
        dev.zellys.guard.config.GuardConfig cfg = announceConfig.get();
        if (cfg != null && !cfg.claimsBool("greetings.enabled", true)) {
            return;
        }
        long now = System.currentTimeMillis();
        long cooldown = cfg == null ? 0L : Math.max(0, cfg.claimsInt("greetings.cooldown_seconds", 3)) * 1000L;
        Long last = lastAnnounce.get(player.getUniqueId());
        if (cooldown > 0 && last != null && now - last < cooldown && "greeting".equals(flag)) {
            return;
        }
        lastAnnounce.put(player.getUniqueId(), now);
        String raw = text.toString();
        if (cfg != null && !cfg.claimsBool("greetings.allow_colors", true)) {
            raw = raw.replaceAll("[&§][0-9a-fk-orA-FK-OR]", "");
        }
        Component line = LegacyComponentSerializer.legacyAmpersand().deserialize(raw);
        TranslationKey key = "greeting".equals(flag)
                ? TranslationKey.CLAIM_GREETING_MESSAGE : TranslationKey.CLAIM_FAREWELL_MESSAGE;
        Messages.deliver(player, key, Messages.prefixed(line));
    }

    private boolean explosionDenied(Block block) {
        return flagDenied(block.getLocation(), "explosions");
    }

    boolean flagDenied(Location location, String flag) {
        Object value = regionManager.flagAt(location, flag);
        return value != null && !AccessRules.flag(value, true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent event) {
        if (explicitlyDenied(event.getPlayer(), event.getPlayer().getLocation(), "item-drop")) {
            event.setCancelled(true);
            Messages.send(event.getPlayer(), translator.get(), TranslationKey.REGION_DENIED);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent event) {
        if (event.getEntity() instanceof Player player && explicitlyDenied(player, event.getItem().getLocation(), "item-pickup")) {
            event.setCancelled(true);
        }
    }

    boolean explicitlyDenied(Player player, Location location, String flag) {
        if (NexusLink.shouldSkipAuth(player) || player.hasPermission(Permissions.BYPASS.node()) || !flagDenied(location, flag)) {
            return false;
        }
        Region region = regionManager.highestAt(location);
        return region == null || !regionManager.allows(region, player.getUniqueId(), TrustLevel.ACCESS);
    }

    private static Player attacker(Entity damager) {
        if (damager instanceof Player player) {
            return player;
        }
        if (damager instanceof Projectile projectile && projectile.getShooter() instanceof Player shooter) {
            return shooter;
        }
        return null;
    }

    boolean denied(Player player, Location location, TrustLevel needed, String... flags) {
        if (player.hasPermission(Permissions.BYPASS.node())) {
            return false;
        }
        boolean explicitDeny = false;
        for (String flag : flags) {
            Object value = regionManager.flagAt(location, flag);
            if (value != null) {
                if (AccessRules.flag(value, false)) {
                    return false;
                }
                explicitDeny = true;
            }
        }
        Region region = regionManager.highestAt(location);
        if (region == null) {
            if (!explicitDeny) {
                return false;
            }
        } else if (regionManager.allows(region, player.getUniqueId(), needed)) {
            return false;
        }
        Messages.send(player, translator.get(), TranslationKey.REGION_DENIED);
        return true;
    }
}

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
package dev.zellys.guard.world;

import dev.zellys.guard.Permissions;
import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.common.world.WorldProfile;
import dev.zellys.guard.thread.ThreadRouter;
import java.util.Arrays;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.IntSupplier;
import org.bukkit.Difficulty;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.WorldBorder;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.hanging.HangingBreakEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.world.WorldLoadEvent;

public final class WorldRules implements Listener {
    private static final Set<SpawnReason> NATURAL = Set.of(
            SpawnReason.NATURAL, SpawnReason.JOCKEY, SpawnReason.MOUNT, SpawnReason.PATROL,
            SpawnReason.RAID, SpawnReason.REINFORCEMENTS, SpawnReason.VILLAGE_INVASION, SpawnReason.NETHER_PORTAL,
            SpawnReason.TRAP);

    private final ZellysGuard plugin;
    private final WorldProfileService profiles;

    public WorldRules(ZellysGuard plugin, WorldProfileService profiles) {
        this.plugin = plugin;
        this.profiles = profiles;
    }

    public void applyAll() {
        ThreadRouter.global(plugin, () -> plugin.getServer().getWorlds().forEach(this::apply));
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            ThreadRouter.owner(plugin, player, () -> applyGameMode(player));
        }
    }

    void apply(World world) {
        profiles.forWorld(world.getName()).ifPresent(profile -> {
            difficulty(profile).ifPresent(world::setDifficulty);
            if (profile.borderSize() > 0) {
                WorldBorder border = world.getWorldBorder();
                border.setCenter(profile.borderCenterX(), profile.borderCenterZ());
                border.setSize(profile.borderSize());
            }
        });
    }

    void applyGameMode(Player player) {
        profiles.forWorld(player.getWorld().getName()).flatMap(WorldRules::gameMode).ifPresent(mode -> {
            if (player.getGameMode() != mode && !Permissions.BYPASS.has(player, plugin)) {
                player.setGameMode(mode);
            }
        });
    }

    static Optional<Difficulty> difficulty(WorldProfile profile) {
        return Arrays.stream(Difficulty.values()).filter(d -> d.name().equalsIgnoreCase(profile.difficulty())).findFirst();
    }

    static Optional<GameMode> gameMode(WorldProfile profile) {
        return Arrays.stream(GameMode.values()).filter(m -> m.name().equalsIgnoreCase(profile.gameMode())).findFirst();
    }

    static Location respawnPoint(WorldProfile profile, World died, Function<String, World> lookup) {
        boolean elsewhere = !profile.respawnWorld().isBlank();
        World target = elsewhere ? lookup.apply(profile.respawnWorld()) : died;
        boolean point = profile.spawnX() != null && profile.spawnY() != null && profile.spawnZ() != null;
        if (target == null || !elsewhere && !point) {
            return null;
        }
        return point ? new Location(target, profile.spawnX(), profile.spawnY(), profile.spawnZ(),
                profile.spawnYaw(), profile.spawnPitch()) : target.getSpawnLocation();
    }

    public static TranslationKey lockDenial(WorldProfile profile, IntSupplier locksHere) {
        if (profile == null) {
            return null;
        }
        if (!profile.blockProtReloadedEnabled()) {
            return TranslationKey.WORLDS_LOCKS_BLOCKED;
        }
        return profile.maxLocks() > 0 && locksHere.getAsInt() >= profile.maxLocks()
                ? TranslationKey.WORLDS_LOCKS_LIMIT : null;
    }

    private boolean blocksExplosions(World world) {
        return profiles.forWorld(world.getName()).map(profile -> !profile.explosions()).orElse(false);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        if (blocksExplosions(event.getLocation().getWorld())) {
            event.blockList().clear();
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        if (blocksExplosions(event.getBlock().getWorld())) {
            event.blockList().clear();
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHangingBreak(HangingBreakEvent event) {
        if (event.getCause() == HangingBreakEvent.RemoveCause.EXPLOSION && blocksExplosions(event.getEntity().getWorld())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSpawn(CreatureSpawnEvent event) {
        if (NATURAL.contains(event.getSpawnReason()) && profiles.forWorld(event.getLocation().getWorld().getName())
                .map(profile -> !profile.mobSpawning()).orElse(false)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onRespawn(PlayerRespawnEvent event) {
        if (event.getRespawnReason() != PlayerRespawnEvent.RespawnReason.DEATH || event.isBedSpawn() || event.isAnchorSpawn()) {
            return;
        }
        World died = event.getPlayer().getWorld();
        profiles.forWorld(died.getName())
                .map(profile -> respawnPoint(profile, died, plugin.getServer()::getWorld))
                .ifPresent(event::setRespawnLocation);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onJoin(PlayerJoinEvent event) {
        applyGameMode(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onChangedWorld(PlayerChangedWorldEvent event) {
        applyGameMode(event.getPlayer());
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        apply(event.getWorld());
    }
}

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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.common.world.WorldProfile;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.Difficulty;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.WorldBorder;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WorldRulesTest {

    @TempDir
    Path root;

    private final List<String> calls = new ArrayList<>();
    private WorldProfileEditor editor;
    private WorldProfileService service;
    private WorldRules rules;

    @BeforeEach
    void setUp() throws Exception {
        Path file = root.resolve("modules/world/worlds/config.yml");
        Files.createDirectories(file.getParent());
        try (var bundled = WorldRules.class.getResourceAsStream("/modules/worlds/config.yml")) {
            Files.copy(bundled, file);
        }
        editor = new WorldProfileEditor(root.toFile());
        editor.setEnabled(true);
        service = new WorldProfileService(null, root.toFile());
        service.load();
        rules = new WorldRules(null, service);
    }

    private WorldProfile set(String... pairs) {
        for (int i = 0; i < pairs.length; i += 2) {
            assertEquals(WorldProfileEditor.Result.OK, editor.set("pvp", pairs[i], pairs[i + 1]), pairs[i]);
        }
        service.load();
        return service.forWorld("world_pvp").orElseThrow();
    }

    @SuppressWarnings("unchecked")
    private static <T> T proxy(Class<T> type, Map<String, Object> answers, List<String> calls) {
        return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, (self, method, args) -> {
            if (method.getName().startsWith("set")) {
                calls.add(method.getName() + (args == null ? "" : List.of(args).toString()));
                return method.getReturnType() == boolean.class ? false : null;
            }
            if (answers.containsKey(method.getName())) {
                return answers.get(method.getName());
            }
            if (method.getName().equals("equals")) {
                return self == args[0];
            }
            if (method.getName().equals("hashCode")) {
                return System.identityHashCode(self);
            }
            return method.getReturnType() == boolean.class ? false : null;
        });
    }

    private World world(String name) {
        Map<String, Object> answers = new HashMap<>();
        answers.put("getName", name);
        answers.put("getWorldBorder", proxy(WorldBorder.class, Map.of(), calls));
        World[] self = new World[1];
        self[0] = proxy(World.class, answers, calls);
        answers.put("getSpawnLocation", new Location(self[0], 1, 2, 3));
        return self[0];
    }

    @Test
    void theShippedProfilesChangeNothingInTheWorld() {
        rules.apply(world("world_pvp"));
        WorldProfile profile = service.forWorld("world_pvp").orElseThrow();
        assertEquals(List.of(), calls);
        assertNull(WorldRules.respawnPoint(profile, world("world_pvp"), name -> null));
        assertEquals(true, WorldRules.gameMode(profile).isEmpty());
        assertNull(WorldRules.lockDenial(profile, () -> 100_000));
        assertEquals(true, profile.explosions());
        assertEquals(true, profile.mobSpawning());
    }

    @Test
    void difficultyIsSetOnTheAssignedWorldOnly() {
        set("difficulty", "peaceful");
        rules.apply(world("pvp"));
        assertEquals(List.of(), calls);
        rules.apply(world("world_pvp"));
        assertEquals(List.of("setDifficulty[" + Difficulty.PEACEFUL + "]"), calls);
        set("difficulty", "-");
        calls.clear();
        rules.apply(world("world_pvp"));
        assertEquals(List.of(), calls);
    }

    @Test
    void borderSizeAndCentreAreSet() {
        set("border.size", "500", "border.center-x", "10", "border.center-z", "-20");
        rules.apply(world("world_pvp"));
        assertEquals(List.of("setCenter[10.0, -20.0]", "setSize[500.0]"), calls);
    }

    @Test
    void gameModeAppliesUnlessThePlayerHasBypass() {
        set("game-mode", "adventure");
        Map<String, Object> answers = new HashMap<>(Map.of("getWorld", world("world_pvp"), "getGameMode", GameMode.SURVIVAL));
        rules.applyGameMode(proxy(Player.class, answers, calls));
        assertEquals(List.of("setGameMode[ADVENTURE]"), calls);
        calls.clear();
        answers.put("hasPermission", true);
        rules.applyGameMode(proxy(Player.class, answers, calls));
        assertEquals(List.of(), calls);
    }

    @Test
    void respawnUsesTheRespawnWorldAndPoint() {
        World died = world("world_pvp");
        World lobby = world("lobby");
        Location elsewhere = WorldRules.respawnPoint(set("respawn-world", "lobby"), died, name -> lobby);
        assertSame(lobby, elsewhere.getWorld());
        assertEquals(1, elsewhere.getX());
        assertNull(WorldRules.respawnPoint(set("respawn-world", "gone"), died, name -> null));
        WorldProfile point = set("respawn-world", "-", "spawn.x", "5", "spawn.y", "70", "spawn.z", "-5",
                "spawn.yaw", "90", "spawn.pitch", "10");
        Location here = WorldRules.respawnPoint(point, died, name -> lobby);
        assertSame(died, here.getWorld());
        assertEquals(5, here.getX());
        assertEquals(70, here.getY());
        assertEquals(-5, here.getZ());
        assertEquals(90f, here.getYaw());
        assertEquals(10f, here.getPitch());
        assertNull(WorldRules.respawnPoint(set("spawn.y", "-"), died, name -> lobby));
    }

    @Test
    void locksCanBeDisabledOrLimited() {
        assertEquals(TranslationKey.WORLDS_LOCKS_BLOCKED,
                WorldRules.lockDenial(set("blockprot-reloaded.enabled", "false"), () -> 0));
        WorldProfile limited = set("blockprot-reloaded.enabled", "true", "blockprot-reloaded.max-locks", "2");
        assertNull(WorldRules.lockDenial(limited, () -> 1));
        assertEquals(TranslationKey.WORLDS_LOCKS_LIMIT, WorldRules.lockDenial(limited, () -> 2));
        assertNull(WorldRules.lockDenial(null, () -> 2));
    }

    @Test
    void pranksFollowTheProfileOfTheWorld() {
        assertEquals(false, service.pranksAllowed("world_peaceful"));
        assertEquals(true, service.pranksAllowed("world_pvp"));
        assertEquals(true, service.pranksAllowed("peaceful"));
    }

    @Test
    void naturalSpawningCanBeTurnedOff() {
        set("mob-spawning", "false");
        World here = world("world_pvp");
        Location at = new Location(here, 0, 64, 0);
        LivingEntity mob = proxy(LivingEntity.class, Map.of("getLocation", at), calls);
        CreatureSpawnEvent natural = new CreatureSpawnEvent(mob, SpawnReason.NATURAL);
        CreatureSpawnEvent egg = new CreatureSpawnEvent(mob, SpawnReason.SPAWNER_EGG);
        rules.onSpawn(natural);
        rules.onSpawn(egg);
        assertEquals(true, natural.isCancelled());
        assertEquals(false, egg.isCancelled());
        assertSame(here, at.getWorld());
    }

    @Test
    void explosionsCanBeTurnedOff() {
        set("explosions", "false");
        World world = world("world_pvp");
        var entity = proxy(org.bukkit.entity.Entity.class, Map.of(), calls);
        var blocks = new ArrayList<org.bukkit.block.Block>();
        blocks.add(proxy(org.bukkit.block.Block.class, Map.of(), calls));
        var event = new org.bukkit.event.entity.EntityExplodeEvent(entity, new Location(world, 0, 0, 0), blocks, 1f,
                org.bukkit.ExplosionResult.DESTROY);
        rules.onEntityExplode(event);
        assertEquals(0, event.blockList().size());
        assertSame(world, event.getLocation().getWorld());
    }
}

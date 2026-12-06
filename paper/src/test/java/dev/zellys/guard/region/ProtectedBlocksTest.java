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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Proxy;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

class ProtectedBlocksTest {
    private static final World WORLD = (World) Proxy.newProxyInstance(World.class.getClassLoader(), new Class<?>[] {World.class},
            (proxy, method, args) -> switch (method.getName()) {
                case "equals" -> proxy == args[0];
                case "hashCode" -> 7;
                case "getName" -> "world";
                default -> null;
            });

    private static Player player(UUID id) {
        return (Player) Proxy.newProxyInstance(Player.class.getClassLoader(), new Class<?>[] {Player.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getUniqueId" -> id;
                    case "hasPermission" -> false;
                    default -> null;
                });
    }

    private static Region region(String name, UUID owner, Map<UUID, TrustLevel> trust) {
        Set<UUID> owners = ConcurrentHashMap.newKeySet();
        owners.add(owner);
        return new Region(UUID.randomUUID(), name, 5, null, owners, new ConcurrentHashMap<>(trust), new RegionFlags(),
                new Cuboid(0, -64, 0, 10, 319, 10, WORLD), 0L, 0L, null);
    }

    @Test
    void defaultsCoverTheListedMaterialsShulkerBoxesAndContainers() {
        ProtectedBlocks rules = ProtectedBlocks.from(null);

        assertTrue(rules.matches(Material.SPAWNER, false, false));
        assertTrue(rules.matches(Material.RED_SHULKER_BOX, false, false));
        assertTrue(rules.matches(Material.CHEST, true, false));
        assertTrue(rules.matches(Material.OAK_DOOR, false, true));
        assertFalse(rules.matches(Material.STONE, false, false));
    }

    @Test
    void eachSourceCanBeTurnedOff() {
        ProtectedBlocks rules = new ProtectedBlocks(false, false, Set.of("BEACON"), Set.of(), false, 3);

        assertFalse(rules.matches(Material.OAK_DOOR, false, true));
        assertFalse(rules.matches(Material.CHEST, true, false));
        assertFalse(rules.matches(Material.SHULKER_BOX, false, false));
        assertTrue(rules.matches(Material.BEACON, false, false));
    }

    @Test
    void theFlagProtectsByDefaultAndSitsRightAfterBuild() {
        assertTrue(FlagRegistry.protectsByDefault("protected-blocks", null));
        assertFalse(FlagRegistry.protectsByDefault("protected-blocks",
                (key, def) -> !key.equals("default_protection.protected_blocks")));
        assertEquals("protected-blocks", FlagRegistry.ids().get(FlagRegistry.ids().indexOf("build") + 1));
    }

    @Test
    void publicBuildStillStopsVisitorsFromProtectedBlocks() {
        UUID owner = UUID.randomUUID();
        UUID builder = UUID.randomUUID();
        UUID chestOnly = UUID.randomUUID();
        RegionManager manager = new RegionManager();
        manager.setFlagDefaults((key, def) -> def);
        Region claim = region("claim|A|1", owner, Map.of(builder, TrustLevel.BUILD, chestOnly, TrustLevel.CONTAINER));
        claim.flags().set("build", true);
        manager.addRegion(claim);
        Location inside = new Location(WORLD, 5, 64, 5);

        assertEquals(claim, RegionListener.protectedBlocksRegion(manager, player(UUID.randomUUID()), inside));
        assertEquals(claim, RegionListener.protectedBlocksRegion(manager, player(chestOnly), inside));
        assertNull(RegionListener.protectedBlocksRegion(manager, player(builder), inside));
        assertNull(RegionListener.protectedBlocksRegion(manager, player(owner), inside));
        assertNull(RegionListener.protectedBlocksRegion(manager, player(UUID.randomUUID()), new Location(WORLD, 50, 64, 5)));

        claim.flags().set("protected-blocks", true);
        assertNull(RegionListener.protectedBlocksRegion(manager, player(UUID.randomUUID()), inside));
    }

    @Test
    void adminRegionsStayOutUntilTheFlagIsSet() {
        RegionManager manager = new RegionManager();
        manager.setFlagDefaults((key, def) -> def);
        Region spawn = region("spawn", UUID.randomUUID(), Map.of());
        manager.addRegion(spawn);
        Location inside = new Location(WORLD, 5, 64, 5);

        assertNull(RegionListener.protectedBlocksRegion(manager, player(UUID.randomUUID()), inside));
        spawn.flags().set("protected-blocks", false);
        assertEquals(spawn, RegionListener.protectedBlocksRegion(manager, player(UUID.randomUUID()), inside));
    }
}

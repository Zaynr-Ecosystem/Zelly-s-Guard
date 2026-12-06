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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.common.translation.Translator;
import dev.zellys.guard.region.Cuboid;
import dev.zellys.guard.region.Region;
import dev.zellys.guard.region.RegionFlags;
import dev.zellys.guard.region.RegionManager;
import dev.zellys.guard.region.TrustLevel;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import sun.misc.Unsafe;

final class ClaimGeometryTest {
    @TempDir
    Path tempDir;

    private ZellysGuard plugin;
    private World world;
    private final UUID ownerId = UUID.randomUUID();
    private final List<Object> messages = new ArrayList<>();
    private Player owner;
    private RegionManager manager;

    @BeforeEach
    void setUp() throws Exception {
        Field f = Unsafe.class.getDeclaredField("theUnsafe");
        f.setAccessible(true);
        plugin = (ZellysGuard) ((Unsafe) f.get(null)).allocateInstance(ZellysGuard.class);
        Field translator = ZellysGuard.class.getDeclaredField("translator");
        translator.setAccessible(true);
        translator.set(plugin, new Translator(tempDir, "en", "missing"));
        world = (World) Proxy.newProxyInstance(World.class.getClassLoader(), new Class<?>[] {World.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getName" -> "world";
                    case "equals" -> proxy == args[0];
                    case "hashCode" -> 7;
                    default -> null;
                });
        owner = (Player) Proxy.newProxyInstance(Player.class.getClassLoader(), new Class<?>[] {Player.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getUniqueId" -> ownerId;
                    case "getName" -> "Owner";
                    case "hasPermission" -> false;
                    case "sendMessage" -> messages.add(args[0]);
                    case "equals" -> proxy == args[0];
                    case "hashCode" -> 3;
                    default -> null;
                });
        manager = new RegionManager();
    }

    private Region claim(String name, UUID parent, int minX, int minZ, int maxX, int maxZ) {
        Set<UUID> owners = ConcurrentHashMap.newKeySet();
        owners.add(ownerId);
        Region region = new Region(UUID.randomUUID(), name, 5, parent, owners, new ConcurrentHashMap<>(),
                new RegionFlags(), new Cuboid(minX, -64, minZ, maxX, 319, maxZ, world), 0L, 0L, null);
        manager.addRegion(region);
        return region;
    }

    private Location at(int x, int z) {
        return new Location(world, x, 64, z);
    }

    private Cuboid shape(Region region) {
        return (Cuboid) manager.getRegion(region.id()).shape();
    }

    @Test
    void resizeMovesTheDraggedCornerAndKeepsTheId() {
        Region claim = claim("claim|Owner|0_0", null, 0, 0, 9, 9);
        assertTrue(ClaimTool.resizeClaim(plugin, manager, null, owner, claim, at(0, 0), at(19, 14)));
        Cuboid c = shape(claim);
        assertEquals(19, c.maxX());
        assertEquals(14, c.maxZ());
        assertEquals(0, c.minX());
    }

    @Test
    void resizeRefusesOverlapTooSmallAndCuttingASubdivision() {
        Region claim = claim("claim|Owner|0_0", null, 0, 0, 9, 9);
        claim("claim|Other|20_0", null, 20, 0, 29, 9);
        assertFalse(ClaimTool.resizeClaim(plugin, manager, null, owner, claim, at(0, 0), at(25, 9)));
        assertFalse(ClaimTool.resizeClaim(plugin, manager, null, owner, claim, at(0, 0), at(1, 1)));
        claim("subclaim|Owner|6_6", claim.id(), 6, 6, 9, 9);
        assertFalse(ClaimTool.resizeClaim(plugin, manager, null, owner, claim, at(0, 0), at(7, 9)));
        assertTrue(ClaimTool.resizeClaim(plugin, manager, null, owner, claim, at(0, 0), at(12, 12)));
        assertEquals(12, shape(claim).maxX());
    }

    @Test
    void subdivisionMustSitInsideTheParentWithoutOverlappingSiblings() {
        Region claim = claim("claim|Owner|0_0", null, 0, 0, 19, 19);
        assertTrue(ClaimTool.createSubdivision(plugin, manager, null, owner, at(1, 1), at(5, 5)));
        assertFalse(ClaimTool.createSubdivision(plugin, manager, null, owner, at(4, 4), at(8, 8)));
        assertFalse(ClaimTool.createSubdivision(plugin, manager, null, owner, at(15, 15), at(25, 25)));
        assertFalse(ClaimTool.createSubdivision(plugin, manager, null, owner, at(40, 40), at(45, 45)));
        List<Region> children = manager.childrenOf(claim.id());
        assertEquals(1, children.size());
        Region child = children.get(0);
        assertTrue(child.name().startsWith("subclaim|Owner|"));
        assertEquals(claim.priority() + 1, child.priority());
    }

    @Test
    void subdivisionsInheritTrustUnlessInheritIsDenied() {
        Region claim = claim("claim|Owner|0_0", null, 0, 0, 19, 19);
        Region sub = claim("subclaim|Owner|1_1", claim.id(), 1, 1, 5, 5);
        UUID friend = UUID.randomUUID();
        claim.trust().put(friend, TrustLevel.BUILD);
        assertTrue(manager.allows(sub, friend, TrustLevel.BUILD));
        assertFalse(manager.allows(sub, friend, TrustLevel.MANAGE));
        sub.flags().set("inherit", false);
        assertFalse(manager.allows(sub, friend, TrustLevel.ACCESS));
        sub.trust().put(friend, TrustLevel.CONTAINER);
        assertTrue(manager.allows(sub, friend, TrustLevel.CONTAINER));
    }

    @Test
    void expiryRemovesOnlyClaimsWhoseOwnersAreAllInactive() {
        Region old = claim("claim|Owner|0_0", null, 0, 0, 9, 9);
        claim("subclaim|Owner|1_1", old.id(), 1, 1, 3, 3);
        Region admin = claim("spawn", null, 100, 100, 110, 110);
        long now = 100L * 86_400_000L;
        Map<UUID, Long> seen = Map.of(ownerId, now - 31L * 86_400_000L);
        List<Region> expired = ClaimExpiry.expired(manager, id -> seen.getOrDefault(id, 0L), now, 30);
        assertEquals(List.of(old), expired);
        assertTrue(ClaimExpiry.expired(manager, id -> now - 86_400_000L, now, 30).isEmpty());
        ClaimExpiry.removeWithChildren(manager, null, old);
        assertEquals(List.of(admin), List.copyOf(manager.all()));
    }

    @Test
    void claimsStartAtTheWorldFloorUnlessVerticalExpansionIsOff() {
        assertEquals(-64, ClaimTool.claimFloor(true, -64, 70));
        assertEquals(65, ClaimTool.claimFloor(false, -64, 70));
        assertEquals(-64, ClaimTool.claimFloor(false, -64, -62));
    }
}

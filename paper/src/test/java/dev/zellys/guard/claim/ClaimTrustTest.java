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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.zellys.guard.dialog.ClaimMenuDialog;
import dev.zellys.guard.region.Cuboid;
import dev.zellys.guard.region.Region;
import dev.zellys.guard.region.RegionFlags;
import dev.zellys.guard.region.RegionManager;
import dev.zellys.guard.region.TrustLevel;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.junit.jupiter.api.Test;

class ClaimTrustTest {
    private static Region claim(UUID owner, int size) {
        Set<UUID> owners = ConcurrentHashMap.newKeySet();
        owners.add(owner);
        return new Region(UUID.randomUUID(), "claim|Owner|0_0", 5, null, owners, new ConcurrentHashMap<>(),
                new RegionFlags(), new Cuboid(0, -64, 0, size - 1, 319, size - 1, null), 0L, 0L, null);
    }

    @Test
    void trustLevelsAreOrderedPerAction() {
        UUID owner = UUID.randomUUID();
        UUID guest = UUID.randomUUID();
        Region region = claim(owner, 10);
        assertEquals(TrustLevel.OWNER, region.levelOf(owner));
        assertFalse(region.allows(guest, TrustLevel.ACCESS));

        region.trust().put(guest, TrustLevel.CONTAINER);
        assertTrue(region.allows(guest, TrustLevel.ACCESS));
        assertTrue(region.allows(guest, TrustLevel.CONTAINER));
        assertFalse(region.allows(guest, TrustLevel.BUILD));
        assertTrue(region.members().contains(guest));

        region.trust().put(guest, TrustLevel.MANAGE);
        assertTrue(region.allows(guest, TrustLevel.BUILD));
        assertFalse(region.allows(guest, TrustLevel.OWNER));
    }

    @Test
    void parsesStoredLevelsCaseInsensitively() {
        assertEquals(TrustLevel.BUILD, TrustLevel.parse("build"));
        assertEquals(TrustLevel.MANAGE, TrustLevel.parse(" MANAGE "));
        assertNull(TrustLevel.parse("member"));
        assertFalse(TrustLevel.grantable().contains(TrustLevel.OWNER));
        assertFalse(TrustLevel.grantable().contains(TrustLevel.NONE));
    }

    @Test
    void usedBlocksCountOnlyOwnedClaims() {
        UUID owner = UUID.randomUUID();
        RegionManager manager = new RegionManager();
        Region first = claim(owner, 10);
        Region other = claim(UUID.randomUUID(), 5);
        assertEquals(0, ClaimBlocks.used(manager, owner));
        manager.addRegion(first);
        manager.addRegion(other);
        manager.addRegion(claim(owner, 4));
        assertEquals(116, ClaimBlocks.used(manager, owner));
        assertEquals(25, ClaimBlocks.area((Cuboid) other.shape()));
    }

    @Test
    void flagButtonCyclesDefaultDenyAllow() {
        Region region = claim(UUID.randomUUID(), 10);
        assertEquals("deny", ClaimMenuDialog.nextStateFor(region, "fire"));
        region.flags().set("fire", "false");
        assertEquals("allow", ClaimMenuDialog.nextStateFor(region, "fire"));
        region.flags().set("fire", "true");
        assertEquals("none", ClaimMenuDialog.nextStateFor(region, "fire"));
    }
}

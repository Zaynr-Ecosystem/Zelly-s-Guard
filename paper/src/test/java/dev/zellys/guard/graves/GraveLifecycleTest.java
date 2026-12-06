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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.UUID;
import org.bukkit.Location;
import org.junit.jupiter.api.Test;

final class GraveLifecycleTest {
    @Test
    void onlyTheOwnerOrABypassCanOpenAGrave() {
        GraveManager manager = new GraveManager();
        UUID owner = UUID.randomUUID();
        GraveManager.Grave grave = manager.create(owner, "Alice", new Location(null, 1, 64, 1), List.of(), 7);
        assertTrue(GraveManager.mayOpen(grave, owner, false));
        assertFalse(GraveManager.mayOpen(grave, UUID.randomUUID(), false));
        assertTrue(GraveManager.mayOpen(grave, UUID.randomUUID(), true));
        assertEquals(7, grave.xp());
        assertTrue(manager.known(grave.id().toString()));
        assertFalse(manager.known("not-a-uuid"));
    }

    @Test
    void gravesExpireAfterTheConfiguredMinutesAndNeverWhenZero() {
        GraveManager manager = new GraveManager();
        GraveManager.Grave grave = manager.create(UUID.randomUUID(), "Bob", new Location(null, 0, 64, 0), List.of(), 0);
        long now = grave.createdAt();
        assertTrue(GraveManager.expired(manager.all(), now + 59 * 60_000L, 60).isEmpty());
        assertEquals(List.of(grave), GraveManager.expired(manager.all(), now + 60 * 60_000L, 60));
        assertTrue(GraveManager.expired(manager.all(), now + 999 * 60_000L, 0).isEmpty());
        manager.expire(grave);
        assertTrue(manager.all().isEmpty());
    }
}

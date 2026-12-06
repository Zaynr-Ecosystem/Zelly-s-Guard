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

package dev.zellys.guard.logging;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.lang.reflect.Proxy;
import java.util.List;
import org.bukkit.World;
import org.bukkit.entity.EntityType;
import org.junit.jupiter.api.Test;

final class LogPagingAndRespawnTest {
    private static LogDatabase.LookupFilter page(int limit, int offset) {
        return new LogDatabase.LookupFilter(null, 0L, "world", null, null, null, null, null, limit, offset);
    }

    @Test
    void offsetSkipsEarlierPages() {
        LogDatabase db = new LogDatabase();
        for (int i = 0; i < 7; i++) {
            db.insert(new LogDatabase.LogEntry("world", i, 64, 0, "u", "Alice", "break", "STONE", "", 1_000L + i));
        }
        List<LogDatabase.LogEntry> first = db.lookup(page(3, 0));
        List<LogDatabase.LogEntry> second = db.lookup(page(3, 3));
        List<LogDatabase.LogEntry> last = db.lookup(page(3, 6));
        assertEquals(3, first.size());
        assertEquals(3, second.size());
        assertEquals(1, last.size());
        assertEquals(List.of(6, 5, 4), first.stream().map(LogDatabase.LogEntry::x).toList());
        assertEquals(List.of(3, 2, 1), second.stream().map(LogDatabase.LogEntry::x).toList());
    }

    @Test
    void killRollbackRespawnsMobsButNeverPlayers() {
        World world = (World) Proxy.newProxyInstance(World.class.getClassLoader(), new Class<?>[] {World.class},
                (proxy, method, args) -> "getName".equals(method.getName()) ? "world" : null);
        LogDatabase db = new LogDatabase();
        db.insert(new LogDatabase.LogEntry("world", 1, 64, 1, "u", "Alice", "kill", "COW", "COW", 1_000L));
        db.insert(new LogDatabase.LogEntry("world", 2, 64, 2, "u", "Alice", "kill", "PLAYER", "Bob", 2_000L));
        List<RollbackEngine.Change> plan = new RollbackEngine().plan(db, page(10, 0), world, false);
        assertEquals(1, plan.size());
        assertEquals(EntityType.COW, plan.get(0).entity());
        assertNull(plan.get(0).block());
        assertEquals(0, new RollbackEngine().plan(db, page(10, 0), world, true).size());
    }

    @Test
    void signRollbackCarriesTheLastTextWrittenBeforeTheBreak() {
        World world = (World) Proxy.newProxyInstance(World.class.getClassLoader(), new Class<?>[] {World.class},
                (proxy, method, args) -> "getName".equals(method.getName()) ? "world" : null);
        LogDatabase db = new LogDatabase();
        db.insert(new LogDatabase.LogEntry("world", 3, 64, 3, "u", "Alice", "sign", "OAK_SIGN", "old | text |  | ", 1_000L));
        db.insert(new LogDatabase.LogEntry("world", 3, 64, 3, "u", "Alice", "sign", "OAK_SIGN", "Shop | open |  | ", 2_000L));
        db.insert(new LogDatabase.LogEntry("world", 3, 64, 3, "u", "Bob", "break", "OAK_SIGN", "minecraft:oak_sign[rotation=0]", 3_000L));
        db.insert(new LogDatabase.LogEntry("world", 3, 64, 3, "u", "Alice", "sign", "OAK_SIGN", "later", 4_000L));
        List<RollbackEngine.Change> plan = new RollbackEngine().plan(db, new LogDatabase.LookupFilter("Bob", 0L, "world",
                null, null, null, null, "break", 10, 0), world, false);
        assertEquals(1, plan.size());
        assertEquals("Shop | open |  | ", plan.get(0).signText());
        assertEquals("minecraft:oak_sign[rotation=0]", plan.get(0).block());
    }
}

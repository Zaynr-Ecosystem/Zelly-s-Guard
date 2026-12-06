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
package dev.zellys.guard.player;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import dev.zellys.guard.antixray.AntiXrayModule;
import dev.zellys.guard.region.Cuboid;
import dev.zellys.guard.region.Region;
import dev.zellys.guard.region.RegionFlags;
import dev.zellys.guard.region.RegionManager;
import dev.zellys.guard.region.TrustLevel;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.World;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PlayerDataEraserTest {

    private static final UUID GONE = UUID.randomUUID();
    private static final UUID KEPT = UUID.randomUUID();

    @TempDir
    Path root;

    private final World world = (World) Proxy.newProxyInstance(World.class.getClassLoader(), new Class<?>[] {World.class},
            (self, method, args) -> switch (method.getName()) {
                case "equals" -> self == args[0];
                case "hashCode" -> 1;
                case "getName" -> "world";
                case "getUID" -> KEPT;
                default -> null;
            });

    private Region region(RegionManager manager, String name, UUID parent, Set<UUID> owners, Map<UUID, TrustLevel> trust) {
        Set<UUID> copy = ConcurrentHashMap.newKeySet();
        copy.addAll(owners);
        Region region = new Region(UUID.randomUUID(), name, 5, parent, copy, new ConcurrentHashMap<>(trust),
                new RegionFlags(), new Cuboid(0, 0, 0, 10, 10, 10, world), 0L, 0L, null);
        manager.addRegion(region);
        return region;
    }

    @Test
    void soleClaimsAndStonesGoAndEveryOtherRegionOnlyLosesThePlayer() {
        RegionManager manager = new RegionManager();
        Region claim = region(manager, "claim|Gone|0_0", null, Set.of(GONE), Map.of());
        region(manager, "subclaim|a", claim.id(), Set.of(GONE), Map.of());
        region(manager, "stone|world,1,2,3", null, Set.of(GONE), Map.of());
        Region shared = region(manager, "claim|Kept|1_1", null, Set.of(GONE, KEPT), Map.of());
        Region visited = region(manager, "claim|Kept|2_2", null, Set.of(KEPT), Map.of(GONE, TrustLevel.OWNER));
        Region server = region(manager, "spawn", null, Set.of(GONE), Map.of());
        Region untouched = region(manager, "claim|Kept|3_3", null, Set.of(KEPT), Map.of());

        int[] touched = PlayerDataEraser.regions(manager, null, GONE);

        assertEquals(3, touched[0]);
        assertEquals(3, touched[1]);
        assertEquals(4, manager.all().size());
        assertEquals(Set.of(KEPT), manager.getRegion(shared.id()).owners());
        assertEquals(Map.of(), manager.getRegion(visited.id()).trust());
        assertEquals(Set.of(), manager.getRegion(server.id()).owners());
        assertEquals(untouched, manager.getRegion(untouched.id()));
    }

    @Test
    void everyStoredRowOfThePlayerIsDeletedAndOtherRowsStay() throws Exception {
        try (Connection c = DriverManager.getConnection("jdbc:sqlite::memory:"); Statement s = c.createStatement()) {
            s.execute("CREATE TABLE claim_blocks (player_id VARCHAR(36), accrued DOUBLE, bonus INT)");
            s.execute("CREATE TABLE claim_names (player_id VARCHAR(36), name VARCHAR(32))");
            s.execute("CREATE TABLE region_members (region_id VARCHAR(36), player_id VARCHAR(36))");
            s.execute("CREATE TABLE guard_logs (actor_uuid VARCHAR(36), actor_name VARCHAR(64), created_at BIGINT)");
            for (UUID id : new UUID[] {GONE, KEPT}) {
                String name = id.equals(GONE) ? "Gone" : "Kept";
                s.execute("INSERT INTO claim_blocks VALUES ('" + id + "', 1, 1)");
                s.execute("INSERT INTO claim_names VALUES ('" + id + "', '" + name + "')");
                s.execute("INSERT INTO region_members VALUES ('r', '" + id + "')");
                s.execute("INSERT INTO guard_logs VALUES ('" + id + "', '" + name + "', 1)");
            }
            s.execute("INSERT INTO guard_logs VALUES ('', 'gone', 2)");

            assertEquals(GONE, PlayerDataEraser.findStored(c, "GONE"));
            PlayerDataEraser.deleteRows(c, GONE, "Gone");

            for (String table : new String[] {"claim_blocks", "claim_names", "region_members", "guard_logs"}) {
                try (ResultSet rows = s.executeQuery("SELECT COUNT(*) FROM " + table)) {
                    assertEquals(1, rows.getInt(1), table);
                }
            }
            assertNull(PlayerDataEraser.findStored(c, "Gone"));
        }
    }

    @Test
    void storedGravesAndAntiXrayStatisticsAreRemoved() throws Exception {
        Path graves = root.resolve("graves.yml");
        Files.writeString(graves, "a:\n  owner: " + GONE + "\nb:\n  owner: " + KEPT + "\n");
        assertEquals(1, PlayerDataEraser.storedGraves(graves.toFile(), GONE));
        assertEquals(false, Files.readString(graves).contains(GONE.toString()));
        assertEquals(true, Files.readString(graves).contains(KEPT.toString()));

        Path stats = root.resolve("antixray.txt");
        long now = System.currentTimeMillis();
        Files.writeString(stats, GONE + ";Gone;" + now + ";world;1;2;3;true\n" + KEPT + ";Kept;" + now + ";world;1;2;3;true\n");
        AntiXrayModule.erase(stats, null, GONE);
        assertEquals(false, Files.readString(stats).contains("Gone"));
        assertEquals(true, Files.readString(stats).contains("Kept"));
    }
}

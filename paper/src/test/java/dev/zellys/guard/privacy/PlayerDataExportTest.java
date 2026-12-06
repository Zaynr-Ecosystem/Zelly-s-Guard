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
package dev.zellys.guard.privacy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PlayerDataExportTest {
    private static final UUID ME = UUID.randomUUID();
    private static final UUID OTHER = UUID.randomUUID();

    @TempDir
    Path root;

    private Connection database() throws Exception {
        Connection connection = DriverManager.getConnection("jdbc:sqlite:" + root.resolve("t.db"));
        try (Statement s = connection.createStatement()) {
            s.execute("CREATE TABLE claim_names (player_id VARCHAR(36) PRIMARY KEY, name VARCHAR(32))");
            s.execute("CREATE TABLE claim_blocks (player_id VARCHAR(36) PRIMARY KEY, accrued DOUBLE, bonus INT)");
            s.execute("CREATE TABLE regions (id VARCHAR(36) PRIMARY KEY, name VARCHAR(128))");
            s.execute("CREATE TABLE region_members (region_id VARCHAR(36), player_id VARCHAR(36), trust_level VARCHAR(32))");
            s.execute("CREATE TABLE guard_logs (actor_uuid VARCHAR(36), actor_name VARCHAR(64), created_at BIGINT)");
            s.execute("INSERT INTO claim_names VALUES ('" + ME + "', 'Casa'), ('" + OTHER + "', 'Otra')");
            s.execute("INSERT INTO claim_blocks VALUES ('" + ME + "', 150.4, 20), ('" + OTHER + "', 9, 9)");
            s.execute("INSERT INTO regions VALUES ('r1', 'claim|Casa|0_0'), ('r2', 'claim|Otra|1_1')");
            s.execute("INSERT INTO region_members VALUES ('r1', '" + ME + "', 'OWNER'), ('r2', '" + OTHER + "', 'OWNER'), ('r2', '" + ME + "', 'BUILD')");
            s.execute("INSERT INTO guard_logs VALUES ('" + ME + "', 'Me', 1000), ('" + ME + "', 'Me', 5000), ('" + OTHER + "', 'Other', 7000)");
        }
        return connection;
    }

    @Test
    void readsOnlyThePlayersOwnRows() throws Exception {
        try (Connection connection = database()) {
            PlayerDataExport.Snapshot data = PlayerDataExport.read(connection, ME, "Me", 2);
            assertEquals("Casa", data.claimName());
            assertEquals(150.4, data.claimBlocksEarned());
            assertEquals(20, data.claimBlocksBonus());
            assertEquals(List.of(new PlayerDataExport.Membership("claim|Casa|0_0", "OWNER"),
                    new PlayerDataExport.Membership("claim|Otra|1_1", "BUILD")), data.regions());
            assertEquals(2, data.loggedActions());
            assertEquals(1000, data.firstAction());
            assertEquals(5000, data.lastAction());
            assertEquals(2, data.graves());
            assertFalse(data.empty());
        }
    }

    @Test
    void aPlayerGuardKnowsNothingAboutIsEmpty() throws Exception {
        try (Connection connection = database()) {
            PlayerDataExport.Snapshot data = PlayerDataExport.read(connection, UUID.randomUUID(), null, 0);
            assertTrue(data.empty());
            assertNull(data.claimName());
        }
    }

    @Test
    void theExportFileHoldsTheDataAndNothingAboutOthers() throws Exception {
        try (Connection connection = database()) {
            PlayerDataExport.Snapshot data = PlayerDataExport.read(connection, ME, "Me", 0);
            Path file = PlayerDataExport.write(root, data);
            String text = Files.readString(file);
            assertTrue(file.startsWith(root.resolve("data").resolve("exports")));
            assertTrue(file.getFileName().toString().startsWith(ME.toString()));
            assertTrue(text.contains("Casa"));
            assertFalse(text.contains(OTHER.toString()));
            assertFalse(text.contains("Otra"));
            Map<String, Object> map = PlayerDataExport.toMap(data);
            assertEquals(ME.toString(), map.get("player"));
        }
    }

    @Test
    void auditLinesPastTheRetentionAreRemovedAndOthersStay() throws Exception {
        Path log = root.resolve("data-deletions.log");
        Instant now = Instant.parse("2026-12-03T00:00:00Z");
        Files.writeString(log, now.minus(400, ChronoUnit.DAYS) + " actor=a player=" + ME + "\n"
                + now.minus(10, ChronoUnit.DAYS) + " actor=b player=" + OTHER + "\n" + "not a dated line\n");
        assertEquals(1, Retention.purgeAudit(log, 365, now));
        List<String> left = Files.readAllLines(log);
        assertEquals(2, left.size());
        assertTrue(left.get(0).contains("actor=b"));
        assertEquals(0, Retention.purgeAudit(log, 0, now.plus(5000, ChronoUnit.DAYS)));
        assertEquals(2, Files.readAllLines(log).size());
    }
}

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
package dev.zellys.guard.common.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MigrationTest {
    @TempDir
    Path dir;

    @Test
    void appliesOnlyNewVersionsPerModule() throws Exception {
        try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + dir.resolve("m.db"))) {
            Migration v1 = new Migration("regions", 1, List.of("CREATE TABLE a(x INT)"));
            Migration v2 = new Migration("regions", 2, List.of("ALTER TABLE a ADD COLUMN y INT"));
            Migration.apply(c, List.of(v1));
            Migration.apply(c, List.of(v2, v1));
            try (ResultSet rs = c.createStatement().executeQuery("SELECT version FROM guard_schema WHERE module='regions'")) {
                assertEquals(2, rs.getInt(1));
            }
            c.createStatement().execute("INSERT INTO a(x, y) VALUES (1, 2)");
        }
    }
}
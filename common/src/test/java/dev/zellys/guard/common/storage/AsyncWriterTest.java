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
import java.sql.SQLException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AsyncWriterTest {
    @TempDir
    Path dir;

    private Connection open() throws SQLException {
        return DriverManager.getConnection("jdbc:sqlite:" + dir.resolve("t.db"));
    }

    private int count() throws SQLException {
        try (Connection c = open(); ResultSet rs = c.createStatement().executeQuery("SELECT COUNT(*) FROM t")) {
            return rs.getInt(1);
        }
    }

    @Test
    void drainWritesQueuedTasksInOrder() throws Exception {
        try (Connection c = open()) {
            c.createStatement().execute("CREATE TABLE t(v INT)");
        }
        AsyncWriter writer = new AsyncWriter(this::open, w -> {}, 0);
        for (int i = 0; i < 5; i++) {
            int v = i;
            writer.submit(c -> c.createStatement().execute("INSERT INTO t VALUES (" + v + ")"));
        }
        assertEquals(5, writer.drainOnce());
        assertEquals(5, count());
        assertEquals(0, writer.pending());
    }

    @Test
    void failedBatchIsRetriedThenSucceeds() throws Exception {
        try (Connection c = open()) {
            c.createStatement().execute("CREATE TABLE t(v INT)");
        }
        AtomicInteger calls = new AtomicInteger();
        List<String> warnings = new ArrayList<>();
        AsyncWriter writer = new AsyncWriter(() -> {
            if (calls.getAndIncrement() == 0) {
                throw new SQLException("down");
            }
            return open();
        }, warnings::add, 0);
        writer.submit(c -> c.createStatement().execute("INSERT INTO t VALUES (1)"));
        assertEquals(0, writer.drainOnce());
        assertEquals(1, writer.pending());
        assertEquals(1, warnings.size());
        assertEquals(1, writer.drainOnce());
        assertEquals(1, count());
    }

    @Test
    void flushReportsUnwrittenOnTimeout() {
        AsyncWriter writer = new AsyncWriter(() -> {
            throw new SQLException("down");
        }, w -> {}, 0);
        writer.submit(c -> {});
        writer.submit(c -> {});
        assertEquals(2, writer.flush(Duration.ofMillis(200)));
    }
}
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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.zellys.guard.config.GuardConfig;
import org.junit.jupiter.api.Test;

class CommandRedactionTest {

    @Test
    void passwordsAndPrivateMessagesAreNotStored() {
        String login = LoggingListener.redact("/login secret", GuardConfig.DEFAULT_COMMAND_REDACT);
        assertFalse(login.contains("secret"));
        assertEquals("/login <redacted>", login);
        assertEquals("/zn register <redacted>", LoggingListener.redact("/zn register hunter2 hunter2", GuardConfig.DEFAULT_COMMAND_REDACT));
        assertEquals("/essentials:msg <redacted>", LoggingListener.redact("/essentials:msg Notch hi there", GuardConfig.DEFAULT_COMMAND_REDACT));
        assertEquals("/MSG <redacted>", LoggingListener.redact("/MSG Notch hi", GuardConfig.DEFAULT_COMMAND_REDACT));
    }

    @Test
    void otherCommandsAreKept() {
        assertEquals("/zg claim create 6", LoggingListener.redact("/zg claim create 6", GuardConfig.DEFAULT_COMMAND_REDACT));
        assertEquals("/login", LoggingListener.redact("/login", GuardConfig.DEFAULT_COMMAND_REDACT));
    }

    @Test
    void oldRowsAreScrubbedAndLookupOutputNeverShowsSecrets() {
        LogDatabase db = new LogDatabase();
        db.insert(new LogDatabase.LogEntry("world", 0, 64, 0, "u", "Alice", "command", "-", "/login hunter2", 1_000L));
        db.insert(new LogDatabase.LogEntry("world", 0, 64, 0, "u", "Alice", "command", "-", "/zg claim list", 2_000L));
        LogDatabase.LogEntry old = db.lookup(new LogDatabase.LookupFilter(null, 0L, "world", null, null, null, null, "command", 10, 0))
                .stream().filter(e -> e.details().startsWith("/login")).findFirst().orElseThrow();
        assertFalse(LoggingModule.formatEntry(old).contains("hunter2"));
        assertEquals(1, db.redactCommands(text -> LoggingListener.redact(text, GuardConfig.DEFAULT_COMMAND_REDACT)));
        java.util.List<String> stored = db.lookup(new LogDatabase.LookupFilter(null, 0L, "world", null, null, null, null, "command", 10, 0))
                .stream().map(LogDatabase.LogEntry::details).toList();
        assertTrue(stored.contains("/login <redacted>"));
        assertTrue(stored.contains("/zg claim list"));
    }

    @Test
    void sqliteRowsAreScrubbed(@org.junit.jupiter.api.io.TempDir java.nio.file.Path dir) throws Exception {
        String url = "jdbc:sqlite:" + dir.resolve("logs.db");
        try (java.sql.Connection c = java.sql.DriverManager.getConnection(url)) {
            dev.zellys.guard.common.storage.Migration.apply(c, LoggingSchema.migrations());
        }
        LogDatabase db = new LogDatabase(() -> java.sql.DriverManager.getConnection(url));
        db.insert(new LogDatabase.LogEntry("world", 0, 64, 0, "u", "Alice", "command", "-", "/zn register pw pw", 1_000L));
        db.insert(new LogDatabase.LogEntry("world", 0, 64, 0, "u", "Bob", "command", "-", "/zn register pw pw", 2_000L));
        assertEquals(2, db.redactCommands(text -> LoggingListener.redact(text, GuardConfig.DEFAULT_COMMAND_REDACT)));
        assertTrue(db.lookup(new LogDatabase.LookupFilter(null, 0L, "world", null, null, null, null, "command", 10, 0))
                .stream().allMatch(e -> e.details().equals("/zn register <redacted>")));
    }
}

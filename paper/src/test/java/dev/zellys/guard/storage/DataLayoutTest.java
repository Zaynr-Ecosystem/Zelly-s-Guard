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
package dev.zellys.guard.storage;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DataLayoutTest {
    @TempDir
    Path root;

    @Test
    void movesLegacyFilesAfterBackupAndCreatesFolders() throws Exception {
        Files.writeString(root.resolve("guard.db"), "db");
        Files.writeString(root.resolve("recommended-backup.yml"), "x: 1");
        Path backup = DataLayout.migrate(root);
        assertNotNull(backup);
        assertEquals("db", Files.readString(backup.resolve("guard.db")));
        assertEquals("db", Files.readString(root.resolve("data/guard.db")));
        assertFalse(Files.exists(root.resolve("guard.db")));
        assertTrue(Files.isDirectory(root.resolve("logs/debug")));
        assertTrue(Files.isDirectory(root.resolve("backups")));
        assertNull(DataLayout.migrate(root), "second run has nothing to migrate");
    }

    @Test
    void restoreUndoesTheMigration() throws Exception {
        Files.writeString(root.resolve("guard.db"), "db");
        Path backup = DataLayout.migrate(root);
        DataLayout.restore(root, backup);
        assertEquals("db", Files.readString(root.resolve("guard.db")));
    }

    @Test
    void pruneKeepsNewestBackups() throws Exception {
        DataLayout.migrate(root);
        for (String n : new String[] {"a", "b", "c"}) Files.createDirectories(root.resolve("backups/" + n));
        DataLayout.pruneBackups(root, 2);
        assertFalse(Files.exists(root.resolve("backups/a")));
        assertTrue(Files.exists(root.resolve("backups/c")));
    }
}

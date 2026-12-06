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

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

final class GraveSaveAsyncTest {
    @Test
    void saveNeverWritesOnTheCallingThreadAndBurstsShareOneWrite(@TempDir File dir) throws IOException {
        File file = new File(dir, "graves.yml");
        List<Runnable> queued = new ArrayList<>();
        GraveManager manager = new GraveManager(file, queued::add);
        manager.save();
        manager.save();
        manager.save();
        assertFalse(file.exists(), "the file must not be written by save() itself");
        assertEquals(1, queued.size(), "a burst of saves queues a single async write");
        queued.get(0).run();
        assertTrue(file.exists());
        assertFalse(new File(dir, "graves.yml.tmp").exists(), "no temp file is left behind");
        manager.save();
        assertEquals(2, queued.size(), "a later save queues a new write");
    }

    @Test
    void saveNowWritesBeforeReturning(@TempDir File dir) {
        File file = new File(dir, "graves.yml");
        new GraveManager(file, Runnable::run).saveNow();
        assertTrue(file.exists());
    }
}

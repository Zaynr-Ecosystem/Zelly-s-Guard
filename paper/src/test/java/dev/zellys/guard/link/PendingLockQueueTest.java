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
package dev.zellys.guard.link;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.File;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

final class PendingLockQueueTest {
    private static PendingLockQueue.Job job() {
        return new PendingLockQueue.Job("world", 1, 64, 2, UUID.randomUUID(), null);
    }

    @Test
    void jobsReachTheDiskAsynchronouslyAndReload(@TempDir File dir) throws Exception {
        File file = new File(dir, "pending.yml");
        PendingLockQueue queue = new PendingLockQueue(file, broken -> { });
        queue.add(List.of(job(), job()));
        PendingLockQueue.awaitWrites();
        assertEquals(2, new PendingLockQueue(file, broken -> { }).all().size());
    }

    @Test
    void aFailingDiskNeverThrowsIntoTheCaller(@TempDir File dir) throws Exception {
        File blocker = new File(dir, "blocker");
        assertEquals(true, blocker.createNewFile());
        PendingLockQueue queue = new PendingLockQueue(new File(blocker, "pending.yml"), broken -> { });
        assertDoesNotThrow(() -> queue.add(List.of(job())));
        PendingLockQueue.awaitWrites();
        assertEquals(1, queue.all().size());
    }
}

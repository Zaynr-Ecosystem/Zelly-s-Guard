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
package dev.zellys.guard.antixray;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.zellys.guard.blacklist.BlacklistSchema;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;

class SuspicionModelTest {
    private static final long WINDOW = 30 * 60_000L;

    @Test
    void adjacentOresCountAsOneVeinAndScoreFollowsStone() {
        SuspicionModel model = new SuspicionModel();
        UUID miner = UUID.randomUUID();
        long now = 1_000_000L;
        for (int i = 0; i < 10; i++) {
            model.record(miner, "Miner", "world", i, 12, 0, false, now, WINDOW);
        }
        model.record(miner, "Miner", "world", 50, 12, 50, true, now, WINDOW);
        model.record(miner, "Miner", "world", 51, 12, 50, true, now, WINDOW);
        model.record(miner, "Miner", "world", 51, 13, 51, true, now, WINDOW);
        model.record(miner, "Miner", "world", 90, 12, 90, true, now, WINDOW);
        model.record(miner, "Miner", "world_nether", 50, 12, 50, true, now, WINDOW);

        SuspicionModel.Stats stats = model.stats(miner, now, WINDOW);
        assertEquals(10, stats.stone());
        assertEquals(3, stats.veins());
        assertEquals(30, stats.score());
    }

    @Test
    void alertsOncePerWindowAndOnlyAboveThresholds() {
        SuspicionModel model = new SuspicionModel();
        UUID miner = UUID.randomUUID();
        long now = 5_000_000L;
        SuspicionModel.Stats low = new SuspicionModel.Stats(miner, "Miner", 100, 2, 2);
        assertFalse(model.shouldAlert(miner, low, 10, 3, now, WINDOW));
        SuspicionModel.Stats high = new SuspicionModel.Stats(miner, "Miner", 20, 4, 20);
        assertTrue(model.shouldAlert(miner, high, 10, 3, now, WINDOW));
        assertFalse(model.shouldAlert(miner, high, 10, 3, now + 1_000L, WINDOW));
        assertTrue(model.shouldAlert(miner, high, 10, 3, now + WINDOW + 1L, WINDOW));
    }

    @Test
    void oldMiningLeavesTheWindowAndReportsAreSorted() {
        SuspicionModel model = new SuspicionModel();
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        model.record(a, "Alpha", "world", 0, 10, 0, true, 0L, WINDOW);
        model.record(b, "Beta", "world", 0, 10, 0, true, WINDOW, WINDOW);
        model.record(b, "Beta", "world", 40, 10, 40, true, WINDOW, WINDOW);
        List<SuspicionModel.Stats> report = model.report(WINDOW * 2, WINDOW);
        assertEquals(1, report.size());
        assertEquals("Beta", report.get(0).name());
        assertEquals(b, model.find("beta"));
        model.reset(b);
        assertTrue(model.report(WINDOW * 2, WINDOW).isEmpty());
    }

    @Test
    void blacklistMatchesMaterialNamesCaseInsensitively() {
        BlacklistSchema schema = new BlacklistSchema();
        schema.reload(Map.of("enabled", true, "denied_blocks", List.of("tnt", "minecraft:lava_bucket")));
        assertTrue(schema.isDenied(Material.TNT));
        assertTrue(schema.isDenied(Material.LAVA_BUCKET));
        assertFalse(schema.isDenied(Material.STONE));
        assertFalse(schema.isDenied(null));
    }

    @org.junit.jupiter.api.Test
    void statisticsSurviveASaveAndLoadInsideTheWindow(@org.junit.jupiter.api.io.TempDir java.nio.file.Path dir) throws Exception {
        SuspicionModel model = new SuspicionModel();
        java.util.UUID id = java.util.UUID.randomUUID();
        model.record(id, "Miner", "world", 0, 12, 0, true, 1_000L, 60_000L);
        model.record(id, "Miner", "world", 9, 12, 9, false, 2_000L, 60_000L);
        java.nio.file.Path file = dir.resolve("data/world/antixray/antixray.txt");
        model.save(file);
        SuspicionModel restored = new SuspicionModel();
        org.junit.jupiter.api.Assertions.assertEquals(2, restored.load(file, 3_000L, 60_000L));
        org.junit.jupiter.api.Assertions.assertEquals(model.stats(id, 3_000L, 60_000L), restored.stats(id, 3_000L, 60_000L));
        org.junit.jupiter.api.Assertions.assertEquals(0, new SuspicionModel().load(file, 999_999L, 60_000L));
    }
}

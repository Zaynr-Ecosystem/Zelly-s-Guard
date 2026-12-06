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

import dev.zellys.guard.common.storage.Migration;
import java.util.List;

public class LoggingSchema {
    public boolean enabled = false;

    public int batchSize = 1000;

    public static List<Migration> migrations() {
        return List.of(
                new Migration("logging", 1, List.of(
                        "CREATE TABLE IF NOT EXISTS guard_logs ("
                                + "world VARCHAR(128) NOT NULL, "
                                + "x INT NOT NULL, "
                                + "y INT NOT NULL, "
                                + "z INT NOT NULL, "
                                + "actor_uuid VARCHAR(36) NOT NULL, "
                                + "actor_name VARCHAR(64) NOT NULL, "
                                + "action VARCHAR(32) NOT NULL, "
                                + "material VARCHAR(64) NOT NULL, "
                                + "details TEXT, "
                                + "created_at BIGINT NOT NULL)",
                        "CREATE INDEX IF NOT EXISTS idx_guard_logs_coords ON guard_logs (world, x, y, z)",
                        "CREATE INDEX IF NOT EXISTS idx_guard_logs_created ON guard_logs (created_at)",
                        "CREATE INDEX IF NOT EXISTS idx_guard_logs_actor ON guard_logs (actor_name)"
                )),
                new Migration("logging", 2, List.of(
                        "ALTER TABLE guard_logs ADD COLUMN rolled_back INT NOT NULL DEFAULT 0"
                ))
        );
    }
}

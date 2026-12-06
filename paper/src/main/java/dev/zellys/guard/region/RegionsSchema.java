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
package dev.zellys.guard.region;

import dev.zellys.guard.common.storage.Migration;
import java.util.List;

public class RegionsSchema {
    public static List<Migration> migrations() {
        return List.of(
            new Migration("regions", 1, List.of(
                "CREATE TABLE IF NOT EXISTS regions (id VARCHAR(36) PRIMARY KEY, name VARCHAR(128), priority INT, parent VARCHAR(36), shape TEXT, created_at BIGINT, updated_at BIGINT, welcome_text TEXT)",
                "CREATE TABLE IF NOT EXISTS region_members (region_id VARCHAR(36), player_id VARCHAR(36), trust_level VARCHAR(32), PRIMARY KEY(region_id, player_id))",
                "CREATE TABLE IF NOT EXISTS region_flags (region_id VARCHAR(36), flag_name VARCHAR(64), flag_value TEXT, PRIMARY KEY(region_id, flag_name))"
            ))
        );
    }
}

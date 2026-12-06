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
package dev.zellys.guard.claim;

import dev.zellys.guard.common.storage.Migration;
import java.util.List;

public final class ClaimSchema {
    private ClaimSchema() {
    }

    public static List<Migration> migrations() {
        return List.of(
            new Migration("claims", 1, List.of(
                "CREATE TABLE IF NOT EXISTS claim_blocks (player_id VARCHAR(36) PRIMARY KEY, accrued DOUBLE, bonus INT)"
            )),
            new Migration("claims", 2, List.of(
                "CREATE TABLE IF NOT EXISTS claim_names (player_id VARCHAR(36) PRIMARY KEY, name VARCHAR(32))"
            ))
        );
    }
}

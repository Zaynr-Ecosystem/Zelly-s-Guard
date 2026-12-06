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
package dev.zellys.guard.common.world;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public record WorldProfile(
        String key,
        boolean enabled,
        String worldName,
        String alias,
        String difficulty,
        String gameMode,
        boolean pvp,
        boolean allowPranks,
        boolean keepInventory,
        boolean explosions,
        boolean mobSpawning,
        String respawnWorld,
        Double spawnX,
        Double spawnY,
        Double spawnZ,
        float spawnYaw,
        float spawnPitch,
        double borderSize,
        double borderCenterX,
        double borderCenterZ,
        boolean claimsEnabled,
        int maxClaims,
        int maxClaimSize,
        boolean blockProtReloadedEnabled,
        int maxLocks
) {
    public static WorldProfile defaultProfile(String worldName) {
        return new WorldProfile(
                worldName, true, worldName, worldName,
                "", "",
                true, true, false, true, true,
                "",
                null, null, null, 0.0f, 0.0f,
                0.0, 0.0, 0.0,
                true, 4, 64,
                true, 0
        );
    }

    public Map<String, Object> toMap() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("key", key);
        map.put("enabled", enabled);
        map.put("world", worldName);
        map.put("alias", alias);
        map.put("difficulty", difficulty);
        map.put("game_mode", gameMode);
        map.put("pvp", pvp);
        map.put("allow_pranks", allowPranks);
        map.put("keep_inventory", keepInventory);
        map.put("explosions", explosions);
        map.put("mob_spawning", mobSpawning);
        map.put("respawn_world", respawnWorld);
        map.put("spawn_x", spawnX);
        map.put("spawn_y", spawnY);
        map.put("spawn_z", spawnZ);
        map.put("spawn_yaw", spawnYaw);
        map.put("spawn_pitch", spawnPitch);
        map.put("border_size", borderSize > 0 ? borderSize : null);
        map.put("border_center_x", borderCenterX);
        map.put("border_center_z", borderCenterZ);
        map.put("claims_enabled", claimsEnabled);
        map.put("max_claims", maxClaims);
        map.put("max_claim_size", maxClaimSize);
        map.put("blockprot_enabled", blockProtReloadedEnabled);
        map.put("max_locks", maxLocks);
        return Collections.unmodifiableMap(map);
    }
}

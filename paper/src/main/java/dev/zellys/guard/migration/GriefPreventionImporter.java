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
package dev.zellys.guard.migration;

import dev.zellys.guard.region.TrustLevel;
import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.bukkit.configuration.file.YamlConfiguration;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class GriefPreventionImporter {
    private static final Map<String, TrustLevel> TRUST_LISTS = Map.of(
        "Accessors", TrustLevel.ACCESS,
        "Containers", TrustLevel.CONTAINER,
        "Builders", TrustLevel.BUILD,
        "Managers", TrustLevel.MANAGE);

    public record Claim(@NotNull String world, int minX, int minY, int minZ, int maxX, int maxZ,
                        @NotNull UUID owner, @NotNull Map<UUID, TrustLevel> trusted) {}

    public record Result(@NotNull List<Claim> claims, int skippedAdminOrSubdivision, int unreadable) {}

    private GriefPreventionImporter() {}

    public static @NotNull Result read(@NotNull File claimDataFolder) {
        File[] files = claimDataFolder.listFiles((dir, name) -> name.endsWith(".yml"));
        List<Claim> claims = new ArrayList<>();
        int skipped = 0;
        int unreadable = 0;
        for (File file : files == null ? new File[0] : files) {
            YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
            UUID owner = uuid(yaml.getString("Owner"));
            if (owner == null || yaml.getLong("Parent Claim ID", -1L) >= 0) {
                skipped++;
                continue;
            }
            int[] lesser = corner(yaml.getString("Lesser Boundary Corner"));
            int[] greater = corner(yaml.getString("Greater Boundary Corner"));
            String world = worldOf(yaml.getString("Lesser Boundary Corner"));
            if (lesser == null || greater == null || world == null) {
                unreadable++;
                continue;
            }
            Map<UUID, TrustLevel> trusted = new LinkedHashMap<>();
            for (Map.Entry<String, TrustLevel> list : TRUST_LISTS.entrySet()) {
                for (String entry : yaml.getStringList(list.getKey())) {
                    UUID id = uuid(entry);
                    if (id != null && !id.equals(owner)) {
                        trusted.merge(id, list.getValue(), (a, b) -> a.ordinal() >= b.ordinal() ? a : b);
                    }
                }
            }
            claims.add(new Claim(world,
                Math.min(lesser[0], greater[0]), Math.min(lesser[1], greater[1]), Math.min(lesser[2], greater[2]),
                Math.max(lesser[0], greater[0]), Math.max(lesser[2], greater[2]), owner, trusted));
        }
        return new Result(claims, skipped, unreadable);
    }

    private static @Nullable String worldOf(@Nullable String corner) {
        if (corner == null) {
            return null;
        }
        String[] parts = corner.split(";");
        return parts.length == 4 && !parts[0].isBlank() ? parts[0] : null;
    }

    private static int @Nullable [] corner(@Nullable String corner) {
        if (corner == null) {
            return null;
        }
        String[] parts = corner.split(";");
        if (parts.length != 4) {
            return null;
        }
        try {
            return new int[] {Integer.parseInt(parts[1].trim()), Integer.parseInt(parts[2].trim()), Integer.parseInt(parts[3].trim())};
        } catch (NumberFormatException notANumber) {
            return null;
        }
    }

    private static @Nullable UUID uuid(@Nullable String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return UUID.fromString(value.trim());
        } catch (IllegalArgumentException notAUuid) {
            return null;
        }
    }
}

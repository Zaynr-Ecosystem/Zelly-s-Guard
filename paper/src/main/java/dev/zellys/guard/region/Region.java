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

import java.util.Map;
import java.util.Set;
import java.util.UUID;

public record Region(
    UUID id,
    String name,
    int priority,
    UUID parent,
    Set<UUID> owners,
    Map<UUID, TrustLevel> trust,
    RegionFlags flags,
    RegionShape shape,
    long createdAt,
    long updatedAt,
    String welcomeText
) {
    public Set<UUID> members() {
        return trust.keySet();
    }

    public TrustLevel levelOf(UUID player) {
        if (owners.contains(player)) {
            return TrustLevel.OWNER;
        }
        return trust.getOrDefault(player, TrustLevel.NONE);
    }

    public boolean allows(UUID player, TrustLevel needed) {
        return levelOf(player).ordinal() >= needed.ordinal();
    }
}

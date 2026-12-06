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
package dev.zellys.guard.combat;

import org.bukkit.entity.Player;
import java.util.UUID;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class CombatManager {
    private final Map<UUID, Long> tagged = new ConcurrentHashMap<>();

    public void tag(Player p) {
        tag(p, 15);
    }

    public void tag(Player p, int durationSeconds) {
        long duration = Math.max(1, durationSeconds) * 1000L;
        tagged.put(p.getUniqueId(), System.currentTimeMillis() + duration);
    }

    public boolean isTagged(Player p) {
        Long time = tagged.get(p.getUniqueId());
        return time != null && time > System.currentTimeMillis();
    }

    public void untag(Player p) {
        tagged.remove(p.getUniqueId());
    }

    public void pruneExpired() {
        long now = System.currentTimeMillis();
        tagged.entrySet().removeIf(entry -> entry.getValue() <= now);
    }
}

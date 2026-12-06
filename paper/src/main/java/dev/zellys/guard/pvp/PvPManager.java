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
package dev.zellys.guard.pvp;

import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class PvPManager {
    private final ConcurrentHashMap<UUID, Boolean> overrides = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<UUID, Long> lastToggleMillis = new ConcurrentHashMap<>();
    private volatile boolean defaultEnabled = true;

    public void setDefaultEnabled(boolean defaultEnabled) {
        this.defaultEnabled = defaultEnabled;
    }

    public boolean defaultEnabled() {
        return defaultEnabled;
    }

    public boolean isPvPEnabled(UUID playerId) {
        if (playerId == null) {
            return defaultEnabled;
        }
        return overrides.getOrDefault(playerId, defaultEnabled);
    }

    public boolean togglePvP(UUID playerId) {
        boolean next = !isPvPEnabled(playerId);
        overrides.put(playerId, next);
        return next;
    }

    public long remainingCooldownSeconds(UUID playerId, int cooldownSeconds) {
        if (playerId == null || cooldownSeconds <= 0) {
            return 0L;
        }
        Long last = lastToggleMillis.get(playerId);
        if (last == null) {
            return 0L;
        }
        long elapsed = System.currentTimeMillis() - last;
        long cooldownMillis = cooldownSeconds * 1000L;
        if (elapsed >= cooldownMillis) {
            return 0L;
        }
        return (cooldownMillis - elapsed + 999L) / 1000L;
    }

    public void recordToggle(UUID playerId) {
        if (playerId != null) {
            lastToggleMillis.put(playerId, System.currentTimeMillis());
        }
    }

    public void cleanupOnQuit(UUID playerId, int cooldownSeconds) {
        long now = System.currentTimeMillis();
        long cooldownMillis = Math.max(0, cooldownSeconds) * 1000L;
        if (playerId != null) {
            Long last = lastToggleMillis.get(playerId);
            if (last != null && (cooldownMillis <= 0L || now - last >= cooldownMillis)) {
                lastToggleMillis.remove(playerId, last);
            }
        }
        if (cooldownMillis <= 0L) {
            lastToggleMillis.clear();
        } else {
            lastToggleMillis.entrySet().removeIf(entry -> now - entry.getValue() >= cooldownMillis);
        }
    }

    public void forget(UUID playerId) {
        overrides.remove(playerId);
        lastToggleMillis.remove(playerId);
    }

    public static void forgetStored(org.bukkit.entity.Player player) {
        player.getPersistentDataContainer().remove(NEWBIE_OFF);
        player.getPersistentDataContainer().remove(PVP_STATE);
    }

    public Set<UUID> disabledPlayers() {
        Set<UUID> disabled = new HashSet<>();
        for (Map.Entry<UUID, Boolean> entry : overrides.entrySet()) {
            if (Boolean.FALSE.equals(entry.getValue())) {
                disabled.add(entry.getKey());
            }
        }
        return Collections.unmodifiableSet(disabled);
    }

    private static final org.bukkit.NamespacedKey NEWBIE_OFF = new org.bukkit.NamespacedKey("zellysguard", "newbie_off");

    public static long newbieMinutesLeft(long firstPlayed, long now, int minutes) {
        if (minutes <= 0 || firstPlayed <= 0) {
            return 0;
        }
        long left = firstPlayed + minutes * 60_000L - now;
        return left <= 0 ? 0 : (left + 59_999L) / 60_000L;
    }

    public long newbieMinutesLeft(org.bukkit.entity.Player player, int minutes) {
        if (minutes <= 0) {
            return 0;
        }
        var data = player.getPersistentDataContainer();
        if (data == null || data.has(NEWBIE_OFF)) {
            return 0;
        }
        return newbieMinutesLeft(player.getFirstPlayed(), System.currentTimeMillis(), minutes);
    }

    public void endNewbieProtection(org.bukkit.entity.Player player) {
        player.getPersistentDataContainer().set(NEWBIE_OFF, org.bukkit.persistence.PersistentDataType.BYTE, (byte) 1);
    }

    private static final org.bukkit.NamespacedKey PVP_STATE = new org.bukkit.NamespacedKey("zellysguard", "pvp_enabled");

    public void remember(org.bukkit.entity.Player player) {
        if (player.getPersistentDataContainer() == null) {
            return;
        }
        player.getPersistentDataContainer().set(PVP_STATE, org.bukkit.persistence.PersistentDataType.BYTE,
                (byte) (isPvPEnabled(player.getUniqueId()) ? 1 : 0));
    }

    public void restore(org.bukkit.entity.Player player) {
        var data = player.getPersistentDataContainer();
        Byte stored = data == null ? null : data.get(PVP_STATE, org.bukkit.persistence.PersistentDataType.BYTE);
        if (stored != null) {
            overrides.put(player.getUniqueId(), stored != 0);
        }
    }
}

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
package dev.zellys.guard.dialog;

import dev.zellys.guard.thread.ThreadRouter;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class DialogActionGuard {
    private record ActionKey(UUID playerId, String actionId) {
    }

    private static final Set<ActionKey> IN_FLIGHT = ConcurrentHashMap.newKeySet();

    private DialogActionGuard() {
    }

    public static boolean isDestructiveAction(@Nullable String actionId) {
        if (actionId == null || actionId.isBlank()) {
            return false;
        }
        String lower = actionId.trim().toLowerCase(Locale.ROOT);
        if (lower.equals("yes")
                || lower.equals("reload")
                || lower.equals("toggle_all")
                || lower.equals("toggle_module_bools")
                || lower.equals("colorblind")
                || lower.equals("lang_en")
                || lower.equals("lang_es")
                || lower.equals("toggle_pvp")
                || lower.startsWith("apply_recommended")
                || lower.startsWith("level_")) {
            return true;
        }
        return lower.contains("delete")
                || lower.contains("remove")
                || lower.contains("clear")
                || lower.contains("reset")
                || lower.contains("rollback")
                || lower.contains("abandon")
                || lower.contains("purge")
                || lower.contains("destroy")
                || lower.contains("wipe")
                || lower.contains("confirm");
    }

    public static boolean tryAcquire(@Nullable UUID playerId, @Nullable String actionId) {
        if (playerId == null) {
            return true;
        }
        return IN_FLIGHT.add(new ActionKey(playerId, normalize(actionId)));
    }

    public static void release(@Nullable UUID playerId, @Nullable String actionId) {
        if (playerId == null) {
            return;
        }
        IN_FLIGHT.remove(new ActionKey(playerId, normalize(actionId)));
    }

    public static void clearPlayer(@Nullable UUID playerId) {
        if (playerId == null) {
            return;
        }
        IN_FLIGHT.removeIf(key -> playerId.equals(key.playerId()));
    }

    public static void clearAll() {
        IN_FLIGHT.clear();
    }

    public static void dispatchGuarded(
            @Nullable Plugin plugin,
            @NotNull Player player,
            @Nullable String actionId,
            @Nullable AtomicBoolean singleExecutionGate,
            @NotNull Runnable action
    ) {
        if (singleExecutionGate != null && !singleExecutionGate.compareAndSet(false, true)) {
            return;
        }
        UUID playerId = player.getUniqueId();
        String key = normalize(actionId);
        if (!tryAcquire(playerId, key)) {
            return;
        }
        Runnable guarded = () -> {
            try {
                action.run();
            } finally {
                release(playerId, key);
            }
        };
        if (plugin != null && plugin.getServer() != null) {
            try {
                ThreadRouter.owner(plugin, player, guarded, () -> release(playerId, key));
            } catch (RuntimeException | Error e) {
                release(playerId, key);
                throw e;
            }
        } else {
            guarded.run();
        }
    }

    private static String normalize(@Nullable String actionId) {
        return actionId == null ? "" : actionId.trim().toLowerCase(Locale.ROOT);
    }
}

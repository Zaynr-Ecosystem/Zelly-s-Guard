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

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public final class DialogState {
    private static final Map<UUID, Deque<Consumer<Player>>> BACK_STACKS = new ConcurrentHashMap<>();

    private DialogState() {}

    public static void clear(@NotNull Player player) {
        BACK_STACKS.remove(player.getUniqueId());
    }

    public static void clearAll() {
        BACK_STACKS.clear();
    }

    public static void push(@NotNull Player player, @NotNull Consumer<Player> backAction) {
        BACK_STACKS.computeIfAbsent(player.getUniqueId(), k -> new ArrayDeque<>()).push(backAction);
    }

    public static boolean pop(@NotNull Player player) {
        Deque<Consumer<Player>> stack = BACK_STACKS.get(player.getUniqueId());
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        Consumer<Player> backAction = stack.pop();
        if (stack.isEmpty()) {
            BACK_STACKS.remove(player.getUniqueId());
        }
        backAction.accept(player);
        return true;
    }
}

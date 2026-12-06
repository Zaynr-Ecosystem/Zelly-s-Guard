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

import dev.zellys.guard.config.GuardConfig;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import org.bukkit.Material;

public record ProtectedBlocks(boolean lockables, boolean entities, Set<String> materials, Set<String> groups,
                              boolean pluginHooks, int noticeCooldownSeconds) {
    public static final List<String> DEFAULT_MATERIALS = List.of("SPAWNER", "BEACON", "CONDUIT", "RESPAWN_ANCHOR", "ENDER_CHEST");
    public static final List<String> DEFAULT_GROUPS = List.of("shulker_boxes", "containers");

    public static ProtectedBlocks from(GuardConfig config) {
        if (config == null) {
            return new ProtectedBlocks(true, true, Set.copyOf(DEFAULT_MATERIALS), Set.copyOf(DEFAULT_GROUPS), true, 3);
        }
        return new ProtectedBlocks(
                config.claimsBool("protected_blocks.use_blockprot_lockables", true),
                config.claimsBool("protected_blocks.use_blockprot_entities", true),
                config.claimsList("protected_blocks.materials", DEFAULT_MATERIALS).stream()
                        .map(v -> v.trim().toUpperCase(Locale.ROOT)).collect(Collectors.toUnmodifiableSet()),
                config.claimsList("protected_blocks.groups", DEFAULT_GROUPS).stream()
                        .map(v -> v.trim().toLowerCase(Locale.ROOT)).collect(Collectors.toUnmodifiableSet()),
                config.claimsBool("protected_blocks.plugin_hooks", true),
                Math.max(0, config.claimsInt("protected_blocks.notice_cooldown_seconds", 3)));
    }

    public boolean matches(Material type, boolean container, boolean blockProtLockable) {
        return lockables && blockProtLockable
                || materials.contains(type.name())
                || groups.contains("containers") && container
                || groups.contains("shulker_boxes") && type.name().endsWith("SHULKER_BOX");
    }
}

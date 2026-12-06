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
package dev.zellys.guard.link;

import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.claim.ClaimTool;
import dev.zellys.guard.combat.CombatModule;
import dev.zellys.guard.pvp.PvPModule;
import dev.zellys.guard.region.Region;
import dev.zellys.guard.region.RegionsModule;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class GuardPlaceholders extends PlaceholderExpansion {
    private final ZellysGuard plugin;

    private GuardPlaceholders(ZellysGuard plugin) {
        this.plugin = plugin;
    }

    public static void register(@NotNull ZellysGuard plugin) {
        new GuardPlaceholders(plugin).register();
    }

    @Override
    public @NotNull String getIdentifier() {
        return "zguard";
    }

    @Override
    public @NotNull String getAuthor() {
        return "Zar";
    }

    @Override
    public @NotNull String getVersion() {
        return plugin.getPluginMeta().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public @Nullable String onRequest(@Nullable OfflinePlayer player, @NotNull String params) {
        if (player == null) {
            return null;
        }
        return switch (params) {
            case "claims" -> regions() == null ? "0"
                : Integer.toString(ClaimTool.countOwnedRegions(regions().manager(), player.getUniqueId(), null));
            case "region" -> player instanceof Player online ? regionAt(online) : "";
            case "pvp" -> plugin.modules() != null && plugin.modules().get("pvp").orElse(null) instanceof PvPModule pm
                ? Boolean.toString(pm.manager().isPvPEnabled(player.getUniqueId())) : "true";
            case "combat" -> player instanceof Player online && plugin.modules() != null
                && plugin.modules().get("combat").orElse(null) instanceof CombatModule cm
                ? Boolean.toString(cm.manager().isTagged(online)) : "false";
            default -> null;
        };
    }

    private @Nullable RegionsModule regions() {
        return plugin.modules() != null && plugin.modules().get("regions").orElse(null) instanceof RegionsModule rm && rm.manager() != null ? rm : null;
    }

    private @NotNull String regionAt(@NotNull Player player) {
        RegionsModule rm = regions();
        if (rm == null) {
            return "";
        }
        Region region = rm.manager().highestAt(player.getLocation());
        return region == null ? "" : region.name();
    }
}

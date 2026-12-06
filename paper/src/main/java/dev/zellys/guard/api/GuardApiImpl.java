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
package dev.zellys.guard.api;

import dev.zellys.guard.Permissions;
import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.claim.ClaimInfo;
import dev.zellys.guard.dialog.DialogOrigin;
import dev.zellys.guard.dialog.UserMenuDialog;
import dev.zellys.guard.link.ClaimLockBridge;
import dev.zellys.guard.region.Region;
import dev.zellys.guard.region.RegionsModule;
import dev.zellys.guard.world.WorldProfileService;
import java.util.List;
import java.util.UUID;
import org.bukkit.Location;
import org.bukkit.entity.Player;

public final class GuardApiImpl implements GuardApi {
    private final ZellysGuard plugin;

    public GuardApiImpl(ZellysGuard plugin) {
        this.plugin = plugin;
    }

    @Override
    public String version() {
        return plugin.getPluginMeta().getVersion();
    }

    @Override
    public boolean moduleEnabled(String id) {
        return plugin.modules().isEnabled(id);
    }

    @Override
    public void openHub(Player player) {
        UserMenuDialog.show(plugin, player, DialogOrigin.NONE);
    }

    @Override
    public boolean mayBuild(Player player, Location location) {
        if (player == null || location == null) return false;
        if (player.hasPermission(Permissions.BYPASS.node())) return true;
        var opt = plugin.modules().get("regions");
        if (opt.isEmpty() || !(opt.get() instanceof RegionsModule mod)) return true;
        Region r = mod.manager().highestAt(location);
        if (r == null) return true;
        return mod.manager().allows(r, player.getUniqueId(), dev.zellys.guard.region.TrustLevel.BUILD);
    }

    @Override
    public boolean mayInteract(Player player, Location location) {
        if (player == null || location == null) return false;
        if (player.hasPermission(Permissions.BYPASS.node())) return true;
        var opt = plugin.modules().get("regions");
        if (opt.isEmpty() || !(opt.get() instanceof RegionsModule mod)) return true;
        Region r = mod.manager().highestAt(location);
        if (r == null) return true;
        if (r.flags().bool("interact", false)) return true;
        return mod.manager().allows(r, player.getUniqueId(), dev.zellys.guard.region.TrustLevel.ACCESS);
    }

    @Override
    public List<ClaimSummary> claimsOf(UUID owner) {
        var opt = plugin.modules().get("regions");
        if (owner == null || opt.isEmpty() || !(opt.get() instanceof RegionsModule mod)) return List.of();
        List<Region> owned = ClaimInfo.ownedBy(mod.manager().all(), owner);
        ClaimLockBridge locks = ClaimLockBridge.active();
        return owned.stream()
            .filter(r -> r.name().startsWith("claim|"))
            .map(r -> new ClaimSummary(ClaimInfo.label(plugin.translator(), owned, r), locks == null ? 0 : Math.max(0, locks.count(r))))
            .toList();
    }

    @Override
    public WorldProfileService worldProfiles() {
        return plugin.worldProfileService();
    }
}

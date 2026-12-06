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
package dev.zellys.guard.claim;

import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.region.Region;
import dev.zellys.guard.region.RegionManager;
import dev.zellys.guard.region.RegionStore;
import dev.zellys.guard.thread.ThreadRouter;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import java.util.UUID;
import java.util.function.ToLongFunction;
import org.bukkit.OfflinePlayer;

public final class ClaimExpiry {
    private final ZellysGuard plugin;
    private final RegionManager manager;
    private final RegionStore store;
    private ScheduledTask task;

    public ClaimExpiry(ZellysGuard plugin, RegionManager manager, RegionStore store) {
        this.plugin = plugin;
        this.manager = manager;
        this.store = store;
    }

    public void start() {
        if (plugin.guardConfig().claimsExpirationDays() <= 0) {
            return;
        }
        task = ThreadRouter.asyncRepeating(plugin, 6L * 3_600_000L, () -> ThreadRouter.global(plugin, this::sweep));
        ThreadRouter.global(plugin, this::sweep);
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
    }

    void sweep() {
        int days = plugin.guardConfig().claimsExpirationDays();
        if (days <= 0) {
            return;
        }
        ToLongFunction<UUID> lastSeen = id -> {
            OfflinePlayer player = plugin.getServer().getOfflinePlayer(id);
            return player.isOnline() ? System.currentTimeMillis() : player.getLastSeen();
        };
        for (Region claim : expired(manager, lastSeen, System.currentTimeMillis(), days)) {
            removeWithChildren(manager, store, claim);
            plugin.getLogger().info(plugin.translator().get(TranslationKey.CLAIM_EXPIRED, claim.name(), days));
        }
    }

    static java.util.List<Region> expired(RegionManager manager, ToLongFunction<UUID> lastSeen, long now, int days) {
        long cutoff = now - days * 86_400_000L;
        java.util.List<Region> result = new java.util.ArrayList<>();
        for (Region region : manager.all()) {
            if (!region.name().startsWith("claim|") || region.owners().isEmpty()) {
                continue;
            }
            boolean allInactive = true;
            for (UUID owner : region.owners()) {
                long seen = lastSeen.applyAsLong(owner);
                if (seen <= 0 || seen >= cutoff) {
                    allInactive = false;
                    break;
                }
            }
            if (allInactive) {
                result.add(region);
            }
        }
        return result;
    }

    public static void removeWithChildren(RegionManager manager, RegionStore store, Region claim) {
        dev.zellys.guard.link.ClaimLockBridge.claimRemoved(claim);
        for (Region child : manager.childrenOf(claim.id())) {
            manager.removeRegion(child.id());
            if (store != null) {
                store.delete(child.id());
            }
        }
        manager.removeRegion(claim.id());
        if (store != null) {
            store.delete(claim.id());
        }
    }
}

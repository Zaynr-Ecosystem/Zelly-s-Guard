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
package dev.zellys.guard.thread;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.papermc.paper.threadedregions.scheduler.EntityScheduler;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.Test;

final class ThreadRouterTest {
    @SuppressWarnings("unchecked")
    @Test
    void entityLaterClampsNonPositiveDelayToOneTick() {
        AtomicLong capturedDelay = new AtomicLong(-1L);
        List<String> events = new ArrayList<>();

        EntityScheduler scheduler = (EntityScheduler) Proxy.newProxyInstance(
                EntityScheduler.class.getClassLoader(),
                new Class<?>[]{EntityScheduler.class},
                (proxy, method, args) -> {
                    if ("runDelayed".equals(method.getName()) && args != null && args.length >= 4) {
                        capturedDelay.set((Long) args[3]);
                        ((Consumer<Object>) args[1]).accept(null);
                    }
                    return null;
                }
        );
        Player player = (Player) Proxy.newProxyInstance(
                Player.class.getClassLoader(),
                new Class<?>[]{Player.class},
                (proxy, method, args) -> "getScheduler".equals(method.getName()) ? scheduler : null
        );
        Server server = (Server) Proxy.newProxyInstance(
                Server.class.getClassLoader(),
                new Class<?>[]{Server.class},
                (proxy, method, args) -> false
        );
        Plugin plugin = (Plugin) Proxy.newProxyInstance(
                Plugin.class.getClassLoader(),
                new Class<?>[]{Plugin.class},
                (proxy, method, args) -> "getServer".equals(method.getName()) ? server : null
        );

        AtomicBoolean ran = new AtomicBoolean(false);
        ThreadRouter.entityLater(plugin, player, 0L, () -> {
            ran.set(true);
            events.add("ran");
        });

        assertEquals(1L, capturedDelay.get());
        assertTrue(ran.get());
        assertEquals(List.of("ran"), events);

        capturedDelay.set(-1L);
        ThreadRouter.entityLater(plugin, player, -5L, () -> {});
        assertEquals(1L, capturedDelay.get());
    }

    @Test
    void regionExecutesDirectlyWhenOwnedAndDispatchesOtherwise() {
        AtomicBoolean owned = new AtomicBoolean(true);
        AtomicBoolean scheduled = new AtomicBoolean(false);
        io.papermc.paper.threadedregions.scheduler.RegionScheduler regionScheduler =
                (io.papermc.paper.threadedregions.scheduler.RegionScheduler) Proxy.newProxyInstance(
                        io.papermc.paper.threadedregions.scheduler.RegionScheduler.class.getClassLoader(),
                        new Class<?>[]{io.papermc.paper.threadedregions.scheduler.RegionScheduler.class},
                        (proxy, method, args) -> {
                            if ("execute".equals(method.getName()) && args != null && args.length >= 3) {
                                scheduled.set(true);
                                ((Runnable) args[2]).run();
                            }
                            return null;
                        }
                );
        Server server = (Server) Proxy.newProxyInstance(
                Server.class.getClassLoader(),
                new Class<?>[]{Server.class},
                (proxy, method, args) -> {
                    if ("isOwnedByCurrentRegion".equals(method.getName())) {
                        return owned.get();
                    }
                    if ("getRegionScheduler".equals(method.getName())) {
                        return regionScheduler;
                    }
                    return false;
                }
        );
        Plugin plugin = (Plugin) Proxy.newProxyInstance(
                Plugin.class.getClassLoader(),
                new Class<?>[]{Plugin.class},
                (proxy, method, args) -> "getServer".equals(method.getName()) ? server : null
        );
        org.bukkit.Location loc = new org.bukkit.Location(null, 1, 64, 1);

        AtomicBoolean directRan = new AtomicBoolean(false);
        ThreadRouter.region(plugin, loc, () -> directRan.set(true));
        assertTrue(directRan.get());
        assertEquals(false, scheduled.get());

        owned.set(false);
        AtomicBoolean dispatchedRan = new AtomicBoolean(false);
        ThreadRouter.region(plugin, loc, () -> dispatchedRan.set(true));
        assertTrue(scheduled.get());
        assertTrue(dispatchedRan.get());
    }
}

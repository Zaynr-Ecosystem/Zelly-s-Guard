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
package dev.zellys.guard;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.zellys.guard.antixray.AntiXrayModule;
import dev.zellys.guard.blacklist.BlacklistModule;
import dev.zellys.guard.claim.ClaimCommand;
import dev.zellys.guard.claim.ClaimModule;
import dev.zellys.guard.claim.ClaimTool;
import dev.zellys.guard.claim.ClaimVisualizer;
import dev.zellys.guard.combat.CombatListener;
import dev.zellys.guard.combat.CombatManager;
import dev.zellys.guard.common.region.Bounds;
import dev.zellys.guard.common.translation.Translator;
import dev.zellys.guard.dialog.DialogState;
import dev.zellys.guard.dialog.impl.ModDialogBridge;
import dev.zellys.guard.graves.GravesModule;
import dev.zellys.guard.link.NexusLink;
import dev.zellys.guard.logging.ActionQueue;
import dev.zellys.guard.logging.LogDatabase;
import dev.zellys.guard.logging.LoggingListener;
import dev.zellys.guard.logging.LoggingModule;
import dev.zellys.guard.module.GuardModule;
import dev.zellys.guard.module.ModuleRegistry;
import dev.zellys.guard.pvp.PvPListener;
import dev.zellys.guard.pvp.PvPManager;
import dev.zellys.guard.pvp.PvPModule;
import dev.zellys.guard.region.Cuboid;
import dev.zellys.guard.region.Region;
import dev.zellys.guard.region.RegionFlags;
import dev.zellys.guard.region.RegionManager;
import dev.zellys.guard.region.RegionsModule;
import dev.zellys.guard.setup.SetupNoticeListener;
import dev.zellys.guard.stones.StonesModule;
import dev.zellys.guard.storage.Database;
import dev.zellys.nexus.api.NexusApi;
import io.papermc.paper.threadedregions.scheduler.AsyncScheduler;
import io.papermc.paper.threadedregions.scheduler.EntityScheduler;
import io.papermc.paper.threadedregions.scheduler.GlobalRegionScheduler;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.logging.Logger;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.PluginDescriptionFile;
import org.bukkit.plugin.ServicesManager;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import sun.misc.Unsafe;

final class ShutdownAndAsyncIoTest {
    private NexusApi previousApi;

    @AfterEach
    void tearDown() throws Exception {
        if (previousApi != null) {
            setLinkApi(previousApi);
            previousApi = null;
        }
    }

    @Test
    void onDisableCancelsPluginTasksAndClearsDialogState(@TempDir Path tempDir) throws Exception {
        AtomicInteger asyncCancelled = new AtomicInteger();
        AtomicInteger globalCancelled = new AtomicInteger();
        AtomicInteger servicesUnregistered = new AtomicInteger();

        AsyncScheduler asyncScheduler = (AsyncScheduler) Proxy.newProxyInstance(
                AsyncScheduler.class.getClassLoader(),
                new Class<?>[]{AsyncScheduler.class},
                (proxy, method, args) -> {
                    if ("cancelTasks".equals(method.getName())) {
                        asyncCancelled.incrementAndGet();
                    }
                    return null;
                }
        );
        GlobalRegionScheduler globalScheduler = (GlobalRegionScheduler) Proxy.newProxyInstance(
                GlobalRegionScheduler.class.getClassLoader(),
                new Class<?>[]{GlobalRegionScheduler.class},
                (proxy, method, args) -> {
                    if ("cancelTasks".equals(method.getName())) {
                        globalCancelled.incrementAndGet();
                    }
                    return null;
                }
        );
        ServicesManager servicesManager = (ServicesManager) Proxy.newProxyInstance(
                ServicesManager.class.getClassLoader(),
                new Class<?>[]{ServicesManager.class},
                (proxy, method, args) -> {
                    if ("unregisterAll".equals(method.getName())) {
                        servicesUnregistered.incrementAndGet();
                    }
                    return null;
                }
        );
        Server server = (Server) Proxy.newProxyInstance(
                Server.class.getClassLoader(),
                new Class<?>[]{Server.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getAsyncScheduler" -> asyncScheduler;
                    case "getGlobalRegionScheduler" -> globalScheduler;
                    case "getServicesManager" -> servicesManager;
                    case "getLogger" -> Logger.getLogger("ShutdownAndAsyncIoTest");
                    default -> defaultValue(method.getReturnType());
                }
        );

        ZellysGuard plugin = allocatePlugin(tempDir, server);

        UUID pid = UUID.randomUUID();
        Player player = fakePlayer(pid, "Leaker");
        DialogState.push(player, p -> {});

        plugin.onDisable();

        assertEquals(1, servicesUnregistered.get());
        assertEquals(1, asyncCancelled.get(), "onDisable must cancel AsyncScheduler tasks");
        assertEquals(1, globalCancelled.get(), "onDisable must cancel GlobalRegionScheduler tasks");
        assertFalse(DialogState.pop(player), "onDisable must clear DialogState back stacks");
    }

    @Test
    void everyListenerRegisteringModuleOverridesDisable() throws Exception {
        List<Class<? extends GuardModule>> modulesWithListeners = List.of(
                RegionsModule.class,
                ClaimModule.class,
                StonesModule.class,
                GravesModule.class,
                PvPModule.class,
                AntiXrayModule.class,
                BlacklistModule.class
        );
        for (Class<? extends GuardModule> cls : modulesWithListeners) {
            Method disable = cls.getMethod("disable");
            assertNotEquals(GuardModule.class, disable.getDeclaringClass(),
                    cls.getSimpleName() + " must override disable() to unregister its listeners");
        }
    }

    @SuppressWarnings("unchecked")
    @Test
    void loggingModuleReloadOffloadsFlushToAsyncScheduler(@TempDir Path tempDir) throws Exception {
        List<Runnable> asyncQueue = new ArrayList<>();
        AsyncScheduler asyncScheduler = (AsyncScheduler) Proxy.newProxyInstance(
                AsyncScheduler.class.getClassLoader(),
                new Class<?>[]{AsyncScheduler.class},
                (proxy, method, args) -> {
                    if ("runNow".equals(method.getName()) && args != null && args.length >= 2) {
                        Consumer<Object> consumer = (Consumer<Object>) args[1];
                        asyncQueue.add(() -> consumer.accept(null));
                    }
                    return null;
                }
        );
        Server server = (Server) Proxy.newProxyInstance(
                Server.class.getClassLoader(),
                new Class<?>[]{Server.class},
                (proxy, method, args) -> "getAsyncScheduler".equals(method.getName()) ? asyncScheduler : defaultValue(method.getReturnType())
        );

        ZellysGuard plugin = allocatePlugin(tempDir, server);
        LogDatabase db = new LogDatabase();
        LoggingModule module = new LoggingModule(plugin, db);
        module.queue().push(new LogDatabase.LogEntry("world", 1, 64, 1, "u1", "Alice", "break", "STONE", "", System.currentTimeMillis()));

        module.reload();

        assertEquals(1, asyncQueue.size(), "LoggingModule.reload() must offload flush() to AsyncScheduler");
        assertTrue(db.lookupAt("world", 1, 64, 1, 10).isEmpty(), "Flush must not execute synchronously on caller thread");

        asyncQueue.get(0).run();
        assertEquals(1, db.lookupAt("world", 1, 64, 1, 10).size());
    }

    @Test
    void actionQueueAndLogDatabaseMemoryFallbackAreBounded() throws Exception {
        ActionQueue queue = new ActionQueue();
        for (int i = 0; i < 20_000; i++) {
            queue.push("action-" + i);
        }
        int drained = 0;
        while (queue.poll() != null) {
            drained++;
        }
        assertTrue(drained <= 10_000, "ActionQueue must be bounded, drained: " + drained);

        LogDatabase db = new LogDatabase();
        long now = System.currentTimeMillis();
        for (int i = 0; i < 5_000; i++) {
            db.insert(new LogDatabase.LogEntry("world", i, 64, 0, "u", "Alice", "break", "STONE", "", now + i));
        }
        Field fallbackField = LogDatabase.class.getDeclaredField("memoryFallback");
        fallbackField.setAccessible(true);
        java.util.Collection<?> fallback = (java.util.Collection<?>) fallbackField.get(db);
        assertTrue(fallback.size() <= 2_000, "LogDatabase memoryFallback must be bounded, size: " + fallback.size());
    }

    @Test
    void perPlayerMapsAndSetsClearOnPlayerQuit(@TempDir Path tempDir) throws Exception {
        previousApi = NexusLink.api();
        setLinkApi(null);

        UUID pid = UUID.randomUUID();
        Player player = fakePlayer(pid, "Quitter");
        PlayerQuitEvent quitEvent = new PlayerQuitEvent(player, Component.text("quit"));

        ClaimVisualizer visualizer = new ClaimVisualizer();
        ClaimTool tool = new ClaimTool(null, new RegionManager(), null, visualizer);
        tool.getSession(player);
        Field sessionsField = ClaimTool.class.getDeclaredField("sessions");
        sessionsField.setAccessible(true);
        Map<?, ?> sessions = (Map<?, ?>) sessionsField.get(tool);
        assertEquals(1, sessions.size());
        invokeQuitHandler(tool, quitEvent);
        assertTrue(sessions.isEmpty(), "ClaimTool sessions map must clear on PlayerQuitEvent");

        LoggingModule loggingModule = new LoggingModule(null, new LogDatabase());
        loggingModule.setInspecting(pid, true);
        assertTrue(loggingModule.isInspecting(pid));
        invokeQuitHandler(loggingModule.listener(), quitEvent);
        assertFalse(loggingModule.isInspecting(pid), "LoggingModule inspectors set must clear on PlayerQuitEvent");

        CombatManager combatManager = new CombatManager();
        combatManager.tag(player, 1);
        Field taggedField = CombatManager.class.getDeclaredField("tagged");
        taggedField.setAccessible(true);
        @SuppressWarnings("unchecked")
        Map<UUID, Long> taggedMap = (Map<UUID, Long>) taggedField.get(combatManager);
        taggedMap.put(pid, System.currentTimeMillis() - 10_000L);
        CombatListener combatListener = new CombatListener(null, combatManager);
        combatListener.onQuit(quitEvent);
        assertTrue(taggedMap.isEmpty(), "CombatManager must remove expired player entry on PlayerQuitEvent");

        PvPManager pvpManager = new PvPManager();
        pvpManager.recordToggle(pid);
        Field lastToggleField = PvPManager.class.getDeclaredField("lastToggleMillis");
        lastToggleField.setAccessible(true);
        @SuppressWarnings("unchecked")
        Map<UUID, Long> lastToggleMap = (Map<UUID, Long>) lastToggleField.get(pvpManager);
        lastToggleMap.put(pid, System.currentTimeMillis() - 120_000L);
        PvPListener pvpListener = new PvPListener(null, pvpManager);
        invokeQuitHandler(pvpListener, quitEvent);
        assertTrue(lastToggleMap.isEmpty(), "PvPManager must clean expired cooldown entry on PlayerQuitEvent");

        ZellysGuard plugin = allocatePlugin(tempDir, null);
        SetupNoticeListener setupListener = new SetupNoticeListener(plugin);
        DialogState.push(player, p -> {});
        invokeQuitHandler(setupListener, quitEvent);
        assertFalse(DialogState.pop(player), "DialogState must clear on PlayerQuitEvent");
    }

    @SuppressWarnings("unchecked")
    @Test
    void claimCommandTrustAvoidsBlockingOfflinePlayerOnMainThread(@TempDir Path tempDir) throws Exception {
        previousApi = NexusLink.api();
        setLinkApi(null);

        UUID ownerId = UUID.randomUUID();
        UUID friendId = UUID.randomUUID();
        AtomicBoolean blockedMainThread = new AtomicBoolean(false);
        AtomicBoolean asyncInvoked = new AtomicBoolean(false);
        List<String> messages = new ArrayList<>();

        World world = (World) Proxy.newProxyInstance(
                World.class.getClassLoader(),
                new Class<?>[]{World.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getName" -> "world";
                    case "equals" -> args != null && args.length == 1 && proxy == args[0];
                    case "hashCode" -> System.identityHashCode(proxy);
                    default -> defaultValue(method.getReturnType());
                }
        );

        OfflinePlayer offlineFriend = (OfflinePlayer) Proxy.newProxyInstance(
                OfflinePlayer.class.getClassLoader(),
                new Class<?>[]{OfflinePlayer.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getUniqueId" -> friendId;
                    case "getName" -> "OfflineBuddy";
                    default -> defaultValue(method.getReturnType());
                }
        );

        AtomicBoolean inAsync = new AtomicBoolean(false);
        AsyncScheduler asyncScheduler = (AsyncScheduler) Proxy.newProxyInstance(
                AsyncScheduler.class.getClassLoader(),
                new Class<?>[]{AsyncScheduler.class},
                (proxy, method, args) -> {
                    if ("runNow".equals(method.getName()) && args != null && args.length >= 2) {
                        asyncInvoked.set(true);
                        inAsync.set(true);
                        try {
                            ((Consumer<Object>) args[1]).accept(null);
                        } finally {
                            inAsync.set(false);
                        }
                    }
                    return null;
                }
        );
        EntityScheduler entityScheduler = (EntityScheduler) Proxy.newProxyInstance(
                EntityScheduler.class.getClassLoader(),
                new Class<?>[]{EntityScheduler.class},
                (proxy, method, args) -> {
                    if ("run".equals(method.getName()) && args != null && args.length >= 2) {
                        ((Consumer<Object>) args[1]).accept(null);
                    }
                    return null;
                }
        );

        Player owner = (Player) Proxy.newProxyInstance(
                Player.class.getClassLoader(),
                new Class<?>[]{Player.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getUniqueId" -> ownerId;
                    case "getName" -> "Owner";
                    case "isOnline" -> true;
                    case "getWorld" -> world;
                    case "getLocation" -> new Location(world, 5, 64, 5);
                    case "getScheduler" -> entityScheduler;
                    case "sendMessage" -> {
                        if (args != null && args.length > 0 && args[0] != null) {
                            messages.add(args[0].toString());
                        }
                        yield null;
                    }
                    default -> defaultValue(method.getReturnType());
                }
        );

        Server server = (Server) Proxy.newProxyInstance(
                Server.class.getClassLoader(),
                new Class<?>[]{Server.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getPlayerExact" -> null;
                    case "getOfflinePlayerIfCached" -> null;
                    case "getOfflinePlayer" -> {
                        if (!inAsync.get()) {
                            blockedMainThread.set(true);
                        }
                        yield offlineFriend;
                    }
                    case "getAsyncScheduler" -> asyncScheduler;
                    case "isOwnedByCurrentRegion" -> !inAsync.get();
                    case "getLogger" -> Logger.getLogger("ShutdownAndAsyncIoTest");
                    default -> defaultValue(method.getReturnType());
                }
        );

        Field bukkitServer = Bukkit.class.getDeclaredField("server");
        bukkitServer.setAccessible(true);
        Server previousServer = (Server) bukkitServer.get(null);
        bukkitServer.set(null, server);
        try {
            ZellysGuard plugin = allocatePlugin(tempDir, server);
            RegionManager regionManager = new RegionManager();
            Set<UUID> owners = ConcurrentHashMap.newKeySet();
            owners.add(ownerId);
            Region claim = new Region(
                    UUID.randomUUID(),
                    "claim|Owner|0_0",
                    5,
                    null,
                    owners,
                    new ConcurrentHashMap<>(),
                    new RegionFlags(),
                    new Cuboid(0, 0, 0, 10, 255, 10, world),
                    0L,
                    0L,
                    null
            );
            regionManager.addRegion(claim);

            ClaimCommand cmd = new ClaimCommand(plugin, regionManager, null);
            cmd.run(owner, new String[]{"trust", "OfflineBuddy"});

            assertFalse(blockedMainThread.get(), "Uncached OfflinePlayer lookup must not block the region thread");
            assertTrue(asyncInvoked.get(), "Uncached OfflinePlayer lookup must run on AsyncScheduler");
            assertEquals(dev.zellys.guard.region.TrustLevel.BUILD, claim.levelOf(friendId));
        } finally {
            bukkitServer.set(null, previousServer);
        }
    }

    private static void invokeQuitHandler(Object listener, PlayerQuitEvent event) throws Exception {
        for (Method m : listener.getClass().getMethods()) {
            if (m.isAnnotationPresent(EventHandler.class)
                    && m.getParameterCount() == 1
                    && m.getParameterTypes()[0] == PlayerQuitEvent.class) {
                m.invoke(listener, event);
                return;
            }
        }
        throw new AssertionError(listener.getClass().getSimpleName() + " has no @EventHandler for PlayerQuitEvent");
    }

    private static ZellysGuard allocatePlugin(Path dataDir, Server server) throws Exception {
        Field f = Unsafe.class.getDeclaredField("theUnsafe");
        f.setAccessible(true);
        Unsafe unsafe = (Unsafe) f.get(null);
        ZellysGuard plugin = (ZellysGuard) unsafe.allocateInstance(ZellysGuard.class);

        setField(JavaPlugin.class, plugin, "server", server);
        setField(JavaPlugin.class, plugin, "dataFolder", dataDir.toFile());
        setField(JavaPlugin.class, plugin, "logger", Logger.getLogger("ShutdownAndAsyncIoTest"));
        setField(JavaPlugin.class, plugin, "description",
                new PluginDescriptionFile("ZellysGuard", "0.1.0", "dev.zellys.guard.ZellysGuard"));

        Translator translator = new Translator(dataDir.resolve("lang"), "en", "missing");
        ModuleRegistry modules = new ModuleRegistry(s -> {}, translator);
        setField(ZellysGuard.class, plugin, "translator", translator);
        setField(ZellysGuard.class, plugin, "modules", modules);
        return plugin;
    }

    private static Player fakePlayer(UUID id, String name) {
        return (Player) Proxy.newProxyInstance(
                Player.class.getClassLoader(),
                new Class<?>[]{Player.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getUniqueId" -> id;
                    case "getName" -> name;
                    case "isOnline" -> true;
                    default -> defaultValue(method.getReturnType());
                }
        );
    }

    private static void setField(Class<?> owner, Object target, String name, Object value) throws Exception {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }

    private static void setLinkApi(NexusApi api) throws Exception {
        Method setter = NexusLink.class.getDeclaredMethod("setApiForTest", NexusApi.class);
        setter.setAccessible(true);
        setter.invoke(null, api);
    }

    private static Object defaultValue(Class<?> type) {
        if (type == boolean.class) return false;
        if (type == int.class) return 0;
        if (type == long.class) return 0L;
        if (type == double.class) return 0.0d;
        if (type == float.class) return 0.0f;
        return null;
    }
}

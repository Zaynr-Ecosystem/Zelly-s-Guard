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
package dev.zellys.guard.logging;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.zellys.guard.Permissions;
import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.command.GuardCommand;
import dev.zellys.guard.common.storage.Migration;
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.common.translation.Translator;
import dev.zellys.guard.link.NexusLink;
import dev.zellys.nexus.api.NexusApi;
import io.papermc.paper.threadedregions.scheduler.AsyncScheduler;
import io.papermc.paper.threadedregions.scheduler.EntityScheduler;
import io.papermc.paper.threadedregions.scheduler.RegionScheduler;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import sun.misc.Unsafe;

final class LogDatabaseAndCommandTest {
    @org.junit.jupiter.api.BeforeEach
    void noRepeatLimit() {
        org.bukkit.configuration.MemoryConfiguration delivery = new org.bukkit.configuration.MemoryConfiguration();
        delivery.set("throttle_ms", 0);
        dev.zellys.guard.text.DeliverySettings.apply(delivery);
    }

    @org.junit.jupiter.api.AfterEach
    void defaultDelivery() {
        dev.zellys.guard.text.DeliverySettings.apply(null);
    }

    @TempDir
    Path tempDir;

    private ZellysGuard plugin;
    private Translator translator;
    private String jdbcUrl;

    @BeforeEach
    void setUp() throws Exception {
        Field f = Unsafe.class.getDeclaredField("theUnsafe");
        f.setAccessible(true);
        Unsafe unsafe = (Unsafe) f.get(null);
        plugin = (ZellysGuard) unsafe.allocateInstance(ZellysGuard.class);
        translator = new Translator(tempDir, "en", "missing");
        Field translatorField = ZellysGuard.class.getDeclaredField("translator");
        translatorField.setAccessible(true);
        translatorField.set(plugin, translator);

        jdbcUrl = "jdbc:sqlite:" + tempDir.resolve("logs.db");
        try (Connection conn = DriverManager.getConnection(jdbcUrl)) {
            Migration.apply(conn, LoggingSchema.migrations());
        }
    }

    @Test
    void insertsAndQueriesSqliteLogsWithFilters() {
        LogDatabase db = new LogDatabase(() -> DriverManager.getConnection(jdbcUrl));
        long now = System.currentTimeMillis();

        db.insert(new LogDatabase.LogEntry("world", 10, 64, 20, "uuid-1", "Alice", "break", "DIAMOND_ORE", "", now - 5_000L));
        db.insert(new LogDatabase.LogEntry("world", 10, 64, 20, "uuid-2", "Bob", "place", "STONE", "", now - 2_000L));
        db.insert(new LogDatabase.LogEntry("world", 500, 64, 500, "uuid-1", "Alice", "container", "CHEST", "open", now - 1_000L));
        db.insert(new LogDatabase.LogEntry("world", 11, 64, 21, "uuid-1", "Alice", "break", "OAK_LOG", "", now - 7_200_000L));

        List<LogDatabase.LogEntry> atBlock = db.lookupAt("world", 10, 64, 20, 10);
        assertEquals(2, atBlock.size());
        assertEquals("Bob", atBlock.get(0).actorName());
        assertEquals("Alice", atBlock.get(1).actorName());

        List<LogDatabase.LogEntry> filtered = db.lookup(new LogDatabase.LookupFilter(
                "Alice",
                now - 600_000L,
                "world",
                10,
                64,
                20,
                5,
                "break",
                10));
        assertEquals(1, filtered.size());
        assertEquals("DIAMOND_ORE", filtered.get(0).material());
    }

    @Test
    void commandInspectLookupAndRollbackWorkAgainstSqliteDatabase() throws Exception {
        LogDatabase db = new LogDatabase(() -> DriverManager.getConnection(jdbcUrl));
        LoggingModule module = new LoggingModule(plugin, db);
        module.setEnabled(true);
        Field moduleField = ZellysGuard.class.getDeclaredField("loggingModule");
        moduleField.setAccessible(true);
        moduleField.set(plugin, module);

        UUID uuid = UUID.randomUUID();
        World world = proxyWorld("world");
        List<String> messages = new ArrayList<>();
        Player admin = proxyPlayer(uuid, "Admin", world, new Location(world, 10, 64, 20), Set.of(Permissions.ADMIN_T1.node()), messages);

        LogCommand cmd = new LogCommand(plugin);

        cmd.run(admin, new String[] {"inspect"});
        assertTrue(module.isInspecting(uuid));
        assertEquals(translator.get(TranslationKey.LOG_INSPECT_ON), messages.get(0));

        cmd.run(admin, new String[] {"inspect", "off"});
        assertFalse(module.isInspecting(uuid));
        assertEquals(translator.get(TranslationKey.LOG_INSPECT_OFF), messages.get(1));

        Block targetBlock = proxyBlock(world, 11, 64, 20, Material.IRON_ORE);
        Player actor = proxyPlayer(UUID.randomUUID(), "Alice", world, new Location(world, 11, 64, 20), Set.of(), new ArrayList<>());
        module.listener().onBlockBreak(new BlockBreakEvent(targetBlock, actor));
        module.listener().onBlockPlace(new BlockPlaceEvent(
                proxyBlock(world, 12, 64, 20, Material.COBBLESTONE),
                null,
                null,
                null,
                actor,
                true,
                EquipmentSlot.HAND));

        messages.clear();
        cmd.run(admin, new String[] {"lookup", "u:Alice", "t:10m", "r:5", "a:break"});
        assertFalse(messages.isEmpty());
        assertEquals(translator.get(TranslationKey.LOG_EXECUTED), messages.get(0));
        assertTrue(messages.stream().anyMatch(m -> m.contains("Alice") && m.contains("break") && m.contains("IRON_ORE")));

        cmd.run(admin, new String[] {"inspect", "on"});
        messages.clear();
        PlayerInteractEvent inspectClick = new PlayerInteractEvent(
                admin,
                Action.LEFT_CLICK_BLOCK,
                null,
                targetBlock,
                org.bukkit.block.BlockFace.UP,
                EquipmentSlot.HAND);
        module.listener().onInspectInteract(inspectClick);
        assertTrue(inspectClick.isCancelled());
        assertTrue(messages.stream().anyMatch(m -> m.contains("IRON_ORE")));

        messages.clear();
        cmd.run(admin, new String[] {"rollback", "u:Alice", "t:10m", "r:5"});
        assertEquals(translator.get(TranslationKey.LOG_ROLLBACK_DONE, 2), messages.get(0));
    }

    @Test
    void maliciousLookupFiltersRemainParameterizedAndPreserveTable() {
        LogDatabase db = new LogDatabase(() -> DriverManager.getConnection(jdbcUrl));
        db.insert(new LogDatabase.LogEntry(
                "world", 4, 70, 8, UUID.randomUUID().toString(), "Alice", "BREAK", "DIAMOND_ORE", null,
                System.currentTimeMillis()));

        List<String[]> attacks = List.of(
                new String[] {"lookup", "u:' OR '1'='1"},
                new String[] {"lookup", "u:Alice' OR 1=1--"},
                new String[] {"lookup", "a:break'; DROP TABLE guard_logs; --"}
        );
        Player sender = (Player) Proxy.newProxyInstance(
                Player.class.getClassLoader(),
                new Class<?>[] {Player.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getUniqueId" -> UUID.randomUUID();
                    case "getLocation" -> new Location(proxyWorld("world"), 4, 70, 8);
                    case "getWorld" -> proxyWorld("world");
                    default -> defaultValue(method.getReturnType());
                });

        for (String[] args : attacks) {
            LogDatabase.LookupFilter filter = LogCommand.parseFilter(sender, args, 1, 20);
            List<LogDatabase.LogEntry> rows = db.lookup(filter);
            assertTrue(rows.isEmpty(), "Malicious filter should match 0 entries: " + String.join(" ", args));
        }

        LogDatabase.LookupFilter malformedTimeAndRadius = LogCommand.parseFilter(
                sender, new String[] {"lookup", "t:1m'; DROP TABLE guard_logs;--", "r:5;DROP"}, 1, 20);
        assertEquals(0L, malformedTimeAndRadius.sinceMillis());
        assertEquals(null, malformedTimeAndRadius.radius());

        List<LogDatabase.LogEntry> intact = db.lookup(new LogDatabase.LookupFilter(
                "Alice", 0L, null, null, null, null, null, null, 20));
        assertEquals(1, intact.size());
        assertEquals("DIAMOND_ORE", intact.get(0).material());
    }

    @Test
    void commandEnforcesAdminPermissionAndNexusAuthIsolation() throws Exception {
        LogDatabase db = new LogDatabase(() -> DriverManager.getConnection(jdbcUrl));
        LoggingModule module = new LoggingModule(plugin, db);
        module.setEnabled(true);
        Field moduleField = ZellysGuard.class.getDeclaredField("loggingModule");
        moduleField.setAccessible(true);
        moduleField.set(plugin, module);
        db.insert(new LogDatabase.LogEntry(
                "world", 1, 64, 1, UUID.randomUUID().toString(), "Griefer", "BREAK", "STONE", null,
                System.currentTimeMillis()));

        GuardCommand rootCommand = new GuardCommand(plugin);
        UUID noPermId = UUID.randomUUID();
        List<String> noPermMessages = new ArrayList<>();
        Player noPermPlayer = (Player) Proxy.newProxyInstance(
                Player.class.getClassLoader(),
                new Class<?>[] {Player.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getUniqueId" -> noPermId;
                    case "getName" -> "RegularPlayer";
                    case "hasPermission" -> false;
                    case "sendMessage", "sendActionBar" -> {
                        if (args != null && args.length > 0 && args[0] instanceof Component c) {
                            noPermMessages.add(PlainTextComponentSerializer.plainText().serialize(c));
                        }
                        yield null;
                    }
                    default -> defaultValue(method.getReturnType());
                });
        rootCommand.onCommand(noPermPlayer, new String[] {"log", "inspect"});
        rootCommand.onCommand(noPermPlayer, new String[] {"log", "lookup", "u:Griefer"});
        rootCommand.onCommand(noPermPlayer, new String[] {"log", "rollback", "u:Griefer"});
        assertFalse(module.isInspecting(noPermId));
        assertEquals(3, noPermMessages.size());
        String noPermExpected = translator.get(TranslationKey.CMD_NO_PERMISSION);
        for (String msg : noPermMessages) {
            assertEquals(noPermExpected, msg);
            assertFalse(msg.contains("Griefer"));
        }

        LogCommand cmd = new LogCommand(plugin, module);

        NexusApi prevApi = NexusLink.api();
        try {
            NexusApi unauthedApi = (NexusApi) Proxy.newProxyInstance(
                    NexusApi.class.getClassLoader(),
                    new Class<?>[] {NexusApi.class},
                    (proxy, method, args) -> switch (method.getName()) {
                        case "isAuthenticated", "isAuthWorld" -> false;
                        default -> defaultValue(method.getReturnType());
                    });
            NexusLink.setApiForTest(unauthedApi);

            UUID unauthedAdminId = UUID.randomUUID();
            List<String> unauthedMessages = new ArrayList<>();
            Player unauthedAdmin = (Player) Proxy.newProxyInstance(
                    Player.class.getClassLoader(),
                    new Class<?>[] {Player.class},
                    (proxy, method, args) -> switch (method.getName()) {
                        case "getUniqueId" -> unauthedAdminId;
                        case "getName" -> "UnauthedAdmin";
                        case "hasPermission" -> Permissions.ADMIN_T1.node().equals(args[0]);
                        case "sendMessage", "sendActionBar" -> {
                            if (args != null && args.length > 0 && args[0] instanceof Component c) {
                                unauthedMessages.add(PlainTextComponentSerializer.plainText().serialize(c));
                            }
                            yield null;
                        }
                        default -> defaultValue(method.getReturnType());
                    });

            cmd.run(unauthedAdmin, new String[] {"inspect"});
            cmd.run(unauthedAdmin, new String[] {"lookup", "u:Griefer"});
            cmd.run(unauthedAdmin, new String[] {"rollback", "u:Griefer"});
            assertFalse(module.isInspecting(unauthedAdminId));
            assertEquals(3, unauthedMessages.size());
            String authNotice = translator.get(TranslationKey.CMD_AUTH_REQUIRED);
            for (String msg : unauthedMessages) {
                assertEquals(authNotice, msg);
                assertFalse(msg.contains("Griefer"));
            }
        } finally {
            NexusLink.setApiForTest(prevApi);
        }
    }

    @SuppressWarnings("unchecked")
    @Test
    void lookupRollbackAndInspectDispatchSqliteOffCallerThread() throws Exception {
        LogDatabase db = new LogDatabase(() -> DriverManager.getConnection(jdbcUrl));
        LoggingModule module = new LoggingModule(plugin, db);
        module.setEnabled(true);
        db.insert(new LogDatabase.LogEntry(
                "world", 12, 65, 14, UUID.randomUUID().toString(), "Bob", "BREAK", "OAK_LOG", null,
                System.currentTimeMillis()));

        AtomicInteger asyncCalls = new AtomicInteger();
        AtomicInteger ownerCalls = new AtomicInteger();
        AtomicInteger regionCalls = new AtomicInteger();
        List<Runnable> deferredAsync = new ArrayList<>();

        AsyncScheduler asyncScheduler = (AsyncScheduler) Proxy.newProxyInstance(
                AsyncScheduler.class.getClassLoader(),
                new Class<?>[] {AsyncScheduler.class},
                (proxy, method, args) -> {
                    if ("runNow".equals(method.getName()) && args != null && args.length >= 2) {
                        asyncCalls.incrementAndGet();
                        Consumer<Object> consumer = (Consumer<Object>) args[1];
                        deferredAsync.add(() -> consumer.accept(null));
                    }
                    return null;
                });
        RegionScheduler regionScheduler = (RegionScheduler) Proxy.newProxyInstance(
                RegionScheduler.class.getClassLoader(),
                new Class<?>[] {RegionScheduler.class},
                (proxy, method, args) -> {
                    if ("execute".equals(method.getName()) && args != null && args.length >= 3) {
                        regionCalls.incrementAndGet();
                        ((Runnable) args[2]).run();
                    }
                    return null;
                });
        EntityScheduler entityScheduler = (EntityScheduler) Proxy.newProxyInstance(
                EntityScheduler.class.getClassLoader(),
                new Class<?>[] {EntityScheduler.class},
                (proxy, method, args) -> {
                    if ("run".equals(method.getName()) && args != null && args.length >= 2) {
                        ownerCalls.incrementAndGet();
                        ((Consumer<Object>) args[1]).accept(null);
                    }
                    return null;
                });
        Server server = (Server) Proxy.newProxyInstance(
                Server.class.getClassLoader(),
                new Class<?>[] {Server.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getAsyncScheduler" -> asyncScheduler;
                    case "getRegionScheduler" -> regionScheduler;
                    case "isOwnedByCurrentRegion" -> false;
                    case "createBlockData" -> Proxy.newProxyInstance(
                            org.bukkit.block.data.BlockData.class.getClassLoader(),
                            new Class<?>[] {org.bukkit.block.data.BlockData.class},
                            (dataProxy, dataMethod, dataArgs) -> "getMaterial".equals(dataMethod.getName())
                                    ? Material.matchMaterial(String.valueOf(args[0]))
                                    : defaultValue(dataMethod.getReturnType()));
                    default -> defaultValue(method.getReturnType());
                });

        Field serverField = JavaPlugin.class.getDeclaredField("server");
        serverField.setAccessible(true);
        Object prevServer = serverField.get(plugin);
        serverField.set(plugin, server);
        try {
            List<Material> appliedMaterials = new ArrayList<>();
            Block blockStub = (Block) Proxy.newProxyInstance(
                    Block.class.getClassLoader(),
                    new Class<?>[] {Block.class},
                    (proxy, method, args) -> switch (method.getName()) {
                        case "getX" -> 12;
                        case "getY" -> 65;
                        case "getZ" -> 14;
                        case "getType" -> Material.AIR;
                        case "setBlockData" -> {
                            if (args != null && args.length > 0 && args[0] instanceof org.bukkit.block.data.BlockData data) {
                                appliedMaterials.add(data.getMaterial());
                            }
                            yield null;
                        }
                        default -> defaultValue(method.getReturnType());
                    });
            World world = (World) Proxy.newProxyInstance(
                    World.class.getClassLoader(),
                    new Class<?>[] {World.class},
                    (proxy, method, args) -> switch (method.getName()) {
                        case "getName" -> "world";
                        case "getBlockAt" -> blockStub;
                        case "equals" -> proxy == args[0];
                        default -> defaultValue(method.getReturnType());
                    });
            List<String> messages = new ArrayList<>();
            UUID adminId = UUID.randomUUID();
            Player admin = (Player) Proxy.newProxyInstance(
                    Player.class.getClassLoader(),
                    new Class<?>[] {Player.class},
                    (proxy, method, args) -> switch (method.getName()) {
                        case "getUniqueId" -> adminId;
                        case "getName" -> "AsyncAdmin";
                        case "isOnline" -> true;
                        case "getWorld" -> world;
                        case "getScheduler" -> entityScheduler;
                        case "hasPermission" -> Permissions.ADMIN_T1.node().equals(args[0]);
                        case "sendMessage", "sendActionBar" -> {
                            if (args != null && args.length > 0 && args[0] instanceof Component c) {
                                messages.add(PlainTextComponentSerializer.plainText().serialize(c));
                            }
                            yield null;
                        }
                        default -> defaultValue(method.getReturnType());
                    });

            LogCommand cmd = new LogCommand(plugin, module);
            cmd.run(admin, new String[] {"lookup", "u:Bob"});
            assertEquals(1, asyncCalls.get());
            assertEquals(0, ownerCalls.get());
            assertTrue(messages.isEmpty());

            deferredAsync.remove(0).run();
            assertEquals(1, ownerCalls.get());
            assertTrue(messages.stream().anyMatch(m -> m.contains("Bob break OAK_LOG")));

            cmd.run(admin, new String[] {"rollback", "u:Bob"});
            assertEquals(2, asyncCalls.get());
            deferredAsync.remove(0).run();
            assertEquals(1, regionCalls.get());
            assertEquals(List.of(Material.OAK_LOG), appliedMaterials);
            assertEquals(2, ownerCalls.get());

            module.setInspecting(adminId, true);
            Block targetBlock = proxyBlock(world, 12, 65, 14, Material.OAK_LOG);
            messages.clear();
            module.listener().onInspectInteract(new PlayerInteractEvent(
                    admin, Action.RIGHT_CLICK_BLOCK, null, targetBlock, org.bukkit.block.BlockFace.UP, EquipmentSlot.HAND));
            assertEquals(3, asyncCalls.get());
            assertTrue(messages.isEmpty());
            deferredAsync.remove(0).run();
            assertEquals(3, ownerCalls.get());
            assertTrue(messages.stream().anyMatch(m -> m.contains("Bob break OAK_LOG")));
        } finally {
            serverField.set(plugin, prevServer);
        }
    }

    @Test
    void actionConsumerFlushRespectsMaxItemsBatchSize() {
        LogDatabase db = new LogDatabase(() -> DriverManager.getConnection(jdbcUrl));
        ActionQueue queue = new ActionQueue();
        ActionConsumer consumer = new ActionConsumer(queue, db);
        long now = System.currentTimeMillis();

        for (int i = 0; i < 5; i++) {
            queue.push(new LogDatabase.LogEntry("world", i, 64, 0, "uuid-" + i, "Actor", "break", "STONE", "", now + i));
        }

        consumer.flush(2);
        assertEquals(2, db.lookup(new LogDatabase.LookupFilter(null, 0L, "world", 0, 64, 0, 10, null, 10)).size());

        consumer.flush(2);
        assertEquals(4, db.lookup(new LogDatabase.LookupFilter(null, 0L, "world", 0, 64, 0, 10, null, 10)).size());

        consumer.flush();
        assertEquals(5, db.lookup(new LogDatabase.LookupFilter(null, 0L, "world", 0, 64, 0, 10, null, 10)).size());
    }

    private static Block proxyBlock(World world, int x, int y, int z, Material material) {
        return (Block) Proxy.newProxyInstance(
                Block.class.getClassLoader(),
                new Class<?>[] {Block.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getWorld" -> world;
                    case "getX" -> x;
                    case "getY" -> y;
                    case "getZ" -> z;
                    case "getType" -> material;
                    case "getBlockData" -> Proxy.newProxyInstance(
                            org.bukkit.block.data.BlockData.class.getClassLoader(),
                            new Class<?>[] {org.bukkit.block.data.BlockData.class},
                            (dataProxy, dataMethod, dataArgs) -> "getAsString".equals(dataMethod.getName())
                                    ? "minecraft:" + material.name().toLowerCase(java.util.Locale.ROOT)
                                    : defaultValue(dataMethod.getReturnType()));
                    default -> defaultValue(method.getReturnType());
                });
    }

    private static Player proxyPlayer(UUID uuid, String name, World world, Location loc, Set<String> perms, List<String> messages) {
        return (Player) Proxy.newProxyInstance(
                Player.class.getClassLoader(),
                new Class<?>[] {Player.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getUniqueId" -> uuid;
                    case "getName" -> name;
                    case "getWorld" -> world;
                    case "getLocation" -> loc;
                    case "hasPermission" -> perms.contains(String.valueOf(args[0]));
                    case "sendMessage", "sendActionBar" -> {
                        if (args != null && args.length > 0 && args[0] instanceof Component comp) {
                            messages.add(PlainTextComponentSerializer.plainText().serialize(comp));
                        }
                        yield null;
                    }
                    default -> defaultValue(method.getReturnType());
                });
    }

    private static World proxyWorld(String name) {
        return (World) Proxy.newProxyInstance(
                World.class.getClassLoader(),
                new Class<?>[] {World.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getName" -> name;
                    case "equals" -> proxy == args[0];
                    default -> defaultValue(method.getReturnType());
                });
    }

    private static Object defaultValue(Class<?> type) {
        if (type == boolean.class) return false;
        if (type == int.class) return 0;
        if (type == long.class) return 0L;
        if (type == double.class) return 0.0d;
        return null;
    }

    @Test
    void tracksRolledBackStateAndPurgesOldEntries() {
        LogDatabase db = new LogDatabase(() -> DriverManager.getConnection(jdbcUrl));
        long now = System.currentTimeMillis();
        db.insert(new LogDatabase.LogEntry("world", 1, 64, 1, "uuid-1", "Alice", "break", "STONE", "minecraft:stone", now - 3_000L));
        db.insert(new LogDatabase.LogEntry("world", 2, 64, 2, "uuid-1", "Alice", "place", "DIRT", "minecraft:dirt", now - 1_000L));
        db.insert(new LogDatabase.LogEntry("world", 3, 64, 3, "uuid-1", "Alice", "break", "SAND", "", now - 40L * 86_400_000L));
        LogDatabase.LookupFilter alice = new LogDatabase.LookupFilter("Alice", now - 60_000L, null, null, null, null, null, null, 50);

        List<LogDatabase.LogEntry> pending = db.lookupForUndo(alice, false);
        assertEquals(2, pending.size());
        assertEquals("place", pending.get(0).action());
        assertEquals(2, db.markRolledBack(pending, true));
        assertEquals(0, db.lookupForUndo(alice, false).size());

        List<LogDatabase.LogEntry> undone = db.lookupForUndo(alice, true);
        assertEquals(2, undone.size());
        assertEquals("break", undone.get(0).action());
        assertEquals(2, db.markRolledBack(undone, false));
        assertEquals(2, db.lookupForUndo(alice, false).size());

        assertEquals(1, db.purgeOlderThan(now - 30L * 86_400_000L));
        assertEquals(2, db.lookup(new LogDatabase.LookupFilter("Alice", 0L, null, null, null, null, null, null, 50)).size());
        assertEquals("5m", LoggingModule.age(300));
        assertEquals("2d", LoggingModule.age(2 * 86_400));
    }
}

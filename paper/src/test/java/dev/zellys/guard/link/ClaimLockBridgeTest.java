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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.zellys.guard.config.ConfigFiles;
import dev.zellys.guard.common.config.ConfigSchema;
import dev.zellys.guard.config.CoreSchema;
import dev.zellys.guard.config.GuardConfig;
import dev.zellys.guard.region.Cuboid;
import dev.zellys.guard.region.Region;
import dev.zellys.guard.region.RegionFlags;
import dev.zellys.guard.region.RegionManager;
import dev.zellys.guard.region.TrustLevel;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.util.BoundingBox;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ClaimLockBridgeTest {
    private final UUID owner = UUID.randomUUID();
    private final UUID access = UUID.randomUUID();
    private final UUID container = UUID.randomUUID();
    private final UUID builder = UUID.randomUUID();
    private final UUID manager = UUID.randomUUID();
    private final UUID stranger = UUID.randomUUID();
    private final Map<Location, UUID> locked = new HashMap<>();
    private final List<Runnable> pending = new ArrayList<>();
    private boolean held;
    private int reads;
    private String blockLocks;
    private final List<String> calls = new ArrayList<>();
    private boolean loaded = true;
    private final World world = (World) Proxy.newProxyInstance(World.class.getClassLoader(), new Class<?>[] {World.class},
            (proxy, method, args) -> switch (method.getName()) {
                case "equals" -> proxy == args[0];
                case "hashCode" -> 7;
                case "getName" -> "world";
                case "isChunkLoaded" -> loaded;
                case "getBlockAt" -> block(args.length == 1 ? (Location) args[0]
                        : new Location((World) proxy, (int) args[0], (int) args[1], (int) args[2]));
                default -> null;
            });
    private final ClaimLockBridge.Locks locks = new ClaimLockBridge.Locks() {
        @Override
        public CompletableFuture<List<ClaimLockBridge.Entry>> area(String name, BoundingBox box) {
            reads++;
            List<ClaimLockBridge.Entry> found = locked.entrySet().stream()
                    .filter(e -> within(e.getKey(), box))
                    .map(e -> new ClaimLockBridge.Entry(e.getKey(), e.getValue()))
                    .sorted(Comparator.comparingDouble(e -> e.location().getX())).toList();
            if (!held) {
                return CompletableFuture.completedFuture(found);
            }
            CompletableFuture<List<ClaimLockBridge.Entry>> later = new CompletableFuture<>();
            pending.add(() -> later.complete(found));
            return later;
        }

        @Override
        public UUID owner(Block block) {
            return locked.get(block.getLocation());
        }

        @Override
        public String name(Block block) {
            return "";
        }

        @Override
        public boolean transfer(Block block, UUID from, UUID to) {
            calls.add("transfer");
            return locked.replace(block.getLocation(), from, to);
        }

        @Override
        public boolean unlock(Block block) {
            calls.add("unlock " + block.getLocation().getBlockX());
            return locked.remove(block.getLocation()) != null;
        }

        @Override
        public boolean open(Player player, Block block) {
            return true;
        }

        @Override
        public boolean lockable(Block block) {
            return true;
        }

        @Override
        public boolean lockableEntity(Material type, World in) {
            return true;
        }
    };
    private final RegionManager regions = new RegionManager();
    private Region claim;
    private File file;
    @TempDir
    Path folder;

    @BeforeEach
    void claimWithOneMemberPerLevel() {
        Set<UUID> owners = ConcurrentHashMap.newKeySet();
        owners.add(owner);
        claim = new Region(UUID.randomUUID(), "claim|A|1", 5, null, owners, new ConcurrentHashMap<>(Map.of(
                access, TrustLevel.ACCESS, container, TrustLevel.CONTAINER, builder, TrustLevel.BUILD, manager, TrustLevel.MANAGE)),
                new RegionFlags(), new Cuboid(0, -64, 0, 40, 319, 40, world), 0L, 0L, null);
        regions.setFlagDefaults((key, def) -> def);
        regions.addRegion(claim);
        file = folder.resolve("data/land/claims/pending-lock-transfers.yml").toFile();
    }

    private Block block(Location location) {
        return (Block) Proxy.newProxyInstance(Block.class.getClassLoader(), new Class<?>[] {Block.class},
                (proxy, method, args) -> method.getName().equals("getLocation") ? location : null);
    }

    private Player player(UUID id) {
        return (Player) Proxy.newProxyInstance(Player.class.getClassLoader(), new Class<?>[] {Player.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getUniqueId" -> id;
                    case "hasPermission" -> false;
                    default -> null;
                });
    }

    private static void flushQueue() {
        try {
            PendingLockQueue.awaitWrites();
        } catch (InterruptedException | java.util.concurrent.ExecutionException e) {
            throw new IllegalStateException(e);
        }
    }

    private ClaimLockBridge bridge() {
        flushQueue();
        return new ClaimLockBridge(regions, locks, new PendingLockQueue(file, broken -> calls.add("broken")), this::config,
                (location, task) -> task.run(), (location, task) -> task.run(), Runnable::run, failed -> calls.add("failed"));
    }

    private GuardConfig config() {
        if (blockLocks == null) {
            return null;
        }
        ConfigSchema schema = new ConfigSchema();
        CoreSchema.register(schema);
        try {
            Path claims = folder.resolve("modules/land/claims/config.yml");
            Files.createDirectories(claims.getParent());
            Files.writeString(claims, "block_locks:\n  " + blockLocks + "\n");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return GuardConfig.load(new ConfigFiles(folder, schema, warning -> { }, null));
    }

    private static boolean within(Location at, BoundingBox box) {
        return at.getBlockX() >= box.getMinX() && at.getBlockX() < box.getMaxX()
                && at.getBlockY() >= box.getMinY() && at.getBlockY() < box.getMaxY()
                && at.getBlockZ() >= box.getMinZ() && at.getBlockZ() < box.getMaxZ();
    }

    private void answer() {
        List<Runnable> now = List.copyOf(pending);
        pending.clear();
        now.forEach(Runnable::run);
    }

    private static List<Location> places(List<ClaimLockBridge.Entry> entries) {
        return entries.stream().map(ClaimLockBridge.Entry::location).toList();
    }

    private Location at(int x) {
        return new Location(world, x, 64, 5);
    }

    @Test
    void claimTrustOpensOnlyTheOwnersLocks() {
        ClaimLockBridge bridge = bridge();
        Map<UUID, List<Boolean>> expected = Map.of(owner, List.of(true, true), access, List.of(true, false),
                container, List.of(true, true), builder, List.of(true, true), manager, List.of(true, true),
                stranger, List.of(false, false));

        expected.forEach((who, doorAndChest) -> {
            assertEquals(doorAndChest.get(0), bridge.grantsAccess(who, at(1), owner, false), "door " + who);
            assertEquals(doorAndChest.get(1), bridge.grantsAccess(who, at(1), owner, true), "chest " + who);
            assertFalse(bridge.grantsAccess(who, at(1), builder, false), "personal lock " + who);
            assertFalse(bridge.grantsAccess(who, at(90), owner, false), "outside " + who);
        });
    }

    @Test
    void onlyBuildersAndManagersBindTheirLocks() {
        ClaimLockBridge bridge = bridge();

        assertEquals(owner, bridge.memberBindTarget(claim, builder));
        assertEquals(owner, bridge.memberBindTarget(claim, manager));
        for (UUID personal : List.of(owner, access, container, stranger)) {
            assertNull(bridge.memberBindTarget(claim, personal));
        }
        assertNull(bridge.bindTarget(builder, at(1)), "binding is off by default");
    }

    @Test
    void lockSettingsBelongToTheLockOwnerAndClaimManagers() {
        ClaimLockBridge bridge = bridge();

        assertEquals(ClaimLockBridge.MenuRule.PASS, bridge.menuRule(owner, at(1), owner, false));
        assertEquals(ClaimLockBridge.MenuRule.GRANT_MANAGER, bridge.menuRule(manager, at(1), owner, false));
        for (UUID denied : List.of(access, container, builder, stranger)) {
            assertEquals(ClaimLockBridge.MenuRule.DENY, bridge.menuRule(denied, at(1), owner, false));
        }
        assertEquals(ClaimLockBridge.MenuRule.PASS, bridge.menuRule(builder, at(1), builder, false));
        assertEquals(ClaimLockBridge.MenuRule.PASS, bridge.menuRule(stranger, at(1), null, false));
        assertEquals(ClaimLockBridge.MenuRule.PASS, bridge.menuRule(stranger, at(1), owner, true));
        assertEquals(ClaimLockBridge.MenuRule.PASS, bridge.menuRule(stranger, at(90), owner, false));
    }

    @Test
    void visitorsBelowBuildMayNotLock() {
        ClaimLockBridge bridge = bridge();

        for (UUID refused : List.of(stranger, access, container)) {
            assertEquals(claim, bridge.strangerRegion(player(refused), at(1)));
        }
        for (UUID allowed : List.of(owner, builder, manager)) {
            assertNull(bridge.strangerRegion(player(allowed), at(1)));
        }
    }

    @Test
    void splitsTheLocksInsideTheClaimByWhoOwnsThem() {
        locked.put(at(0), owner);
        locked.put(at(2), builder);
        locked.put(at(40), stranger);
        locked.put(at(41), owner);
        locked.put(at(90), stranger);
        ClaimLockBridge bridge = bridge();
        List<ClaimLockBridge.Entry> inside = bridge.load(claim).join();

        assertEquals(List.of(at(0)), places(bridge.ownerLocks(claim, inside)));
        assertEquals(List.of(at(2)), places(bridge.memberLocks(claim, inside)));
        assertEquals(List.of(at(40)), places(bridge.strayLocks(claim, inside)));
    }

    @Test
    void countIsLoadedOnceInTheBackgroundAndRefreshedByLockChanges() {
        locked.put(at(1), owner);
        locked.put(at(2), builder);
        held = true;
        ClaimLockBridge bridge = bridge();

        assertEquals(-1, bridge.count(claim));
        assertEquals("\u2026", bridge.countText(claim));
        assertEquals(1, reads);
        answer();
        assertEquals(1, bridge.count(claim));
        assertEquals("1", bridge.countText(claim));
        assertEquals(1, reads);

        locked.put(at(4), owner);
        bridge.changed(at(90));
        assertEquals(1, reads, "a lock outside the claim");
        bridge.changed(at(4));
        assertEquals(2, reads);
        assertEquals(1, bridge.count(claim), "the old count stays while loading");
        answer();
        assertEquals(2, bridge.count(claim));
        assertEquals(2, reads);
    }

    @Test
    void anOlderReadNeverReplacesANewerOne() {
        held = true;
        ClaimLockBridge bridge = bridge();
        bridge.load(claim);
        locked.put(at(1), owner);
        bridge.load(claim);

        pending.get(1).run();
        pending.get(0).run();

        assertEquals(1, bridge.count(claim));
    }

    @Test
    void transferMovesLoadedLocksAndKeepsTheRestAcrossRestarts() {
        locked.put(at(1), owner);
        locked.put(at(3), builder);
        loaded = false;

        assertEquals(new ClaimLockBridge.Moved(0, 1), bridge().transfer(claim, List.of(owner), stranger).join());
        assertEquals(owner, locked.get(at(1)));
        flushQueue();
        assertTrue(file.isFile());

        loaded = true;
        bridge().drain(world, 0, 0);
        assertEquals(stranger, locked.get(at(1)));
        assertEquals(builder, locked.get(at(3)));
        bridge().drain(world, 0, 0);
        assertEquals(List.of("transfer"), calls);

        locked.put(at(2), owner);
        assertEquals(new ClaimLockBridge.Moved(1, 0), bridge().transfer(claim, List.of(owner), stranger).join());
        assertEquals(stranger, locked.get(at(2)));
    }

    @Test
    void queuedUnlockNeedsNoPlayerAndSparesANewOwner() {
        locked.put(at(1), stranger);
        locked.put(at(2), stranger);
        locked.put(at(3), owner);
        loaded = false;
        ClaimLockBridge bridge = bridge();

        assertEquals(new ClaimLockBridge.Moved(0, 2), bridge.unlockStrays(claim).join());
        locked.put(at(2), builder);
        loaded = true;
        bridge.drain(world, 0, 0);

        assertNull(locked.get(at(1)));
        assertEquals(builder, locked.get(at(2)));
        assertEquals(owner, locked.get(at(3)));
        assertEquals(List.of("unlock 1"), calls);
    }

    @Test
    void aRemovedClaimUnlocksOnlyWhenConfigured() {
        locked.put(at(1), owner);
        locked.put(at(2), builder);

        blockLocks = "on_abandon: keep";
        bridge().removed(claim);
        assertEquals(owner, locked.get(at(1)));

        blockLocks = "on_abandon: unlock";
        bridge().removed(claim);
        assertNull(locked.get(at(1)));
        assertEquals(builder, locked.get(at(2)));
    }

    @Test
    void withTheQueueOffUnloadedLocksAreLeftAlone() {
        locked.put(at(1), owner);
        loaded = false;
        bridge().transfer(claim, List.of(owner), builder).join();
        blockLocks = "queue_unloaded: false";

        loaded = true;
        bridge().drain(world, 0, 0);
        assertEquals(owner, locked.get(at(1)), "an earlier job waits while the queue is off");

        loaded = false;
        locked.put(at(2), builder);
        assertEquals(new ClaimLockBridge.Moved(0, 0), bridge().transfer(claim, List.of(builder), stranger).join());

        blockLocks = "queue_unloaded: true";
        loaded = true;
        bridge().drain(world, 0, 0);
        assertEquals(builder, locked.get(at(1)));
        assertEquals(builder, locked.get(at(2)));
    }

    @Test
    void unreadableQueueIsKeptAside() throws IOException {
        Files.createDirectories(file.getParentFile().toPath());
        Files.writeString(file.toPath(), "jobs:\n- 'nonsense'\n");

        bridge();

        assertEquals(List.of("broken"), calls);
        assertFalse(file.exists());
        assertEquals(1, file.getParentFile().list().length);
    }

    @Test
    void blockProtWithoutTheAreaApiIsDetected() {
        assertFalse(ClaimLockBridge.hasClaimApi(Object.class));
        assertFalse(ClaimLockBridge.hasClaimApi(OldApi.class));
        assertTrue(ClaimLockBridge.hasClaimApi(NewApi.class));
        assertFalse(ClaimLockBridge.hasClaimApi(new ClassLoader(null) { }));
    }

    public static final class OldApi {
        public void registerScopeProvider() {
        }
    }

    public static final class NewApi {
        public void locksInArea() {
        }
    }
}

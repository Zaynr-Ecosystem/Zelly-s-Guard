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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.sean.blockprot.bukkit.events.BlockLockOnPlaceEvent;
import de.sean.blockprot.bukkit.integrations.LockScope;
import dev.zellys.guard.Permissions;
import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.api.GuardApi;
import dev.zellys.guard.api.GuardApiImpl;
import dev.zellys.guard.claim.ClaimCommand;
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.common.translation.Translator;
import dev.zellys.guard.dialog.ClaimLocksDialog;
import dev.zellys.guard.dialog.DialogBridgeFactory;
import dev.zellys.guard.dialog.DialogButton;
import dev.zellys.guard.dialog.DialogOrigin;
import dev.zellys.guard.dialog.RecordingDialogBridge;
import dev.zellys.guard.module.ModuleRegistry;
import dev.zellys.guard.region.Cuboid;
import dev.zellys.guard.region.Region;
import dev.zellys.guard.region.RegionFlags;
import dev.zellys.guard.region.RegionListener;
import dev.zellys.guard.region.RegionManager;
import dev.zellys.guard.region.RegionsModule;
import dev.zellys.guard.region.TrustLevel;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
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
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityPlaceEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.BoundingBox;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import sun.misc.Unsafe;

class ClaimLockSurfacesTest {
    private final UUID owner = UUID.randomUUID();
    private final UUID builder = UUID.randomUUID();
    private final Map<Location, UUID> locked = new HashMap<>();
    private final List<Location> opened = new ArrayList<>();
    private final List<String> messages = new ArrayList<>();
    private final RegionManager regions = new RegionManager();
    private final RecordingDialogBridge dialogs = new RecordingDialogBridge();
    private boolean entitiesLockable = true;
    private ZellysGuard plugin;
    private Translator translator;
    private Region claim;
    private ClaimLockBridge bridge;

    @TempDir
    Path folder;

    private final World world = proxy(World.class, (name, args) -> switch (name) {
        case "getName" -> "world";
        case "isChunkLoaded" -> true;
        case "getChunkAtAsync" -> CompletableFuture.completedFuture((Chunk) null);
        case "getBlockAt" -> block(args.length == 1 ? (Location) args[0]
                : new Location(this.world(), (int) args[0], (int) args[1], (int) args[2]));
        default -> null;
    });

    private World world() {
        return world;
    }

    private final ClaimLockBridge.Locks locks = new ClaimLockBridge.Locks() {
        @Override
        public CompletableFuture<List<ClaimLockBridge.Entry>> area(String name, BoundingBox box) {
            return CompletableFuture.completedFuture(locked.entrySet().stream()
                    .map(e -> new ClaimLockBridge.Entry(e.getKey(), e.getValue()))
                    .sorted(Comparator.comparingDouble(e -> e.location().getX())).toList());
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
            return false;
        }

        @Override
        public boolean unlock(Block block) {
            return false;
        }

        @Override
        public boolean open(Player player, Block block) {
            opened.add(block.getLocation());
            return true;
        }

        @Override
        public boolean lockable(Block block) {
            return true;
        }

        @Override
        public boolean lockableEntity(Material type, World in) {
            return entitiesLockable;
        }
    };

    @BeforeEach
    void setUp() throws Exception {
        Field unsafe = Unsafe.class.getDeclaredField("theUnsafe");
        unsafe.setAccessible(true);
        plugin = (ZellysGuard) ((Unsafe) unsafe.get(null)).allocateInstance(ZellysGuard.class);
        translator = new Translator(folder, "en", "missing");
        set(ZellysGuard.class, plugin, "translator", translator);
        set(JavaPlugin.class, plugin, "server", proxy(Server.class,
                (name, args) -> name.startsWith("isOwnedByCurrentRegion") || name.equals("isGlobalTickThread") ? true : null));
        Set<UUID> owners = ConcurrentHashMap.newKeySet();
        owners.add(owner);
        claim = new Region(UUID.randomUUID(), "claim|Ana|1", 5, null, owners,
                new ConcurrentHashMap<>(Map.of(builder, TrustLevel.BUILD)), new RegionFlags(),
                new Cuboid(0, -64, 0, 40, 319, 40, world), 0L, 0L, null);
        regions.setFlagDefaults((key, def) -> def);
        regions.addRegion(claim);
        bridge = new ClaimLockBridge(regions, locks,
                new PendingLockQueue(folder.resolve("pending.yml").toFile(), broken -> { }), () -> null,
                (location, task) -> task.run(), (location, task) -> task.run(), Runnable::run, failed -> { });
        activate(bridge);
        DialogBridgeFactory.setTestBridge(dialogs);
    }

    @AfterEach
    void tearDown() throws Exception {
        activate(null);
        DialogBridgeFactory.setTestBridge(null);
    }

    @Test
    void adapterScopeCoversTheClaimAndItsMembersOnly() throws Exception {
        BlockProtAdapter adapter = adapter();

        LockScope scope = adapter.scopeAt(at(1));

        assertEquals(claim.id().toString(), scope.id());
        assertEquals(owner, scope.owner());
        assertEquals(Map.of(builder, "build"), scope.members());
        assertNull(adapter.scopeAt(at(90)));
    }

    @Test
    void adapterStopsStrangersLockingOnPlaceInsideTheClaim() throws Exception {
        BlockProtAdapter adapter = adapter();
        BlockLockOnPlaceEvent stranger = new BlockLockOnPlaceEvent(block(at(1)), noticed(at(1)));
        BlockLockOnPlaceEvent member = new BlockLockOnPlaceEvent(block(at(1)), player(builder, false, at(1)));
        BlockLockOnPlaceEvent outside = new BlockLockOnPlaceEvent(block(at(90)), player(UUID.randomUUID(), false, at(90)));

        adapter.onLockOnPlace(stranger);
        adapter.onLockOnPlace(member);
        adapter.onLockOnPlace(outside);

        assertTrue(stranger.isCancelled());
        assertEquals(false, member.isCancelled());
        assertEquals(false, outside.isCancelled());
    }

    @Test
    void strangersCannotPlaceLockableEntitiesInTheClaim() throws Exception {
        claim.flags().set("protected-blocks", false);
        RegionListener listener = new RegionListener(regions, () -> translator);
        EntityPlaceEvent stranger = place(noticed(at(1)));
        EntityPlaceEvent member = place(player(builder, false, at(1)));

        listener.onEntityPlace(stranger);
        listener.onEntityPlace(member);

        assertTrue(stranger.isCancelled());
        assertEquals(false, member.isCancelled());
        entitiesLockable = false;
        EntityPlaceEvent unlockable = place(noticed(at(1)));
        listener.onEntityPlace(unlockable);
        assertEquals(false, unlockable.isCancelled());
    }

    @Test
    void locksDialogListsTheClaimLocksAndOffersToRemoveStrangers() {
        locked.put(at(1), owner);
        locked.put(at(2), builder);
        locked.put(at(3), UUID.randomUUID());

        ClaimLocksDialog.show(plugin, player(owner, true, at(1)), claim, 0, DialogOrigin.NONE);

        List<String> ids = dialogs.lastInvocation().actions().stream().map(DialogButton::id).toList();
        assertTrue(ids.containsAll(List.of("lock_0", "lock_1", "remove_strangers")), ids.toString());
        assertTrue(!ids.contains("lock_2"), ids.toString());
    }

    @Test
    void locksDialogRefusesAPlayerWhoMayNotManageTheClaim() {
        ClaimLocksDialog.show(plugin, player(UUID.randomUUID(), false, at(1)), claim, 0, DialogOrigin.NONE);

        assertTrue(dialogs.invocations().isEmpty());
        assertEquals(List.of(line(TranslationKey.CMD_NO_PERMISSION)), messages);
    }

    @Test
    void claimLocksCommandOpensTheDialogOfTheClaimUnderThePlayer() {
        locked.put(at(1), owner);

        command(player(owner, true, at(1)), "locks");

        assertTrue(dialogs.lastInvocation().actions().stream().anyMatch(b -> b.id().equals("lock_0")));
    }

    @Test
    void claimLocksOpenOpensTheLockAtThoseCoordinates() {
        locked.put(at(1), owner);

        command(player(owner, true, at(1)), "locks", "open", "1", "64", "5");

        assertEquals(List.of(at(1)), opened);
    }

    @Test
    void claimLocksOpenRefusesBadAndOutsideCoordinates() {
        locked.put(at(90), owner);
        Player ana = player(owner, true, at(1));

        command(ana, "locks", "open", "one", "64", "5");
        command(ana, "locks", "open", "90", "64", "5");

        assertTrue(opened.isEmpty());
        assertEquals(2, messages.size());
        assertTrue(messages.get(0).contains("/zg claim locks open <x> <y> <z>"), messages + " " + translator.get(TranslationKey.CMD_USAGE));
        assertEquals(line(TranslationKey.CLAIM_LOCKS_OPEN_FAILED), messages.get(1));
    }

    @Test
    void claimLocksSaysWhenBlockProtReloadedIsNotLinked() throws Exception {
        activate(null);

        command(player(owner, true, at(1)), "locks");

        assertEquals(List.of(line(TranslationKey.CLAIM_LOCKS_UNAVAILABLE)), messages);
    }

    @Test
    void claimsOfListsOnlyTheOwnersClaimsWithTheirLockCount() throws Exception {
        locked.put(at(1), owner);
        locked.put(at(2), owner);
        locked.put(at(3), builder);
        RegionsModule module = new RegionsModule(plugin);
        module.manager().setFlagDefaults((key, def) -> def);
        module.manager().addRegion(claim);
        ModuleRegistry registry = new ModuleRegistry(warning -> { }, translator);
        registry.add(module, true);
        set(ZellysGuard.class, plugin, "modules", registry);
        bridge.load(claim).join();

        List<GuardApi.ClaimSummary> mine = new GuardApiImpl(plugin).claimsOf(owner);

        assertEquals(1, mine.size());
        assertEquals(2, mine.get(0).locks());
        assertTrue(mine.get(0).name().contains("Ana"), mine.get(0).name());
        assertTrue(new GuardApiImpl(plugin).claimsOf(builder).isEmpty());
        assertTrue(new GuardApiImpl(plugin).claimsOf(null).isEmpty());
    }

    @SuppressWarnings("unchecked")
    private Player noticed(Location at) throws Exception {
        UUID id = UUID.randomUUID();
        Field notices = RegionListener.class.getDeclaredField("PROTECTED_NOTICES");
        notices.setAccessible(true);
        ((Map<UUID, Long>) notices.get(null)).put(id, System.currentTimeMillis() + 60_000L);
        return player(id, false, at);
    }

    private void command(Player player, String... args) {
        new ClaimCommand(plugin, regions, null).run(player, args);
    }

    private BlockProtAdapter adapter() throws Exception {
        BlockProtAdapter adapter = new BlockProtAdapter(plugin);
        set(BlockProtAdapter.class, adapter, "bridge", bridge);
        return adapter;
    }

    private String line(TranslationKey key) {
        return PlainTextComponentSerializer.plainText()
                .serialize(dev.zellys.guard.text.Messages.of(translator, key));
    }

    private EntityPlaceEvent place(Player player) {
        Entity stand = proxy(Entity.class, (name, args) -> switch (name) {
            case "getType" -> EntityType.ARMOR_STAND;
            case "getLocation" -> at(1);
            case "getWorld" -> world;
            default -> null;
        });
        return new EntityPlaceEvent(stand, player, block(at(1)), BlockFace.UP, EquipmentSlot.HAND);
    }

    private Block block(Location location) {
        return proxy(Block.class, (name, args) -> switch (name) {
            case "getLocation" -> location;
            case "getType" -> Material.CHEST;
            case "translationKey" -> "block.minecraft.chest";
            default -> null;
        });
    }

    private Player player(UUID id, boolean bypass, Location at) {
        return proxy(Player.class, (name, args) -> switch (name) {
            case "getUniqueId" -> id;
            case "getName" -> "Viewer";
            case "getLocation" -> at;
            case "getWorld" -> world;
            case "isOnline", "isValid" -> true;
            case "hasPermission" -> bypass && Permissions.BYPASS.node().equals(args[0]);
            case "sendMessage", "sendActionBar" -> {
                messages.add(PlainTextComponentSerializer.plainText().serialize((Component) args[0]));
                yield null;
            }
            default -> null;
        });
    }

    private Location at(int x) {
        return new Location(world, x, 64, 5);
    }

    private interface Calls {
        Object call(String name, Object[] args);
    }

    private static <T> T proxy(Class<T> type, Calls calls) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, (self, method, args) -> {
            if (method.getName().equals("equals")) {
                return self == args[0];
            }
            if (method.getName().equals("hashCode")) {
                return System.identityHashCode(self);
            }
            Object result = calls.call(method.getName(), args == null ? new Object[0] : args);
            if (result == null && method.getReturnType().isPrimitive() && method.getReturnType() != void.class) {
                return method.getReturnType() == boolean.class ? false : 0;
            }
            return result;
        }));
    }

    private static void activate(ClaimLockBridge bridge) throws Exception {
        set(ClaimLockBridge.class, null, "active", bridge);
    }

    private static void set(Class<?> type, Object target, String name, Object value) throws Exception {
        Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }
}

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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.common.translation.Translator;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import sun.misc.Unsafe;

final class RegionFlagResolutionTest {
    @TempDir
    Path tempDir;

    private ZellysGuard plugin;
    private Translator translator;
    private World world;
    private RegionManager manager;
    private final UUID ownerId = UUID.randomUUID();

    @BeforeEach
    void setUp() throws Exception {
        Field f = Unsafe.class.getDeclaredField("theUnsafe");
        f.setAccessible(true);
        plugin = (ZellysGuard) ((Unsafe) f.get(null)).allocateInstance(ZellysGuard.class);
        translator = new Translator(tempDir, "en", "missing");
        Field field = ZellysGuard.class.getDeclaredField("translator");
        field.setAccessible(true);
        field.set(plugin, translator);
        world = (World) Proxy.newProxyInstance(World.class.getClassLoader(), new Class<?>[] {World.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getName" -> "world";
                    case "equals" -> proxy == args[0];
                    case "hashCode" -> 11;
                    case "getHighestBlockYAt" -> 70;
                    default -> null;
                });
        manager = new RegionManager();
    }

    private Region region(String name, UUID parent, int priority, int min, int max) {
        Set<UUID> owners = ConcurrentHashMap.newKeySet();
        owners.add(ownerId);
        Region region = new Region(UUID.randomUUID(), name, priority, parent, owners, new ConcurrentHashMap<>(),
                new RegionFlags(), new Cuboid(min, -64, min, max, 319, max, world), 0L, 0L, null);
        manager.addRegion(region);
        return region;
    }

    private Region global() {
        Region global = new Region(UUID.randomUUID(), RegionCommand.GLOBAL + "|world", Integer.MIN_VALUE, null,
                ConcurrentHashMap.newKeySet(), new ConcurrentHashMap<>(), new RegionFlags(), new GlobalRegion(world), 0L, 0L, null);
        manager.addRegion(global);
        return global;
    }

    private Player stranger() {
        UUID id = UUID.randomUUID();
        return (Player) Proxy.newProxyInstance(Player.class.getClassLoader(), new Class<?>[] {Player.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getUniqueId" -> id;
                    case "hasPermission" -> false;
                    default -> method.getReturnType() == boolean.class ? false : null;
                });
    }

    private Location at(int x) {
        return new Location(world, x, 64, x);
    }

    @Test
    void flagsResolveFromTheRegionThenItsParentThenTheGlobalRegion() {
        Region parent = region("claim|Owner|0_0", null, 5, 0, 20);
        region("subclaim|Owner|2_2", parent.id(), 6, 2, 5);
        Region global = global();
        assertNull(manager.flagAt(at(3), "fire"));
        global.flags().set("fire", false);
        assertEquals(false, manager.flagAt(at(3), "fire"));
        parent.flags().set("fire", true);
        assertEquals(true, manager.flagAt(at(3), "fire"));
        assertEquals(false, manager.flagAt(at(50), "fire"));
    }

    @Test
    void theGlobalRegionNeverBlocksWithoutAnExplicitDeny() {
        Region global = global();
        assertNull(manager.highestAt(at(50)));
        assertTrue(manager.getRegionsAt(at(50)).isEmpty());
        RegionListener listener = new RegionListener(manager, () -> translator);
        Player player = stranger();
        assertFalse(listener.denied(player, at(50), TrustLevel.BUILD, "build"));
        global.flags().set("build", false);
        assertTrue(listener.denied(player, at(50), TrustLevel.BUILD, "build"));
    }

    @Test
    void useAndChestAccessOpenAClaimToStrangersIndependently() {
        Region claim = region("claim|Owner|0_0", null, 5, 0, 20);
        RegionListener listener = new RegionListener(manager, () -> translator);
        Player player = stranger();
        assertTrue(listener.denied(player, at(3), TrustLevel.ACCESS, "interact", "use"));
        claim.flags().set("use", true);
        assertFalse(listener.denied(player, at(3), TrustLevel.ACCESS, "interact", "use"));
        assertTrue(listener.denied(player, at(3), TrustLevel.CONTAINER, "interact", "chest-access"));
        assertFalse(listener.explicitlyDenied(player, at(3), "item-drop"));
        claim.flags().set("item-drop", false);
        assertTrue(listener.explicitlyDenied(player, at(3), "item-drop"));
    }

    @Test
    void greetingStoresFreeTextAndHomeRoundTrips() {
        Region claim = region("claim|Owner|0_0", null, 5, 0, 20);
        CommandSender sender = (CommandSender) Proxy.newProxyInstance(CommandSender.class.getClassLoader(),
                new Class<?>[] {CommandSender.class}, (proxy, method, args) -> null);
        assertTrue(RegionCommand.applyFlag(plugin, null, sender, claim, "greeting", "&aWelcome to the Farm", false));
        assertEquals("&aWelcome to the Farm", claim.flags().get("greeting"));
        assertTrue(RegionCommand.applyFlag(plugin, null, sender, claim, "greeting", "none", false));
        assertFalse(claim.flags().has("greeting"));
        assertFalse(RegionCommand.applyFlag(plugin, null, sender, claim, "greeting", " ", false));

        Location center = RegionCommand.homeOf(claim);
        assertEquals(10.5, center.getX());
        assertEquals(71, center.getY());
        claim.flags().set("home", RegionCommand.formatHome(new Location(world, 4.5, 65, 6.5, 90f, 10f)));
        Location home = RegionCommand.homeOf(claim);
        assertEquals(4.5, home.getX());
        assertEquals(90f, home.getYaw());
    }

    @Test
    void freshClaimsProtectVisitorsByDefaultAndExplicitFlagsWin() {
        manager.setFlagDefaults((key, def) -> def);
        Region claim = region("claim|Owner|0_0", null, 5, 0, 20);
        RegionListener listener = new RegionListener(manager, () -> translator);
        for (String flag : java.util.List.of("pvp", "explosions", "fire", "mob-griefing")) {
            assertTrue(listener.flagDenied(at(3), flag), flag);
        }
        assertFalse(listener.flagDenied(at(3), "mob-spawning"));
        assertFalse(listener.flagDenied(at(3), "entry"));
        assertTrue(listener.denied(stranger(), at(3), TrustLevel.BUILD, "build"));
        claim.flags().set("explosions", true);
        assertFalse(listener.flagDenied(at(3), "explosions"));
        claim.flags().set("build", true);
        assertFalse(listener.denied(stranger(), at(3), TrustLevel.BUILD, "build"));
        assertFalse(listener.flagDenied(at(50), "explosions"));
    }

    @Test
    void subclaimsInheritTheParentFlagBeforeTheDefault() {
        manager.setFlagDefaults((key, def) -> def);
        Region parent = region("claim|Owner|0_0", null, 5, 0, 20);
        region("subclaim|Owner|2_2", parent.id(), 6, 2, 5);
        assertEquals(false, manager.flagAt(at(3), "pvp"));
        parent.flags().set("pvp", true);
        assertEquals(true, manager.flagAt(at(3), "pvp"));
    }

    @Test
    void configuredDefaultsAndAdminRegionsStayOpen() {
        manager.setFlagDefaults((key, def) -> key.equals("default_protection.pvp") ? false : def);
        region("claim|Owner|0_0", null, 5, 0, 20);
        region("spawn", null, 5, 40, 60);
        RegionListener listener = new RegionListener(manager, () -> translator);
        assertFalse(listener.flagDenied(at(3), "pvp"));
        assertTrue(listener.flagDenied(at(3), "explosions"));
        assertFalse(listener.flagDenied(at(50), "explosions"));
    }

    @Test
    void everyRegistryFlagIsAcceptedByTheCommandAndMenu() {
        for (String flag : FlagRegistry.ids()) {
            assertTrue(RegionCommand.ALLOWED_FLAGS.contains(flag), flag);
            assertTrue(dev.zellys.guard.dialog.ClaimMenuDialog.FLAGS.contains(flag), flag);
        }
    }
}

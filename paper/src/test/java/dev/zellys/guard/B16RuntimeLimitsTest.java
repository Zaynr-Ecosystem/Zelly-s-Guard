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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.zellys.guard.claim.ClaimTool;
import dev.zellys.guard.common.translation.LangFiles;
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.common.translation.Translator;
import dev.zellys.guard.common.world.WorldProfile;
import dev.zellys.guard.config.GuardConfig;
import dev.zellys.guard.graves.GraveListener;
import dev.zellys.guard.graves.GraveManager;
import dev.zellys.guard.region.RegionCommand;
import dev.zellys.guard.region.RegionManager;
import dev.zellys.guard.world.WorldProfileService;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Locale;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.damage.DamageSource;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import sun.misc.Unsafe;

class B16RuntimeLimitsTest {

    private static Unsafe unsafe() throws Exception {
        Field f = Unsafe.class.getDeclaredField("theUnsafe");
        f.setAccessible(true);
        return (Unsafe) f.get(null);
    }

    private static ZellysGuard allocatePlugin(Translator translator, GuardConfig config, WorldProfileService worldProfiles)
            throws Exception {
        ZellysGuard plugin = (ZellysGuard) unsafe().allocateInstance(ZellysGuard.class);
        setField(ZellysGuard.class, plugin, "translator", translator);
        setField(ZellysGuard.class, plugin, "guardConfig", config);
        setField(ZellysGuard.class, plugin, "worldProfileService", worldProfiles);
        return plugin;
    }

    private static void setField(Class<?> cls, Object target, String fieldName, Object value) throws Exception {
        Field f = cls.getDeclaredField(fieldName);
        f.setAccessible(true);
        f.set(target, value);
    }

    private static GuardConfig createConfig(Map<String, Object> raw) throws Exception {
        Constructor<GuardConfig> ctor = GuardConfig.class.getDeclaredConstructor(
                String.class, String.class, boolean.class, boolean.class, boolean.class,
                boolean.class, boolean.class, boolean.class, boolean.class, boolean.class,
                boolean.class, Map.class, Map.class, Map.class, GuardConfig.AutoReloadSettings.class);
        ctor.setAccessible(true);
        return ctor.newInstance(
                "en", "?", true, true, true, true, false, false, true, false, true,
                Map.of(), Map.of(), raw, new GuardConfig.AutoReloadSettings());
    }

    @SuppressWarnings("unchecked")
    private static void putWorldProfile(WorldProfileService service, String worldName, WorldProfile profile)
            throws Exception {
        Field lookupField = WorldProfileService.class.getDeclaredField("profilesByLookup");
        lookupField.setAccessible(true);
        Map<String, WorldProfile> map = (Map<String, WorldProfile>) lookupField.get(service);
        map.clear();
        if (profile != null) {
            map.put(worldName.toLowerCase(Locale.ROOT), profile);
        }
    }

    private static Translator createTranslator(Path tempDir, String lang) {
        return new Translator(tempDir.resolve("lang_" + lang), lang, "?");
    }

    private static World createWorld(String name) {
        return (World) Proxy.newProxyInstance(
                World.class.getClassLoader(),
                new Class<?>[]{World.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getName" -> name;
                    case "getMinHeight" -> -64;
                    case "getMaxHeight" -> 320;
                    case "equals" -> proxy == args[0];
                    case "hashCode" -> System.identityHashCode(proxy);
                    default -> defaultReturn(method.getReturnType());
                });
    }

    private static Object defaultReturn(Class<?> type) {
        if (type == boolean.class) return false;
        if (type == int.class) return 0;
        if (type == long.class) return 0L;
        if (type == double.class) return 0.0;
        if (type == float.class) return 0.0f;
        return null;
    }

    @Test
    void graveListenerRespectsKeepInventoryAndGiveCompass(@TempDir Path tempDir) throws Exception {
        Map<String, Object> raw = new HashMap<>();
        raw.put("graves.give_compass", true);
        raw.put("graves.block.enabled", false);
        Translator translator = createTranslator(tempDir, "en");
        WorldProfileService worldProfiles = new WorldProfileService(null, tempDir.toFile());
        ZellysGuard plugin = allocatePlugin(translator, createConfig(raw), worldProfiles);

        GraveManager manager = new GraveManager(plugin);
        GraveListener listener = new GraveListener(plugin, manager);

        World world = createWorld("world_peaceful");
        UUID playerId = UUID.randomUUID();
        Location deathLoc = new Location(world, 12, 65, -8);
        List<String> messages = new ArrayList<>();
        AtomicReference<Location> compassTarget = new AtomicReference<>();

        Player player = (Player) Proxy.newProxyInstance(
                Player.class.getClassLoader(),
                new Class<?>[]{Player.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getUniqueId" -> playerId;
                    case "getWorld" -> world;
                    case "getLocation" -> deathLoc;
                    case "setCompassTarget" -> {
                        compassTarget.set((Location) args[0]);
                        yield null;
                    }
                    case "sendMessage" -> {
                        if (args != null && args.length > 0 && args[0] instanceof Component c) {
                            messages.add(PlainTextComponentSerializer.plainText().serialize(c));
                        }
                        yield null;
                    }
                    default -> defaultReturn(method.getReturnType());
                });

        // 1. keepInventory = true in WorldProfile -> skips grave creation and sets keepInventory on death event
        WorldProfile keepInvProfile = new WorldProfile(
                "peaceful", true, "world_peaceful", "Peaceful", "HARD", "SURVIVAL",
                false, false, true, true, true, "world_peaceful", 0.0, 64.0, 0.0, 0, 0, 10000, 0, 0,
                true, 8, 64, true, 128);
        putWorldProfile(worldProfiles, "world_peaceful", keepInvProfile);

        DamageSource dmg = (DamageSource) Proxy.newProxyInstance(
                DamageSource.class.getClassLoader(),
                new Class<?>[]{DamageSource.class},
                (p, m, a) -> defaultReturn(m.getReturnType()));
        PlayerDeathEvent deathKeep = new PlayerDeathEvent(player, dmg, new ArrayList<>(), 10, 0, 0, 0, (String) null);
        listener.onDeath(deathKeep);
        assertTrue(deathKeep.getKeepInventory(), "keepInventory must be set true on death event");
        assertTrue(manager.getGraves(playerId).isEmpty(), "No grave should be created when keepInventory is true");

        // 2. keepInventory = false -> creates grave
        WorldProfile pvpProfile = new WorldProfile(
                "pvp", true, "world_peaceful", "PvP", "HARD", "SURVIVAL",
                true, true, false, true, true, "world_peaceful", 0.0, 64.0, 0.0, 0, 0, 10000, 0, 0,
                true, 4, 64, true, 64);
        putWorldProfile(worldProfiles, "world_peaceful", pvpProfile);

        PlayerDeathEvent deathDrop = new PlayerDeathEvent(player, dmg, new ArrayList<>(), 10, 0, 0, 0, (String) null);
        listener.onDeath(deathDrop);
        assertEquals(1, manager.getGraves(playerId).size(), "Grave must be created when keepInventory is false");
        assertTrue(messages.stream().anyMatch(m -> m.contains("Grave created")), "Owner is told a grave was created");
        messages.clear();

        // 3. graveGiveCompass = false -> no compass target or message on respawn
        raw.put("graves.give_compass", false);
        setField(ZellysGuard.class, plugin, "guardConfig", createConfig(raw));
        PlayerRespawnEvent respawnNoCompass = new PlayerRespawnEvent(player, deathLoc, false);
        listener.onRespawn(respawnNoCompass);
        assertNull(compassTarget.get());
        assertTrue(messages.isEmpty());

        // 4. graveGiveCompass = true -> compass target set and GRAVE_COMPASS_GIVEN sent
        raw.put("graves.give_compass", true);
        setField(ZellysGuard.class, plugin, "guardConfig", createConfig(raw));
        PlayerRespawnEvent respawnWithCompass = new PlayerRespawnEvent(player, deathLoc, false);
        listener.onRespawn(respawnWithCompass);
        assertEquals(deathLoc, compassTarget.get());
        assertFalse(messages.isEmpty());
        assertTrue(messages.get(0).contains("12, 65, -8"), "Compass message should include grave coordinates");
    }

    @Test
    void claimToolAndRegionCommandEnforceLimitsAndZeroUnlimited(@TempDir Path tempDir) throws Exception {
        Map<String, Object> raw = new HashMap<>();
        raw.put("regions.min_size", 4);
        raw.put("regions.max_size", 15);
        raw.put("regions.max_per_player", 1);

        Translator translatorEn = createTranslator(tempDir, "en");
        Translator translatorEs = createTranslator(tempDir, "es");
        WorldProfileService worldProfiles = new WorldProfileService(null, tempDir.toFile());
        ZellysGuard plugin = allocatePlugin(translatorEn, createConfig(raw), worldProfiles);

        World world = createWorld("world");
        UUID playerId = UUID.randomUUID();
        List<String> messages = new ArrayList<>();
        AtomicReference<Location> currentLoc = new AtomicReference<>(new Location(world, 1000, 64, 1000));

        Player player = (Player) Proxy.newProxyInstance(
                Player.class.getClassLoader(),
                new Class<?>[]{Player.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getUniqueId" -> playerId;
                    case "getName" -> "Tester";
                    case "getWorld" -> world;
                    case "getLocation" -> currentLoc.get();
                    case "hasPermission", "isOp" -> true;
                    case "sendMessage" -> {
                        if (args != null && args.length > 0 && args[0] instanceof Component c) {
                            messages.add(PlainTextComponentSerializer.plainText().serialize(c));
                        }
                        yield null;
                    }
                    default -> defaultReturn(method.getReturnType());
                });

        RegionManager regionManager = new RegionManager();

        // 1. WorldProfile claimsEnabled = false blocks ClaimTool
        WorldProfile disabledClaimsProfile = new WorldProfile(
                "disabled", true, "world", "Disabled", "HARD", "SURVIVAL", false, false, false, true, true, "world", 0.0, 64.0, 0.0, 0, 0, 10000, 0, 0, false, 4, 64, true, 64);
        putWorldProfile(worldProfiles, "world", disabledClaimsProfile);

        boolean createdDisabled = ClaimTool.createClaimFromCorners(
                plugin, regionManager, null, player,
                new Location(world, 0, 64, 0), new Location(world, 10, 64, 10));
        assertFalse(createdDisabled);
        assertEquals(translatorEn.get(TranslationKey.CLAIM_DISABLED_WORLD), messages.get(messages.size() - 1));

        // 2. GuardConfig regionMaxSize & regionMaxPerPlayer (within limit vs over limit)
        putWorldProfile(worldProfiles, "world", null);

        // Over maxSize (20x20 > 15)
        boolean tooLarge = ClaimTool.createClaimFromCorners(
                plugin, regionManager, null, player,
                new Location(world, 0, 64, 0), new Location(world, 19, 64, 19));
        assertFalse(tooLarge);
        assertEquals(translatorEn.get(TranslationKey.CLAIM_TOO_LARGE, 15), messages.get(messages.size() - 1));

        // Within maxSize (10x10 <= 15) and within maxPerPlayer (0 < 1)
        boolean firstClaim = ClaimTool.createClaimFromCorners(
                plugin, regionManager, null, player,
                new Location(world, 0, 64, 0), new Location(world, 9, 64, 9));
        assertTrue(firstClaim);
        assertEquals(1, regionManager.all().size());

        // Over maxPerPlayer (1 >= 1)
        boolean secondClaim = ClaimTool.createClaimFromCorners(
                plugin, regionManager, null, player,
                new Location(world, 100, 64, 100), new Location(world, 109, 64, 109));
        assertFalse(secondClaim);
        assertEquals(translatorEn.get(TranslationKey.CLAIM_LIMIT_REACHED, 1), messages.get(messages.size() - 1));

        // 3. Value <= 0 (0 or negative) means unlimited for both maxSize and maxPerPlayer
        raw.put("regions.max_size", 0);
        raw.put("regions.max_per_player", -1);
        setField(ZellysGuard.class, plugin, "guardConfig", createConfig(raw));

        boolean unlimitedClaim = ClaimTool.createClaimFromCorners(
                plugin, regionManager, null, player,
                new Location(world, 200, 64, 200), new Location(world, 400, 64, 400));
        assertTrue(unlimitedClaim, "0 / negative limits must allow unlimited size and claim count");
        assertEquals(2, regionManager.all().size());

        // 4. RegionCommand (/zg region create) enforces regionMaxSize and regionMaxPerPlayer (tested in ES)
        setField(ZellysGuard.class, plugin, "translator", translatorEs);
        raw.put("regions.max_size", 11);
        raw.put("regions.max_per_player", 3);
        setField(ZellysGuard.class, plugin, "guardConfig", createConfig(raw));

        RegionCommand regionCmd = new RegionCommand(plugin, regionManager, null);
        // radius 6 -> side = 13 > 11 -> rejected with REGION_TOO_LARGE
        regionCmd.run(player, new String[]{"create", "rg_big", "6"});
        assertEquals(translatorEs.get(TranslationKey.REGION_TOO_LARGE, 11), messages.get(messages.size() - 1));

        // radius 5 -> side = 11 <= 11 -> accepted (3rd region owned by player)
        regionCmd.run(player, new String[]{"create", "rg_ok", "5"});
        assertNotNull(regionManager.findByName("rg_ok"));
        assertEquals(3, regionManager.all().size());

        // 4th region exceeds maxPerPlayer = 3 -> rejected with REGION_LIMIT_REACHED
        currentLoc.set(new Location(world, 2000, 64, 2000));
        regionCmd.run(player, new String[]{"create", "rg_over", "5"});
        assertEquals(translatorEs.get(TranslationKey.REGION_LIMIT_REACHED, 3), messages.get(messages.size() - 1));
    }

}

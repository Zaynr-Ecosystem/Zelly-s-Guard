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
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.common.config.ConfigSchema;
import dev.zellys.guard.common.translation.Translator;
import dev.zellys.guard.config.ConfigFiles;
import dev.zellys.guard.config.CoreSchema;
import dev.zellys.guard.config.GuardConfig;
import dev.zellys.guard.graves.GraveListener;
import dev.zellys.guard.graves.GraveManager;
import dev.zellys.nexus.api.NexusApi;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.damage.DamageSource;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import sun.misc.Unsafe;

class NexusLinkAuthIsolationTest {

    @TempDir
    Path tempDir;

    @Test
    void shouldSkipAuthRespectsNexusAuthenticationAndAuthWorld() {
        NexusApi prev = NexusLink.api();
        try {
            UUID unauthedId = UUID.randomUUID();
            UUID authedId = UUID.randomUUID();
            World authWorld = proxyWorld("nexus_auth");
            World normalWorld = proxyWorld("world");

            NexusLink.setApiForTest(null);
            Player unauthedInNormal = proxyPlayer(unauthedId, normalWorld);
            assertFalse(NexusLink.shouldSkipAuth(unauthedInNormal));
            assertTrue(NexusLink.isAuthenticated(unauthedId));
            assertFalse(NexusLink.isAuthWorld(authWorld));

            NexusLink.setApiForTest(proxyApi(Set.of(authedId), "nexus_auth"));
            assertTrue(NexusLink.shouldSkipAuth(unauthedInNormal));
            assertFalse(NexusLink.isAuthenticated(unauthedId));
            assertTrue(NexusLink.isAuthenticated(authedId));
            assertTrue(NexusLink.isAuthWorld(authWorld));
            assertFalse(NexusLink.isAuthWorld(normalWorld));

            Player authedInAuthWorld = proxyPlayer(authedId, authWorld);
            assertTrue(NexusLink.shouldSkipAuth(authedInAuthWorld));

            Player authedInNormalWorld = proxyPlayer(authedId, normalWorld);
            assertFalse(NexusLink.shouldSkipAuth(authedInNormalWorld));
        } finally {
            NexusLink.setApiForTest(prev);
        }
    }

    @Test
    void graveListenerSkipsUnauthenticatedPlayers() {
        NexusApi prev = NexusLink.api();
        try {
            UUID unauthedId = UUID.randomUUID();
            UUID authedId = UUID.randomUUID();
            World normalWorld = proxyWorld("world");
            NexusLink.setApiForTest(proxyApi(Set.of(authedId), "nexus_auth"));

            GraveManager manager = new GraveManager();
            GraveListener listener = new GraveListener(manager);

            Player unauthed = proxyPlayer(unauthedId, normalWorld);
            listener.onDeath(proxyDeathEvent(unauthed));
            assertTrue(manager.getGraves(unauthedId).isEmpty());

            Player authed = proxyPlayer(authedId, normalWorld);
            listener.onDeath(proxyDeathEvent(authed));
            assertEquals(1, manager.getGraves(authedId).size());
        } finally {
            NexusLink.setApiForTest(prev);
        }
    }

    @Test
    void detectRespectsIntegrateCommandAndMenuToggleWhileAlwaysRegisteringBridge() throws Exception {
        NexusApi prev = NexusLink.api();
        try {
            List<String> menuIds = new ArrayList<>();
            List<String> subcommands = new ArrayList<>();
            List<String> bridgePrefixes = new ArrayList<>();

            NexusApi recordingApi = (NexusApi) Proxy.newProxyInstance(
                    NexusApi.class.getClassLoader(),
                    new Class<?>[]{NexusApi.class},
                    (proxy, method, args) -> switch (method.getName()) {
                        case "registerMenuEntry" -> {
                            menuIds.add((String) args[1]);
                            yield null;
                        }
                        case "registerSubcommand" -> {
                            subcommands.add((String) args[1]);
                            yield null;
                        }
                        case "registerModMenuHandler" -> {
                            bridgePrefixes.add((String) args[0]);
                            yield null;
                        }
                        case "dialogsEnabled", "clanExists", "isAuthenticated", "isAuthWorld", "prefersModMenus" -> false;
                        case "version", "language" -> "";
                        default -> null;
                    });

            ZellysGuard plugin = allocatePlugin(loadGuardConfig(false));
            NexusLink.setApiForTest(recordingApi);

            assertTrue(NexusLink.detect(plugin, null));
            assertEquals(List.of("gd-"), bridgePrefixes);
            assertTrue(menuIds.isEmpty());
            assertTrue(subcommands.isEmpty());

            bridgePrefixes.clear();
            ZellysGuard enabledPlugin = allocatePlugin(loadGuardConfig(true));
            assertTrue(NexusLink.detect(enabledPlugin, null));
            assertEquals(List.of("gd-"), bridgePrefixes);
            assertEquals(List.of("zellys_guard"), menuIds);
            assertEquals(List.of("guard"), subcommands);
        } finally {
            NexusLink.setApiForTest(prev);
        }
    }

    private GuardConfig loadGuardConfig(boolean integrate) throws Exception {
        Path dir = tempDir.resolve(integrate ? "cfg_true" : "cfg_false");
        Files.createDirectories(dir);
        Files.writeString(dir.resolve("config.yml"),
                "nexus:\n  follow_language: true\n  integrate_command_and_menu: " + integrate + "\n");
        ConfigSchema schema = new ConfigSchema();
        CoreSchema.register(schema);
        dev.zellys.guard.stones.StoneSchema.register(schema);
        dev.zellys.guard.blacklist.BlacklistSchema.register(schema);
        Translator translator = new Translator(dir.resolve("lang"), "en", "?");
        ConfigFiles files = new ConfigFiles(dir, schema, msg -> {}, translator);
        return GuardConfig.load(files);
    }

    private static ZellysGuard allocatePlugin(GuardConfig config) throws Exception {
        Field theUnsafe = Unsafe.class.getDeclaredField("theUnsafe");
        theUnsafe.setAccessible(true);
        Unsafe unsafe = (Unsafe) theUnsafe.get(null);
        ZellysGuard plugin = (ZellysGuard) unsafe.allocateInstance(ZellysGuard.class);
        Field cfgField = ZellysGuard.class.getDeclaredField("guardConfig");
        cfgField.setAccessible(true);
        cfgField.set(plugin, config);
        return plugin;
    }

    private static NexusApi proxyApi(Set<UUID> authedIds, String authWorldName) {
        return (NexusApi) Proxy.newProxyInstance(
                NexusApi.class.getClassLoader(),
                new Class<?>[]{NexusApi.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "isAuthenticated" -> args != null && args.length == 1 && authedIds.contains(args[0]);
                    case "isAuthWorld" -> args != null && args.length == 1 && authWorldName.equals(args[0]);
                    case "dialogsEnabled", "clanExists" -> false;
                    case "version", "language" -> "";
                    default -> null;
                });
    }

    private static World proxyWorld(String name) {
        return (World) Proxy.newProxyInstance(
                World.class.getClassLoader(),
                new Class<?>[]{World.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getName" -> name;
                    case "getMinHeight" -> -64;
                    case "equals" -> args != null && args.length == 1 && proxy == args[0];
                    case "hashCode" -> System.identityHashCode(proxy);
                    default -> null;
                });
    }

    private static Player proxyPlayer(UUID id, World world) {
        Location loc = new Location(world, 10, 64, 20);
        return (Player) Proxy.newProxyInstance(
                Player.class.getClassLoader(),
                new Class<?>[]{Player.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getUniqueId" -> id;
                    case "getWorld" -> world;
                    case "getLocation" -> loc;
                    case "getName" -> "Tester";
                    case "equals" -> args != null && args.length == 1 && proxy == args[0];
                    case "hashCode" -> id.hashCode();
                    case "calculateTotalExperiencePoints" -> 0;
                    default -> null;
                });
    }

    private static PlayerDeathEvent proxyDeathEvent(Player player) {
        DamageSource source = (DamageSource) Proxy.newProxyInstance(
                DamageSource.class.getClassLoader(),
                new Class<?>[]{DamageSource.class},
                (proxy, method, args) -> null);
        return new PlayerDeathEvent(player, source, new ArrayList<>(), 10, (String) null);
    }
}

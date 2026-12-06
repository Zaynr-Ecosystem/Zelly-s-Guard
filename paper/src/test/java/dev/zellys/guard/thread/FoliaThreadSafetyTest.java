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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import dev.zellys.guard.Permissions;
import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.combat.CombatListener;
import dev.zellys.guard.combat.CombatManager;
import dev.zellys.guard.common.config.ConfigSchema;
import dev.zellys.guard.common.translation.Translator;
import dev.zellys.guard.config.AutoReloadService;
import dev.zellys.guard.config.ConfigFiles;
import dev.zellys.guard.config.CoreSchema;
import dev.zellys.guard.config.GuardConfig;
import dev.zellys.guard.dialog.DialogButton;
import dev.zellys.guard.dialog.RecordingDialogBridge;
import dev.zellys.guard.dialog.impl.ModDialogBridge;
import dev.zellys.guard.link.NexusLink;
import dev.zellys.guard.module.ModuleRegistry;
import dev.zellys.nexus.api.NexusApi;
import io.papermc.paper.threadedregions.scheduler.EntityScheduler;
import io.papermc.paper.threadedregions.scheduler.GlobalRegionScheduler;
import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.logging.Logger;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.plugin.PluginDescriptionFile;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import sun.misc.Unsafe;

final class FoliaThreadSafetyTest {
    private static final Gson GSON = new Gson();
    private NexusApi previousApi;

    @AfterEach
    void restoreLink() throws Exception {
        if (previousApi != null) {
            setLinkApi(previousApi);
            previousApi = null;
        }
    }

    @SuppressWarnings("unchecked")
    @Test
    void combatListenerRoutesCrossRegionDamagerMutationThroughEntityScheduler(@TempDir Path tempDir) throws Exception {
        previousApi = NexusLink.api();
        setLinkApi(null);

        UUID victimId = UUID.randomUUID();
        UUID damagerId = UUID.randomUUID();
        AtomicBoolean inDamagerEntityThread = new AtomicBoolean(false);
        AtomicInteger damagerScheduledRuns = new AtomicInteger();
        AtomicBoolean damagerGliding = new AtomicBoolean(true);
        AtomicBoolean offRegionMutation = new AtomicBoolean(false);
        AtomicInteger damagerActionBars = new AtomicInteger();

        EntityScheduler damagerScheduler = (EntityScheduler) Proxy.newProxyInstance(
                EntityScheduler.class.getClassLoader(),
                new Class<?>[]{EntityScheduler.class},
                (proxy, method, args) -> {
                    if ("run".equals(method.getName()) && args != null && args.length >= 2) {
                        damagerScheduledRuns.incrementAndGet();
                        inDamagerEntityThread.set(true);
                        try {
                            ((Consumer<Object>) args[1]).accept(null);
                        } finally {
                            inDamagerEntityThread.set(false);
                        }
                    }
                    return null;
                }
        );

        Player victim = (Player) Proxy.newProxyInstance(
                Player.class.getClassLoader(),
                new Class<?>[]{Player.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getUniqueId" -> victimId;
                    case "isOnline" -> true;
                    case "isGliding" -> false;
                    case "sendActionBar" -> null;
                    default -> defaultValue(method.getReturnType());
                }
        );

        Player damager = (Player) Proxy.newProxyInstance(
                Player.class.getClassLoader(),
                new Class<?>[]{Player.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getUniqueId" -> damagerId;
                    case "isOnline" -> true;
                    case "getScheduler" -> damagerScheduler;
                    case "isGliding" -> {
                        if (!inDamagerEntityThread.get()) {
                            offRegionMutation.set(true);
                        }
                        yield damagerGliding.get();
                    }
                    case "setGliding" -> {
                        if (!inDamagerEntityThread.get()) {
                            offRegionMutation.set(true);
                        }
                        damagerGliding.set((Boolean) args[0]);
                        yield null;
                    }
                    case "sendActionBar" -> {
                        if (!inDamagerEntityThread.get()) {
                            offRegionMutation.set(true);
                        }
                        damagerActionBars.incrementAndGet();
                        yield null;
                    }
                    default -> defaultValue(method.getReturnType());
                }
        );

        Server server = (Server) Proxy.newProxyInstance(
                Server.class.getClassLoader(),
                new Class<?>[]{Server.class},
                (proxy, method, args) -> {
                    if ("isOwnedByCurrentRegion".equals(method.getName()) && args != null && args.length == 1) {
                        return args[0] == victim || (args[0] == damager && inDamagerEntityThread.get());
                    }
                    return defaultValue(method.getReturnType());
                }
        );

        ZellysGuard plugin = allocatePlugin(tempDir, server);
        CombatManager manager = new CombatManager();
        CombatListener listener = new CombatListener(plugin, manager);

        org.bukkit.damage.DamageSource damageSource = (org.bukkit.damage.DamageSource) Proxy.newProxyInstance(
                org.bukkit.damage.DamageSource.class.getClassLoader(),
                new Class<?>[]{org.bukkit.damage.DamageSource.class},
                (proxy, method, args) -> defaultValue(method.getReturnType())
        );
        EntityDamageByEntityEvent event = new EntityDamageByEntityEvent(
                damager, victim, EntityDamageEvent.DamageCause.ENTITY_ATTACK, damageSource, 4.0);
        listener.onDamage(event);

        assertFalse(offRegionMutation.get(), "Cross-region damager state must not be touched outside damager entity scheduler");
        assertTrue(damagerScheduledRuns.get() > 0, "Cross-region damager updates must dispatch via EntityScheduler");
        assertFalse(damagerGliding.get(), "Damager elytra must be disabled on its entity thread");
        assertEquals(1, damagerActionBars.get(), "Damager actionbar must be sent on its entity thread");
    }

    @SuppressWarnings("unchecked")
    @Test
    void modDialogBridgeRoutesClosePayloadThroughEntityScheduler(@TempDir Path tempDir) throws Exception {
        previousApi = NexusLink.api();
        setLinkApi(null);

        UUID playerId = UUID.randomUUID();
        AtomicBoolean inEntityThread = new AtomicBoolean(false);
        AtomicInteger scheduledRuns = new AtomicInteger();
        AtomicBoolean sentOffThread = new AtomicBoolean(false);
        List<String> sentTypes = new ArrayList<>();

        EntityScheduler entityScheduler = (EntityScheduler) Proxy.newProxyInstance(
                EntityScheduler.class.getClassLoader(),
                new Class<?>[]{EntityScheduler.class},
                (proxy, method, args) -> {
                    if ("run".equals(method.getName()) && args != null && args.length >= 2) {
                        scheduledRuns.incrementAndGet();
                        inEntityThread.set(true);
                        try {
                            ((Consumer<Object>) args[1]).accept(null);
                        } finally {
                            inEntityThread.set(false);
                        }
                    }
                    return null;
                }
        );

        Player player = (Player) Proxy.newProxyInstance(
                Player.class.getClassLoader(),
                new Class<?>[]{Player.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getUniqueId" -> playerId;
                    case "getName" -> "Tester";
                    case "isOnline" -> true;
                    case "getScheduler" -> entityScheduler;
                    default -> defaultValue(method.getReturnType());
                }
        );

        Server server = (Server) Proxy.newProxyInstance(
                Server.class.getClassLoader(),
                new Class<?>[]{Server.class},
                (proxy, method, args) -> {
                    if ("isOwnedByCurrentRegion".equals(method.getName())) {
                        return inEntityThread.get();
                    }
                    return defaultValue(method.getReturnType());
                }
        );

        ZellysGuard plugin = allocatePlugin(tempDir, server);
        List<String> rawPayloads = new ArrayList<>();
        ModDialogBridge bridge = new ModDialogBridge(
                plugin,
                new RecordingDialogBridge(),
                (p, type, data) -> {
                    if ("close".equals(type) && !inEntityThread.get()) {
                        sentOffThread.set(true);
                    }
                    sentTypes.add(type);
                    rawPayloads.add(data);
                }
        );
        try {
            bridge.showMultiAction(
                    player,
                    Component.text("Menu"),
                    List.of(),
                    List.of(new DialogButton("noop", Component.text("Close"), null, null))
            );
            JsonObject opened = GSON.fromJson(rawPayloads.get(0), JsonObject.class);
            String menuId = opened.get("menuId").getAsString();

            ModDialogBridge.onAction(plugin, player, GSON.toJson(Map.of(
                    "menuId", menuId,
                    "actionId", "noop"
            )));

            assertFalse(sentOffThread.get(), "Mod close payload must be sent on the player's entity thread");
            assertEquals(1, scheduledRuns.get(), "Close payload must route through EntityScheduler when off-region");
            assertTrue(sentTypes.contains("close"));
        } finally {
            ModDialogBridge.onClose(playerId);
        }
    }

    @SuppressWarnings("unchecked")
    @Test
    void autoReloadServiceChecksAdminPermissionOnPlayerEntityThread(@TempDir Path tempDir) throws Exception {
        previousApi = NexusLink.api();
        setLinkApi(null);

        Path configFile = tempDir.resolve("config.yml");
        Files.writeString(configFile, """
                config-version: 3
                language_file: "en"
                fallback_string: "Unknown"
                replace_translations: false
                use_dialogs: true
                bedrock_forms: true
                setup_notice: false
                apply_recommended_on_start: false
                admin_tiers:
                  enabled: false
                blockprot_recommendation: true
                colorblind_default: false
                nexus:
                  follow_language: true
                  integrate_command_and_menu: true
                auto_reload:
                  enabled: true
                  check_interval_seconds: 3
                  notify_admins: true
                """);
        Path langDir = tempDir.resolve("lang");
        Files.createDirectories(langDir);
        Files.writeString(langDir.resolve("lang.yml"), "languages:\n  en: true\n");

        AtomicBoolean inAdminEntityThread = new AtomicBoolean(false);
        AtomicBoolean permissionCheckedOffEntityThread = new AtomicBoolean(false);
        AtomicInteger adminMessages = new AtomicInteger();

        EntityScheduler adminScheduler = (EntityScheduler) Proxy.newProxyInstance(
                EntityScheduler.class.getClassLoader(),
                new Class<?>[]{EntityScheduler.class},
                (proxy, method, args) -> {
                    if ("run".equals(method.getName()) && args != null && args.length >= 2) {
                        inAdminEntityThread.set(true);
                        try {
                            ((Consumer<Object>) args[1]).accept(null);
                        } finally {
                            inAdminEntityThread.set(false);
                        }
                    }
                    return null;
                }
        );

        Player admin = (Player) Proxy.newProxyInstance(
                Player.class.getClassLoader(),
                new Class<?>[]{Player.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getUniqueId" -> UUID.randomUUID();
                    case "isOnline" -> true;
                    case "getScheduler" -> adminScheduler;
                    case "hasPermission" -> {
                        if (!inAdminEntityThread.get()) {
                            permissionCheckedOffEntityThread.set(true);
                        }
                        yield Permissions.ADMIN.node().equals(args[0]);
                    }
                    case "sendMessage" -> {
                        if (!inAdminEntityThread.get()) {
                            permissionCheckedOffEntityThread.set(true);
                        }
                        adminMessages.incrementAndGet();
                        yield null;
                    }
                    default -> defaultValue(method.getReturnType());
                }
        );

        PluginManager pm = (PluginManager) Proxy.newProxyInstance(
                PluginManager.class.getClassLoader(),
                new Class<?>[]{PluginManager.class},
                (proxy, method, args) -> defaultValue(method.getReturnType())
        );

        GlobalRegionScheduler globalScheduler = (GlobalRegionScheduler) Proxy.newProxyInstance(
                GlobalRegionScheduler.class.getClassLoader(),
                new Class<?>[]{GlobalRegionScheduler.class},
                (proxy, method, args) -> {
                    if ("execute".equals(method.getName()) && args != null && args.length >= 2) {
                        ((Runnable) args[1]).run();
                    }
                    return null;
                }
        );

        Server server = (Server) Proxy.newProxyInstance(
                Server.class.getClassLoader(),
                new Class<?>[]{Server.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "isGlobalTickThread" -> false;
                    case "getGlobalRegionScheduler" -> globalScheduler;
                    case "isOwnedByCurrentRegion" -> inAdminEntityThread.get();
                    case "getOnlinePlayers" -> List.of(admin);
                    case "getPluginManager" -> pm;
                    case "getLogger" -> Logger.getLogger("FoliaThreadSafetyTest");
                    default -> defaultValue(method.getReturnType());
                }
        );

        Field bukkitServer = Bukkit.class.getDeclaredField("server");
        bukkitServer.setAccessible(true);
        Server previousServer = (Server) bukkitServer.get(null);
        bukkitServer.set(null, server);
        try {
            ZellysGuard plugin = allocatePlugin(tempDir, server);
            AutoReloadService service = new AutoReloadService(plugin);

            Method snapshot = AutoReloadService.class.getDeclaredMethod("snapshotFiles");
            snapshot.setAccessible(true);
            snapshot.invoke(service);

            Files.setLastModifiedTime(configFile, FileTime.fromMillis(System.currentTimeMillis() + 5000L));

            Method checkChanges = AutoReloadService.class.getDeclaredMethod("checkChanges");
            checkChanges.setAccessible(true);
            checkChanges.invoke(service);

            assertFalse(permissionCheckedOffEntityThread.get(), "Admin permission check and notification must run on the player's entity thread");
            assertEquals(1, adminMessages.get());
        } finally {
            bukkitServer.set(null, previousServer);
        }
    }

    private static ZellysGuard allocatePlugin(Path dataDir, Server server) throws Exception {
        Field f = Unsafe.class.getDeclaredField("theUnsafe");
        f.setAccessible(true);
        Unsafe unsafe = (Unsafe) f.get(null);
        ZellysGuard plugin = (ZellysGuard) unsafe.allocateInstance(ZellysGuard.class);

        setField(JavaPlugin.class, plugin, "server", server);
        setField(JavaPlugin.class, plugin, "dataFolder", dataDir.toFile());
        setField(JavaPlugin.class, plugin, "logger", Logger.getLogger("FoliaThreadSafetyTest"));
        setField(JavaPlugin.class, plugin, "description",
                new PluginDescriptionFile("ZellysGuard", "0.1.0", "dev.zellys.guard.ZellysGuard"));

        ConfigSchema schema = new ConfigSchema();
        CoreSchema.register(schema);
        Translator translator = new Translator(dataDir.resolve("lang"), "en", "missing");
        ConfigFiles configFiles = new ConfigFiles(dataDir, schema, s -> {}, translator);
        configFiles.mergeAll();
        GuardConfig guardConfig = GuardConfig.load(configFiles);
        ModuleRegistry modules = new ModuleRegistry(s -> {}, translator);

        setField(ZellysGuard.class, plugin, "schema", schema);
        setField(ZellysGuard.class, plugin, "translator", translator);
        setField(ZellysGuard.class, plugin, "configFiles", configFiles);
        setField(ZellysGuard.class, plugin, "guardConfig", guardConfig);
        setField(ZellysGuard.class, plugin, "modules", modules);
        return plugin;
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

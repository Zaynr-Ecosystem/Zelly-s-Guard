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

package dev.zellys.guard.dialog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.claim.ClaimModule;
import dev.zellys.guard.common.translation.Translator;
import dev.zellys.guard.module.ModuleRegistry;
import dev.zellys.guard.region.Cuboid;
import dev.zellys.guard.region.Region;
import dev.zellys.guard.region.RegionFlags;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import sun.misc.Unsafe;

final class GuardMenuOrderTest {
    @TempDir
    Path tempDir;

    private ZellysGuard plugin;
    private RecordingDialogBridge bridge;

    @BeforeEach
    void setUp() throws Exception {
        plugin = allocate(ZellysGuard.class);
        Translator translator = new Translator(tempDir, "en", "missing");
        set(ZellysGuard.class, "translator", translator);
        ModuleRegistry modules = new ModuleRegistry(warning -> { }, translator);
        modules.add(allocate(ClaimModule.class), false);
        set(ZellysGuard.class, "modules", modules);
        PluginManager pm = (PluginManager) Proxy.newProxyInstance(PluginManager.class.getClassLoader(),
                new Class<?>[] {PluginManager.class}, (proxy, method, args) -> method.getReturnType() == boolean.class ? false : null);
        Server server = (Server) Proxy.newProxyInstance(Server.class.getClassLoader(), new Class<?>[] {Server.class},
                (proxy, method, args) -> "getPluginManager".equals(method.getName()) ? pm : null);
        set(JavaPlugin.class, "server", server);
        bridge = new RecordingDialogBridge();
        DialogBridgeFactory.setTestBridge(bridge);
    }

    @AfterEach
    void tearDown() {
        DialogBridgeFactory.setTestBridge(null);
    }

    private static <T> T allocate(Class<T> type) throws Exception {
        Field f = Unsafe.class.getDeclaredField("theUnsafe");
        f.setAccessible(true);
        return type.cast(((Unsafe) f.get(null)).allocateInstance(type));
    }

    private void set(Class<?> owner, String name, Object value) throws Exception {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        field.set(plugin, value);
    }

    private static Player player(UUID id, Set<String> nodes) {
        return (Player) Proxy.newProxyInstance(Player.class.getClassLoader(), new Class<?>[] {Player.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getUniqueId" -> id;
                    case "getName" -> "Viewer";
                    case "hasPermission" -> args[0] instanceof String node && nodes.contains(node);
                    case "isOnline", "isValid" -> true;
                    default -> method.getReturnType() == boolean.class ? false : null;
                });
    }

    private List<String> arrangedIds() {
        return DialogChrome.arrange(bridge.lastInvocation().actions()).stream().map(DialogButton::id).toList();
    }

    @Test
    void claimSettingsPutBulkFirstAdminLaterAndAbandonLast() {
        UUID owner = UUID.randomUUID();
        Set<UUID> owners = ConcurrentHashMap.newKeySet();
        owners.add(owner);
        World world = (World) Proxy.newProxyInstance(World.class.getClassLoader(), new Class<?>[] {World.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getName" -> "world";
                    case "getEnvironment" -> World.Environment.NORMAL;
                    default -> method.getReturnType() == boolean.class ? false : null;
                });
        Region claim = new Region(UUID.randomUUID(), "claim|Owner|0_0", 5, null, owners, new ConcurrentHashMap<>(),
                new RegionFlags(), new Cuboid(0, -64, 0, 9, 319, 9, world), 0L, 0L, null);
        Player admin = player(owner, Set.of("zguard.user", "zguard.admin", "zguard.admin.t1", "zguard.admin.t2"));
        ClaimMenuDialog.show(plugin, admin, claim, DialogOrigin.NONE);
        assertEquals(List.of("section_claim_menu_section_view", "show_borders", "locate", "section_claim_menu_section_people", "members",
                "add_member", "flags_page", "section_claim_menu_section_edit", "text_greeting", "text_farewell",
                "rename", "wand", "subdivide", "transfer", "adjust_blocks", "module_settings", "section_danger", "abandon"), arrangedIds());
    }

    @Test
    void userHubLinksTheAdminHubOnlyWithTheAdminPermission() {
        UserMenuDialog.show(plugin, player(UUID.randomUUID(), Set.of("zguard.user")), DialogOrigin.NONE);
        assertFalse(arrangedIds().contains("admin"));
        UserMenuDialog.show(plugin, player(UUID.randomUUID(), Set.of("zguard.user", "zguard.admin")), DialogOrigin.NONE);
        assertTrue(arrangedIds().contains("admin"));
    }

    @Test
    void combatMenuOffersModuleSettingsOnlyToAdmins() {
        CombatMenuDialog.show(plugin, player(UUID.randomUUID(), Set.of("zguard.user")), DialogOrigin.NONE);
        assertFalse(arrangedIds().contains("module_settings"));
        CombatMenuDialog.show(plugin, player(UUID.randomUUID(), Set.of("zguard.user", "zguard.admin")), DialogOrigin.NONE);
        assertTrue(arrangedIds().contains("module_settings"));
    }
}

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

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.common.translation.Translator;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import sun.misc.Unsafe;

final class MenuPermissionVisibilityTest {
    @TempDir
    Path tempDir;

    private ZellysGuard plugin;
    private RecordingDialogBridge bridge;

    @BeforeEach
    void setUp() throws Exception {
        Field f = Unsafe.class.getDeclaredField("theUnsafe");
        f.setAccessible(true);
        plugin = (ZellysGuard) ((Unsafe) f.get(null)).allocateInstance(ZellysGuard.class);
        Field translator = ZellysGuard.class.getDeclaredField("translator");
        translator.setAccessible(true);
        translator.set(plugin, new Translator(tempDir, "en", "missing"));
        PluginManager pm = (PluginManager) Proxy.newProxyInstance(PluginManager.class.getClassLoader(),
                new Class<?>[] {PluginManager.class}, (proxy, method, args) -> method.getReturnType() == boolean.class ? false : null);
        Server server = (Server) Proxy.newProxyInstance(Server.class.getClassLoader(), new Class<?>[] {Server.class},
                (proxy, method, args) -> "getPluginManager".equals(method.getName()) ? pm : null);
        Field serverField = JavaPlugin.class.getDeclaredField("server");
        serverField.setAccessible(true);
        serverField.set(plugin, server);
        bridge = new RecordingDialogBridge();
        DialogBridgeFactory.setTestBridge(bridge);
    }

    @AfterEach
    void tearDown() {
        DialogBridgeFactory.setTestBridge(null);
    }

    private static Player player(Set<String> nodes) {
        UUID id = UUID.randomUUID();
        return (Player) Proxy.newProxyInstance(Player.class.getClassLoader(), new Class<?>[] {Player.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getUniqueId" -> id;
                    case "getName" -> "Viewer";
                    case "hasPermission" -> args[0] instanceof String node && nodes.contains(node);
                    case "isOnline", "isValid" -> true;
                    default -> method.getReturnType() == boolean.class ? false : null;
                });
    }

    private List<String> ids() {
        return bridge.lastInvocation().actions().stream().map(DialogButton::id).toList();
    }

    @Test
    void userOnlyPlayerSeesNoAdminEntriesInTheUserHub() {
        UserMenuDialog.show(plugin, player(Set.of("zguard.user")), DialogOrigin.NONE);
        List<String> ids = ids();
        assertTrue(ids.contains("regions"));
        for (String admin : List.of("pranks", "settings", "config")) {
            assertFalse(ids.contains(admin), admin);
        }
    }

    @Test
    void adminWithoutTierOneSeesNoTierOneEntriesInTheAdminHub() {
        AdminMenuDialog.show(plugin, player(Set.of("zguard.user", "zguard.admin")), DialogOrigin.NONE);
        List<String> ids = ids();
        assertTrue(ids.contains("languages"));
        for (String entry : AdminMenuDialog.TIER_ONE_ENTRIES) {
            assertFalse(ids.contains(entry), entry);
        }
        bridge.clear();
        AdminMenuDialog.show(plugin, player(Set.of("zguard.user", "zguard.admin", "zguard.admin.t1")), DialogOrigin.NONE);
        assertTrue(ids().containsAll(AdminMenuDialog.TIER_ONE_ENTRIES));
    }

    @Test
    void adminScreensCarryBreadcrumbIconAndHome() {
        Player admin = player(Set.of("zguard.user", "zguard.admin", "zguard.admin.t1", "zguard.admin.t2", "zguard.admin.t3"));
        List<Runnable> screens = List.of(
                () -> AdminMenuDialog.show(plugin, admin, DialogOrigin.NONE),
                () -> LanguageMenuDialog.show(plugin, admin, DialogOrigin.ADMIN_MENU),
                () -> LoggingMenuDialog.show(plugin, admin, DialogOrigin.ADMIN_MENU),
                () -> AntiXrayMenuDialog.show(plugin, admin, DialogOrigin.ADMIN_MENU),
                () -> BlacklistMenuDialog.show(plugin, admin, DialogOrigin.ADMIN_MENU));
        for (Runnable screen : screens) {
            bridge.clear();
            screen.run();
            RecordingDialogBridge.Invocation inv = bridge.lastInvocation();
            assertTrue(inv.entryBody().size() >= 2, inv.title().toString());
            String crumb = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText()
                    .serialize(inv.entryBody().get(0).text());
            assertTrue(crumb.contains(" > "), crumb);
            assertTrue(inv.entryBody().get(1).icon() != null, crumb);
        }
    }

    @Test
    void logPurgeAsksForTheAgeThenForConfirmation() {
        Player owner = player(Set.of("zguard.user", "zguard.admin", "zguard.admin.t1", "zguard.admin.t2", "zguard.admin.t3"));
        LoggingMenuDialog.showPurgeInput(plugin, owner, DialogOrigin.ADMIN_MENU);
        assertTrue("value_input".equals(bridge.lastInvocation().type()));
        bridge.submitValue("30d");
        List<String> ids = ids();
        assertTrue(ids.contains("confirm_yes") && ids.contains("confirm_no"), ids.toString());
        bridge.clear();
        LoggingMenuDialog.showPurgeInput(plugin, player(Set.of("zguard.user", "zguard.admin", "zguard.admin.t1")), DialogOrigin.ADMIN_MENU);
        assertTrue(bridge.invocations().isEmpty());
    }

    @Test
    void destructiveClaimActionsAskForConfirmationFirst() {
        List<String> ran = new java.util.ArrayList<>();
        Player viewer = player(Set.of("zguard.user"));
        ClaimMenuDialog.confirm(plugin, viewer, "Abandon?", p -> ran.add("yes"), p -> ran.add("no"));
        RecordingDialogBridge.Invocation inv = bridge.lastInvocation();
        assertTrue(ran.isEmpty());
        List<String> ids = inv.actions().stream().map(DialogButton::id).toList();
        assertTrue(ids.contains("confirm_yes") && ids.contains("confirm_no"), ids.toString());
        inv.actions().stream().filter(b -> b.id().equals("confirm_yes")).findFirst().orElseThrow().onClick().handle(viewer);
        assertTrue(ran.equals(List.of("yes")));
    }
}

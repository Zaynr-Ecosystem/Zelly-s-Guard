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
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.zellys.guard.command.GuardCommand;
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.common.translation.Translator;
import dev.zellys.guard.dialog.ConfigEditorDialog;
import dev.zellys.guard.dialog.DialogBridgeFactory;
import dev.zellys.guard.dialog.DialogButton;
import dev.zellys.guard.dialog.DialogOrigin;
import dev.zellys.guard.dialog.RecordingDialogBridge;
import dev.zellys.guard.link.NexusLink;
import dev.zellys.guard.menu.MenuOpener;
import dev.zellys.nexus.api.NexusApi;
import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Logger;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import sun.misc.Unsafe;

class B17AuthSelfContainedTest {

    @AfterEach
    void tearDown() {
        NexusLink.setApiForTest(null);
        DialogBridgeFactory.setTestBridge(null);
    }

    private static ZellysGuard createPlugin(Path tempDir, Translator translator) throws Exception {
        Field f = Unsafe.class.getDeclaredField("theUnsafe");
        f.setAccessible(true);
        Unsafe unsafe = (Unsafe) f.get(null);
        ZellysGuard plugin = (ZellysGuard) unsafe.allocateInstance(ZellysGuard.class);
        Field tf = ZellysGuard.class.getDeclaredField("translator");
        tf.setAccessible(true);
        tf.set(plugin, translator);
        Field df = org.bukkit.plugin.java.JavaPlugin.class.getDeclaredField("dataFolder");
        df.setAccessible(true);
        df.set(plugin, tempDir.toFile());
        Field lf = org.bukkit.plugin.java.JavaPlugin.class.getDeclaredField("logger");
        lf.setAccessible(true);
        lf.set(plugin, Logger.getLogger("B17Test"));
        return plugin;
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
    void guardCommandMenuOpenerAndConfigEditorRespectAuthState(@TempDir Path tempDir) throws Exception {
        Translator translatorEn = new Translator(tempDir.resolve("lang_en"), "en", "?");
        Translator translatorEs = new Translator(tempDir.resolve("lang_es"), "es", "?");
        ZellysGuard plugin = createPlugin(tempDir, translatorEn);

        RecordingDialogBridge bridge = new RecordingDialogBridge();
        DialogBridgeFactory.setTestBridge(bridge);

        AtomicBoolean authenticated = new AtomicBoolean(false);
        NexusApi nexusApi = (NexusApi) Proxy.newProxyInstance(
                NexusApi.class.getClassLoader(),
                new Class<?>[]{NexusApi.class},
                (p, m, a) -> switch (m.getName()) {
                    case "isAuthenticated" -> authenticated.get();
                    case "isAuthWorld" -> "nexus_auth".equals(a[0]);
                    default -> defaultReturn(m.getReturnType());
                });
        NexusLink.setApiForTest(nexusApi);

        World normalWorld = (World) Proxy.newProxyInstance(
                World.class.getClassLoader(),
                new Class<?>[]{World.class},
                (p, m, a) -> "getName".equals(m.getName()) ? "world" : defaultReturn(m.getReturnType()));

        UUID playerId = UUID.randomUUID();
        List<String> messages = new ArrayList<>();
        Player player = (Player) Proxy.newProxyInstance(
                Player.class.getClassLoader(),
                new Class<?>[]{Player.class},
                (p, m, a) -> switch (m.getName()) {
                    case "getUniqueId" -> playerId;
                    case "getWorld" -> normalWorld;
                    case "hasPermission", "isOp", "isOnline", "isValid" -> true;
                    case "sendMessage" -> {
                        if (a != null && a.length > 0) {
                            if (a[0] instanceof Component c) {
                                messages.add(PlainTextComponentSerializer.plainText().serialize(c));
                            } else if (a[0] instanceof String s) {
                                messages.add(s);
                            }
                        }
                        yield null;
                    }
                    default -> defaultReturn(m.getReturnType());
                });

        GuardCommand guardCmd = new GuardCommand(plugin);

        // 1. Unauthenticated player: GuardCommand.onCommand blocked + CMD_AUTH_REQUIRED sent
        guardCmd.onCommand(player, new String[0]);
        assertEquals(0, bridge.invocations().size());
        assertEquals(translatorEn.get(TranslationKey.CMD_AUTH_REQUIRED), messages.get(messages.size() - 1));

        // 2. Unauthenticated player: MenuOpener.open* blocked + CMD_AUTH_REQUIRED sent
        messages.clear();
        MenuOpener.openUserMenu(plugin, player);
        MenuOpener.openAdminMenu(plugin, player);
        MenuOpener.openStonesMenu(plugin, player, DialogOrigin.NONE);
        MenuOpener.openGravesMenu(plugin, player, DialogOrigin.NONE);
        MenuOpener.openCombatMenu(plugin, player, DialogOrigin.NONE);
        MenuOpener.openLoggingMenu(plugin, player, DialogOrigin.NONE);
        MenuOpener.openAntiXrayMenu(plugin, player, DialogOrigin.NONE);
        MenuOpener.openBlacklistMenu(plugin, player, DialogOrigin.NONE);
        MenuOpener.openIntegrationsMenu(plugin, player, DialogOrigin.NONE);
        assertEquals(0, bridge.invocations().size(), "No dialog should open for unauthenticated player");
        assertEquals(9, messages.size());
        assertEquals(translatorEn.get(TranslationKey.CMD_AUTH_REQUIRED), messages.get(0));

        // 3. Unauthenticated player: ConfigEditorDialog.show and showModule blocked (verified in ES)
        Field tf = ZellysGuard.class.getDeclaredField("translator");
        tf.setAccessible(true);
        tf.set(plugin, translatorEs);
        messages.clear();
        ConfigEditorDialog.show(plugin, player);
        ConfigEditorDialog.showModule(plugin, player, "core", DialogOrigin.NONE);
        assertEquals(0, bridge.invocations().size());
        assertEquals(2, messages.size());
        assertEquals(translatorEs.get(TranslationKey.CMD_AUTH_REQUIRED), messages.get(0));

        // 4. Authenticated player: GuardCommand, MenuOpener, and ConfigEditorDialog succeed
        authenticated.set(true);
        tf.set(plugin, translatorEn);
        messages.clear();

        guardCmd.onCommand(player, new String[]{"lang", "menu"});
        assertEquals(1, bridge.invocations().size(), "Authenticated admin should open language menu via /zg lang menu");

        MenuOpener.openLoggingMenu(plugin, player, DialogOrigin.NONE);
        assertEquals(2, bridge.invocations().size(), "Authenticated admin should open logging menu via MenuOpener");

        File coreCfg = new File(tempDir.toFile(), "config.yml");
        java.nio.file.Files.writeString(coreCfg.toPath(), "replace_translations: true\n");
        ConfigEditorDialog.showModule(plugin, player, "core", DialogOrigin.NONE);
        assertEquals(3, bridge.invocations().size(), "Authenticated admin should open ConfigEditorDialog module");

        // 5. Callback re-verifies auth if session expires before click
        List<DialogButton> buttons = bridge.lastInvocation().actions();
        assertFalse(buttons.isEmpty());
        authenticated.set(false);
        messages.clear();
        buttons.stream().filter(b -> !b.id().startsWith("section_")).findFirst().orElseThrow().onClick().handle(player);
        assertEquals(3, bridge.invocations().size(), "Callback must abort when player is no longer authenticated");
        assertEquals(translatorEn.get(TranslationKey.CMD_AUTH_REQUIRED), messages.get(messages.size() - 1));
    }
}

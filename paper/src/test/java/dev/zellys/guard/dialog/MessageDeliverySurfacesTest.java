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
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.zellys.guard.Permissions;
import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.command.MessagesCommand;
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.common.translation.Translator;
import dev.zellys.guard.text.Delivery;
import dev.zellys.guard.text.DeliverySettings;
import dev.zellys.guard.text.Messages;
import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.logging.Logger;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import sun.misc.Unsafe;

class MessageDeliverySurfacesTest {
    @TempDir
    Path folder;

    private final RecordingDialogBridge bridge = new RecordingDialogBridge();
    private final List<String> channels = new ArrayList<>();
    private ZellysGuard plugin;
    private Translator translator;

    @BeforeEach
    void setUp() throws Exception {
        Field unsafe = Unsafe.class.getDeclaredField("theUnsafe");
        unsafe.setAccessible(true);
        plugin = (ZellysGuard) ((Unsafe) unsafe.get(null)).allocateInstance(ZellysGuard.class);
        translator = new Translator(folder, "en", "missing");
        set(ZellysGuard.class, "translator", translator);
        set(JavaPlugin.class, "dataFolder", folder.toFile());
        set(JavaPlugin.class, "logger", Logger.getLogger("delivery"));
        DialogBridgeFactory.setTestBridge(bridge);
        DeliverySettings.apply(null);
    }

    @AfterEach
    void tearDown() {
        DialogBridgeFactory.setTestBridge(null);
        DeliverySettings.apply(null);
    }

    @Test
    void messagesFollowTheirKindThenTheirOverrideAndRepeatsAreDropped() {
        Player player = player(true);

        Messages.send(player, translator, TranslationKey.REGION_DENIED);
        Messages.send(player, translator, TranslationKey.REGION_DENIED);
        Messages.send(player, translator, TranslationKey.CLAIM_OVERLAP);
        command(player, "delivery", "region.denied", "title");
        channels.clear();
        Messages.send(player(true), translator, TranslationKey.REGION_DENIED);

        assertEquals(List.of("showTitle"), channels);
    }

    @Test
    void shortNoticesUseTheActionBarOnceAndErrorsUseChat() {
        Player player = player(true);

        Messages.send(player, translator, TranslationKey.REGION_DENIED);
        Messages.send(player, translator, TranslationKey.REGION_DENIED);
        Messages.send(player, translator, TranslationKey.CLAIM_OVERLAP);

        assertEquals(List.of("sendActionBar", "sendMessage"), channels);
    }

    @Test
    void commandSetsKindsAndNeedsConfirmationToReset() {
        Player admin = player(true);

        command(admin, "delivery", "denied", "chat");
        command(admin, "delivery", "region.denied", "none");
        command(admin, "delivery", "reset");
        assertEquals("chat", config().getString("messages.delivery.kinds.denied"));
        assertEquals("none", config().getString("messages.delivery.overrides.region.denied"));

        command(admin, "delivery", "reset", "-y");
        command(admin, "delivery", "throttle", "20");
        command(admin, "delivery", "title", "stay", "60");

        assertEquals(null, config().getString("messages.delivery.overrides.region.denied"));
        assertEquals(20, config().getInt("messages.delivery.throttle_ms"));
        assertEquals(60, config().getInt("messages.delivery.title_times.stay"));
    }

    @Test
    void commandAndMenuRefusePlayersWithoutTheAdminPermission() {
        Player visitor = player(false);

        command(visitor, "delivery", "denied", "chat");
        MessageDeliveryDialog.show(plugin, visitor, DialogOrigin.NONE);

        assertEquals(null, config().getString("messages.delivery.kinds.denied"));
        assertTrue(bridge.invocations().isEmpty());
    }

    @Test
    void menuPutsBulkActionsFirstAndAKindButtonCyclesItsChannel() {
        Player admin = player(true);

        command(admin, "delivery");
        List<DialogButton> actions = bridge.lastInvocation().actions();
        assertEquals("delivery_all_chat", actions.get(0).id());
        actions.stream().filter(b -> b.id().equals("delivery_kind_denied")).findFirst().orElseThrow().onClick().handle(admin);

        assertEquals(Delivery.Channel.TITLE, DeliverySettings.channel(Delivery.Kind.DENIED));
        assertEquals("title", config().getString("messages.delivery.kinds.denied"));
    }

    private void command(Player player, String... args) {
        new MessagesCommand(plugin).run(player, args);
    }

    private YamlConfiguration config() {
        return YamlConfiguration.loadConfiguration(new File(folder.toFile(), "config.yml"));
    }

    private Player player(boolean admin) {
        UUID id = UUID.randomUUID();
        return (Player) Proxy.newProxyInstance(Player.class.getClassLoader(), new Class<?>[] {Player.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getUniqueId" -> id;
                    case "getName" -> "Viewer";
                    case "hasPermission" -> admin && Permissions.ADMIN.node().equals(args[0]);
                    case "sendMessage", "sendActionBar", "showTitle" -> {
                        channels.add(method.getName());
                        yield null;
                    }
                    default -> method.getReturnType() == boolean.class ? false : null;
                });
    }

    private void set(Class<?> type, String name, Object value) throws Exception {
        Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        field.set(plugin, value);
    }
}

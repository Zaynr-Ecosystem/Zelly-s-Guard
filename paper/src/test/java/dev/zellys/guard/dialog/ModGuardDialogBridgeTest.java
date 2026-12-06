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

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.dialog.impl.ModDialogBridge;
import dev.zellys.guard.link.NexusLink;
import dev.zellys.nexus.api.NexusApi;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Logger;
import net.kyori.adventure.text.Component;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.bukkit.plugin.PluginDescriptionFile;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import sun.misc.Unsafe;

final class ModGuardDialogBridgeTest {
    private static final Gson GSON = new Gson();

    private ZellysGuard plugin;
    private UUID playerId;
    private Player player;
    private List<SentPayload> sent;
    private RecordingDialogBridge delegate;
    private ModDialogBridge bridge;
    private NexusApi previousApi;

    @BeforeEach
    void setUp() throws Exception {
        previousApi = NexusLink.api();
        setLinkApi(null);

        Server server = (Server) Proxy.newProxyInstance(
            Server.class.getClassLoader(),
            new Class<?>[]{Server.class},
            (p, m, args) -> switch (m.getName()) {
                case "isOwnedByCurrentRegion", "isGlobalTickThread", "isPrimaryThread" -> true;
                case "getLogger" -> Logger.getLogger("ModGuardDialogBridgeTest");
                case "getName" -> "TestServer";
                case "getVersion" -> "1.0.0";
                default -> defaultValue(m.getReturnType());
            });

        Field f = Unsafe.class.getDeclaredField("theUnsafe");
        f.setAccessible(true);
        Unsafe unsafe = (Unsafe) f.get(null);
        plugin = (ZellysGuard) unsafe.allocateInstance(ZellysGuard.class);

        Field serverField = JavaPlugin.class.getDeclaredField("server");
        serverField.setAccessible(true);
        serverField.set(plugin, server);

        PluginDescriptionFile description = new PluginDescriptionFile(
            "ZellysGuard", "0.1.0", "dev.zellys.guard.ZellysGuard");
        Field descField = JavaPlugin.class.getDeclaredField("description");
        descField.setAccessible(true);
        descField.set(plugin, description);

        playerId = UUID.randomUUID();
        player = (Player) Proxy.newProxyInstance(
            Player.class.getClassLoader(),
            new Class<?>[]{Player.class},
            (p, m, args) -> switch (m.getName()) {
                case "getUniqueId" -> playerId;
                case "getName" -> "Tester";
                case "isOnline" -> true;
                default -> defaultValue(m.getReturnType());
            });

        sent = new ArrayList<>();
        delegate = new RecordingDialogBridge();
        bridge = new ModDialogBridge(plugin, delegate, (p, type, data) -> sent.add(new SentPayload(type, data)));
        ModDialogBridge.onClose(playerId);
    }

    @AfterEach
    void tearDown() throws Exception {
        ModDialogBridge.onClose(playerId);
        delegate.clear();
        setLinkApi(previousApi);
    }

    @Test
    void sendsGdPrefixedModelHandlesUpdateAndSubmitInput() {
        AtomicReference<String> submitted = new AtomicReference<>();
        DialogTextField field = DialogTextField.of("flag", Component.text("Flag Name"), "pvp", "Apply");

        bridge.showValueInput(player, Component.text("Region Flag"), List.of(), field, submitted::set, null);

        assertEquals(1, sent.size());
        assertEquals("open", sent.get(0).type());
        JsonObject first = GSON.fromJson(sent.get(0).data(), JsonObject.class);
        String menuId = first.get("menuId").getAsString();
        assertTrue(menuId.startsWith("gd-"));
        assertEquals("flag", first.getAsJsonObject("properties").get("inputKey").getAsString());

        bridge.showMultiAction(player, Component.text("Updated"), List.of(), List.of(
            new DialogButton("claims", Component.text("Claims"), null, p -> {})
        ));
        assertEquals(2, sent.size());
        assertEquals("update", sent.get(1).type());
        assertEquals(menuId, GSON.fromJson(sent.get(1).data(), JsonObject.class).get("menuId").getAsString());

        bridge.showValueInput(player, Component.text("Region Flag"), List.of(), field, submitted::set, null);
        ModDialogBridge.onAction(plugin, player, GSON.toJson(Map.of(
            "menuId", menuId,
            "actionId", "submit_input",
            "slot", -1,
            "clickType", "SUBMIT",
            "values", Map.of("value", "entry")
        )));
        assertEquals("entry", submitted.get());
    }

    @Test
    void formIsSentAsFieldsAndSubmitFormReturnsCheckedValues() {
        AtomicReference<DialogFormValues> got = new AtomicReference<>();
        List<DialogFormField> fields = List.of(
            new DialogFormField.Text("name", Component.text("Name"), "a", 5),
            new DialogFormField.Toggle("on", Component.text("On"), false),
            new DialogFormField.Slider("n", Component.text("N"), 1f, 10f, 1f, 3f),
            new DialogFormField.Dropdown("mode", Component.text("Mode"),
                List.of(new DialogFormField.Option("x", Component.text("X")), new DialogFormField.Option("y", Component.text("Y"))), "x"));

        bridge.showForm(player, Component.text("Form"), List.of(), fields, Component.text("Save"), got::set, null);

        assertEquals(1, sent.size());
        JsonObject model = GSON.fromJson(sent.get(0).data(), JsonObject.class);
        JsonObject props = model.getAsJsonObject("properties");
        assertEquals("Save", props.get("inputConfirmLabel").getAsString());
        com.google.gson.JsonArray array = GSON.fromJson(props.get("fields").getAsString(), com.google.gson.JsonArray.class);
        assertEquals(4, array.size());
        assertEquals("text", array.get(0).getAsJsonObject().get("type").getAsString());
        assertEquals("dropdown", array.get(3).getAsJsonObject().get("type").getAsString());
        assertEquals(2, array.get(3).getAsJsonObject().getAsJsonArray("options").size());

        ModDialogBridge.onAction(plugin, player, GSON.toJson(Map.of(
            "menuId", model.get("menuId").getAsString(),
            "actionId", "submit_form",
            "values", Map.of("name", "toolongvalue", "on", "true", "n", "99", "mode", "zzz")
        )));
        DialogFormValues values = got.get();
        assertEquals("toolo", values.text("name"));
        assertTrue(values.toggle("on"));
        assertEquals(10f, values.number("n"));
        assertEquals("x", values.choice("mode"));
    }

    @Test
    void selectFormSendsOptionsAndReturnsTheChosenValues() {
        AtomicReference<Map<String, String>> chosen = new AtomicReference<>();
        DialogSelect member = new DialogSelect("member", Component.text("Member"), List.of(
            new DialogSelect.Option("u1", Component.text("Notch")), new DialogSelect.Option("u2", Component.text("Jeb"))), "u1");
        DialogSelect level = new DialogSelect("level", Component.text("Level"), List.of(
            new DialogSelect.Option("ACCESS", Component.text("Access")), new DialogSelect.Option("BUILD", Component.text("Build"))), "BUILD");
        bridge.showSelectForm(player, Component.text("Members"), List.of(), List.of(member, level), List.of(
            new DialogFormAction("apply_level", Component.text("Set level"), null, (p, values) -> chosen.set(values))), null);
        JsonObject model = GSON.fromJson(sent.get(sent.size() - 1).data(), JsonObject.class);
        JsonObject properties = model.getAsJsonObject("properties");
        assertEquals("member,level", properties.get("selectKeys").getAsString());
        assertTrue(properties.get("select.member.options").getAsString().contains("Jeb"));
        ModDialogBridge.onAction(plugin, player, GSON.toJson(Map.of(
            "menuId", model.get("menuId").getAsString(),
            "actionId", "a0",
            "slot", 0,
            "clickType", "LEFT",
            "values", Map.of("member", "u2", "level", "not-a-level")
        )));
        assertEquals(Map.of("member", "u2", "level", "BUILD"), chosen.get());
    }

    @Test
    void delegatesToJavaBridgeWhenPlayerDoesNotPreferTheMod() throws Exception {
        NexusApi vanillaApi = (NexusApi) Proxy.newProxyInstance(
            NexusApi.class.getClassLoader(),
            new Class<?>[]{NexusApi.class},
            (p, m, args) -> "prefersModMenus".equals(m.getName()) ? false : defaultValue(m.getReturnType()));
        setLinkApi(vanillaApi);

        DialogTextField field = DialogTextField.of("search", Component.text("Search"), "");
        bridge.showValueInput(player, Component.text("Guard Input"), List.of(), field, v -> {}, null);

        assertTrue(sent.isEmpty());
        assertEquals(1, delegate.invocations().size());
        assertEquals("value_input", delegate.invocations().get(0).type());
    }

    private static void setLinkApi(NexusApi api) throws Exception {
        Method setter = NexusLink.class.getDeclaredMethod("setApiForTest", NexusApi.class);
        setter.setAccessible(true);
        setter.invoke(null, api);
    }

    private static Object defaultValue(Class<?> type) {
        if (type == boolean.class) {
            return false;
        }
        if (type == int.class) {
            return 0;
        }
        if (type == long.class) {
            return 0L;
        }
        if (type == double.class) {
            return 0.0d;
        }
        if (type == float.class) {
            return 0.0f;
        }
        return null;
    }

    private record SentPayload(String type, String data) {
    }
}

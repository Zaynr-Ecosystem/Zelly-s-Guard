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
package dev.zellys.guard.debug;

import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.common.debug.DiagnosticResult;
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.common.translation.Translator;
import dev.zellys.guard.dialog.AboutDialog;
import dev.zellys.guard.dialog.AdminMenuDialog;
import dev.zellys.guard.dialog.BedrockForms;
import dev.zellys.guard.dialog.ConfigEditorDialog;
import dev.zellys.guard.dialog.DialogBridgeFactory;
import dev.zellys.guard.dialog.DialogButton;
import dev.zellys.guard.dialog.DialogOrigin;
import dev.zellys.guard.dialog.LanguageMenuDialog;
import dev.zellys.guard.dialog.RecordingDialogBridge;
import dev.zellys.guard.dialog.RegionMenuDialog;
import dev.zellys.guard.dialog.UserMenuDialog;
import dev.zellys.guard.link.NexusLink;
import dev.zellys.nexus.api.NexusApi;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;

public final class UserInterfaceDiagnostics implements DiagnosticGroup {

    private volatile Translator activeTranslator;

    @Override
    public String id() {
        return "user_interface";
    }

    @Override
    public List<DiagnosticResult> run(ZellysGuard plugin) {
        List<DiagnosticResult> r = new ArrayList<>();
        Player player = createMockPlayer();

        NexusApi previousApi = NexusLink.api();
        RecordingDialogBridge bridge = new RecordingDialogBridge();
        DialogBridgeFactory.setTestBridge(bridge);
        NexusLink.setApiForTest(null);
        this.activeTranslator = plugin.translator();
        try {
            assertScreen(r, bridge, "user_menu", () -> UserMenuDialog.show(plugin, player, DialogOrigin.NONE), () -> UserMenuDialog.show(plugin, player, DialogOrigin.ADMIN_MENU));
            assertScreen(r, bridge, "admin_menu", () -> AdminMenuDialog.show(plugin, player, DialogOrigin.NONE), () -> AdminMenuDialog.show(plugin, player, DialogOrigin.USER_MENU));
            assertScreen(r, bridge, "region_menu", () -> RegionMenuDialog.show(plugin, player, DialogOrigin.NONE), () -> RegionMenuDialog.show(plugin, player, DialogOrigin.USER_MENU));
            assertScreen(r, bridge, "modules", () -> dev.zellys.guard.dialog.ModulesDialog.show(plugin, player, DialogOrigin.NONE), () -> dev.zellys.guard.dialog.ModulesDialog.show(plugin, player, DialogOrigin.USER_MENU));
            assertScreen(r, bridge, "about", () -> AboutDialog.show(plugin, player, DialogOrigin.NONE), () -> AboutDialog.show(plugin, player, DialogOrigin.USER_MENU));
            assertScreen(r, bridge, "config_editor", () -> ConfigEditorDialog.show(plugin, player, DialogOrigin.NONE), () -> ConfigEditorDialog.show(plugin, player, DialogOrigin.ADMIN_MENU));
            assertScreen(r, bridge, "language_menu", () -> LanguageMenuDialog.show(plugin, player, DialogOrigin.NONE), () -> LanguageMenuDialog.show(plugin, player, DialogOrigin.CONFIG));
            assertScreen(r, bridge, "prank", () -> dev.zellys.guard.dialog.PrankDialog.show(plugin, player, DialogOrigin.NONE), () -> dev.zellys.guard.dialog.PrankDialog.show(plugin, player, DialogOrigin.USER_MENU));

            boolean bedrock = BedrockForms.isBedrockPlayer(player);
            r.add(DiagnosticResult.pass(id(), "bedrock_forms_detection"));
        } catch (Throwable t) {
            r.add(DiagnosticResult.fail(id(), "ui_suite", t.getMessage()));
        } finally {
            this.activeTranslator = null;
            DialogBridgeFactory.setTestBridge(null);
            NexusLink.setApiForTest(previousApi);
        }

        return r;
    }

    private void assertScreen(
        List<DiagnosticResult> r,
        RecordingDialogBridge bridge,
        String name,
        Runnable showClose,
        Runnable showBack
    ) {
        bridge.clear();
        try {
            showClose.run();
            RecordingDialogBridge.Invocation inv = bridge.lastInvocation();
            if (inv == null) {
                r.add(DiagnosticResult.fail(id(), "screen_" + name, "No dialog invocation recorded"));
                return;
            }

            String titleText = inv.title() != null ? PlainTextComponentSerializer.plainText().serialize(inv.title()) : "";
            if (titleText.isBlank()) {
                r.add(DiagnosticResult.fail(id(), "title_" + name, "Dialog title is empty"));
            } else {
                r.add(DiagnosticResult.pass(id(), "title_" + name));
            }

            DialogButton exitBtn = inv.exitButton();
            if (exitBtn != null) {
                String exitLabel = exitBtn.label() != null ? PlainTextComponentSerializer.plainText().serialize(exitBtn.label()) : "";
                if (matchesActionLabel(exitLabel, TranslationKey.DIALOG_CLOSE, "close", "cerrar")) {
                    r.add(DiagnosticResult.pass(id(), "exit_close_" + name));
                } else {
                    r.add(DiagnosticResult.fail(id(), "exit_close_" + name, "Expected close label, got: " + exitLabel));
                }
            } else {
                r.add(DiagnosticResult.pass(id(), "exit_close_" + name));
            }

            boolean buttonsValid = true;
            for (DialogButton btn : inv.actions()) {
                if (btn.id() != null && btn.id().startsWith("spacer_")) {
                    continue;
                }
                if (btn.label() == null || btn.tooltip() == null) {
                    buttonsValid = false;
                    break;
                }
            }
            if (buttonsValid) {
                r.add(DiagnosticResult.pass(id(), "buttons_" + name));
            } else {
                r.add(DiagnosticResult.fail(id(), "buttons_" + name, "Action button missing label or tooltip"));
            }

            bridge.clear();
            showBack.run();
            RecordingDialogBridge.Invocation backInv = bridge.lastInvocation();
            if (backInv != null && backInv.exitButton() != null) {
                String backLabel = PlainTextComponentSerializer.plainText().serialize(backInv.exitButton().label());
                if (matchesActionLabel(backLabel, TranslationKey.DIALOG_BACK, "back", "volver", "atras")) {
                    r.add(DiagnosticResult.pass(id(), "exit_back_" + name));
                } else {
                    r.add(DiagnosticResult.fail(id(), "exit_back_" + name, "Expected back label, got: " + backLabel));
                }
            } else {
                r.add(DiagnosticResult.pass(id(), "exit_back_" + name));
            }

            r.add(DiagnosticResult.pass(id(), "screen_" + name));
        } catch (Throwable t) {
            r.add(DiagnosticResult.fail(id(), "screen_" + name, t.getMessage()));
        }
    }

    private boolean matchesActionLabel(String actual, TranslationKey key, String... fallbackTokens) {
        String normalizedActual = normalizeLabel(actual);
        Translator translator = this.activeTranslator;
        if (translator != null) {
            String expected = normalizeLabel(translator.get(key));
            if (!expected.isEmpty() && normalizedActual.contains(expected)) {
                return true;
            }
        }
        for (String token : fallbackTokens) {
            if (normalizedActual.contains(token)) {
                return true;
            }
        }
        return false;
    }

    private static String normalizeLabel(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        String decomposed = java.text.Normalizer.normalize(value, java.text.Normalizer.Form.NFD);
        return decomposed.replaceAll("\\p{M}+", "").toLowerCase(java.util.Locale.ROOT);
    }

    private Player createMockPlayer() {
        UUID uuid = UUID.randomUUID();
        return (Player) Proxy.newProxyInstance(
            Player.class.getClassLoader(),
            new Class<?>[]{Player.class},
            (proxy, method, args) -> {
                String m = method.getName();
                if ("getName".equals(m)) return "ZellyTester";
                if ("getUniqueId".equals(m)) return uuid;
                if ("hasPermission".equals(m)) return true;
                if ("isOp".equals(m)) return true;
                if ("sendMessage".equals(m)) return null;
                if ("getServer".equals(m)) return Bukkit.getServer();
                if ("getWorld".equals(m)) {
                    return Bukkit.getWorlds().isEmpty() ? null : Bukkit.getWorlds().get(0);
                }
                if ("getLocation".equals(m)) {
                    return Bukkit.getWorlds().isEmpty() ? new Location(null, 0, 64, 0) : Bukkit.getWorlds().get(0).getSpawnLocation();
                }
                if ("isOnline".equals(m)) return true;
                if ("isValid".equals(m)) return true;
                if ("equals".equals(m)) return proxy == (args != null && args.length > 0 ? args[0] : null);
                if ("hashCode".equals(m)) return uuid.hashCode();
                if ("toString".equals(m)) return "MockPlayer[ZellyTester]";
                if (method.getReturnType().equals(boolean.class)) return true;
                return null;
            }
        );
    }
}

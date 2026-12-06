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

import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.text.ConsoleLines;
import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.dialog.impl.ModDialogBridge;
import dev.zellys.guard.dialog.impl.PaperDialogBridge;
import dev.zellys.guard.link.NexusLink;
import dev.zellys.guard.platform.BedrockPlatform;
import dev.zellys.guard.platform.BedrockPlatforms;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class DialogBridgeFactory {
    private static final String PAPER_PROBE = "io.papermc.paper.dialog.Dialog";
    private static boolean paperWarningLogged = false;
    private static final String CUMULUS_PROBE = "org.geysermc.cumulus.form.SimpleForm";
    private static final String BEDROCK_BRIDGE = "dev.zellys.guard.dialog.impl.CumulusDialogBridge";
    private static final String FORM_SENDER = "dev.zellys.guard.platform.BedrockFormSender";

    private static @Nullable DialogBridge testBridge;
    private static @Nullable DialogBridge javaBridge;
    private static @Nullable BedrockPlatform platform;
    private static @Nullable DialogBridge bedrockBridge;

    private DialogBridgeFactory() {
    }

    public static void setTestBridge(@Nullable DialogBridge test) {
        testBridge = test;
    }

    public static @Nullable DialogBridge getBridge(@NotNull ZellysGuard plugin, @NotNull Player player) {
        dev.zellys.guard.link.MenuOriginLink.touch(player);
        DialogNavigation.externalOrigin(dev.zellys.guard.link.MenuOriginLink.hasOrigin(player));
        if (testBridge != null) {
            return testBridge;
        }
        if (plugin.guardConfig() == null || !plugin.guardConfig().dialogs()) {
            return null;
        }
        DialogBridge java = javaBridge(plugin);
        if (NexusLink.prefersModMenus(player)) {
            return new ModDialogBridge(plugin, java);
        }
        BedrockPlatform bedrock = platform(plugin);
        DialogBridge forms = bedrockBridge(plugin, java, bedrock);
        return select(player, java, bedrock, forms, plugin.guardConfig().bedrockForms());
    }

    public static boolean probeBedrockBridge(@NotNull ZellysGuard plugin) {
        BedrockPlatform bedrock = platform(plugin);
        if (!bedrock.available()) {
            return false;
        }
        DialogBridge java = javaBridge(plugin);
        if (java == null) {
            return false;
        }
        DialogBridge forms = bedrockBridge(plugin, java, bedrock);
        if (forms != null) {
            plugin.getLogger().info("[Bedrock] Resolved Cumulus dialog bridge (" + forms.getClass().getSimpleName() + ").");
            return true;
        }
        plugin.getLogger().warning("[Bedrock] Floodgate is active but Cumulus dialog bridge could not be resolved.");
        return false;
    }

    public static boolean isPaperDialogAvailable() {
        try {
            Class.forName(PAPER_PROBE);
            return true;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException failure) {
            dev.zellys.guard.link.ApiDrift.record("DialogBridgeFactory.isPaperDialogAvailable", failure);
            return false;
        }
    }

    static @Nullable DialogBridge select(
        @NotNull Player player,
        @Nullable DialogBridge javaBridge,
        @Nullable BedrockPlatform platform,
        @Nullable DialogBridge bedrockBridge,
        boolean bedrockForms
    ) {
        if (bedrockForms && platform != null && platform.available() && bedrockBridge != null && platform.isBedrock(player)) {
            return bedrockBridge;
        }
        if (!dev.zellys.guard.link.ViaVersionLink.supportsDialogs(player)) {
            return null;
        }
        return javaBridge;
    }

    private static @Nullable DialogBridge javaBridge(@NotNull ZellysGuard plugin) {
        if (!isPaperDialogAvailable()) {
            if (!paperWarningLogged) {
                plugin.getLogger().warning(ConsoleLines.of(plugin, TranslationKey.CONSOLE_DIALOG_API_MISSING));
                paperWarningLogged = true;
            }
            return null;
        }
        DialogBridge current = javaBridge;
        if (current == null) {
            current = new PaperDialogBridge(plugin);
            javaBridge = current;
        }
        return current;
    }

    private static @NotNull BedrockPlatform platform(@NotNull ZellysGuard plugin) {
        BedrockPlatform current = platform;
        if (current == null) {
            current = BedrockPlatforms.load(plugin);
            platform = current;
        }
        return current;
    }

    private static @Nullable DialogBridge bedrockBridge(
        @NotNull ZellysGuard plugin,
        @NotNull DialogBridge java,
        @NotNull BedrockPlatform bedrock
    ) {
        DialogBridge current = bedrockBridge;
        if (current != null) {
            return current;
        }
        if (!bedrock.available() || !cumulusAvailable()) {
            return null;
        }
        try {
            Class<?> senderType = Class.forName(FORM_SENDER);
            Class<?> type = Class.forName(BEDROCK_BRIDGE);
            current = (DialogBridge) type
                .getConstructor(Plugin.class, senderType, DialogBridge.class)
                .newInstance(plugin, bedrock, java);
            bedrockBridge = current;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException failure) {
            dev.zellys.guard.link.ApiDrift.record("DialogBridgeFactory.bedrockBridge", failure);
            return null;
        }
        return current;
    }

    private static boolean cumulusAvailable() {
        try {
            Class.forName(CUMULUS_PROBE);
            return true;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException failure) {
            dev.zellys.guard.link.ApiDrift.record("DialogBridgeFactory.cumulusAvailable", failure);
            return false;
        }
    }
}

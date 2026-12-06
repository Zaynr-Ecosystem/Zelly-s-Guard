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

import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.common.translation.TranslationKey;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class ConfigValueDialog {

    private ConfigValueDialog() {}

    public static void openText(
        @NotNull ZellysGuard plugin,
        @NotNull Player player,
        @NotNull String configKey,
        @NotNull String hintLabel,
        @NotNull String currentValue,
        @NotNull Function<String, String> validator,
        @NotNull Consumer<String> onValid,
        @NotNull Runnable onCancel
    ) {
        openText(plugin, player, configKey, hintLabel, currentValue, validator, onValid, onCancel, null);
    }

    private static void openText(
        @NotNull ZellysGuard plugin,
        @NotNull Player player,
        @NotNull String configKey,
        @NotNull String hintLabel,
        @NotNull String currentValue,
        @NotNull Function<String, String> validator,
        @NotNull Consumer<String> onValid,
        @NotNull Runnable onCancel,
        @Nullable String errorLine
    ) {
        DialogBridge bridge = DialogBridgeFactory.getBridge(plugin, player);
        if (bridge == null) {
            onCancel.run();
            return;
        }
        show(plugin, player, bridge, configKey, hintLabel, currentValue, onCancel, errorLine, raw -> {
            String trimmed = raw.trim();
            String err = validator.apply(trimmed);
            if (err == null) {
                onValid.accept(trimmed);
            } else {
                openText(plugin, player, configKey, hintLabel, currentValue, validator, onValid, onCancel, err);
            }
        });
    }

    public static void openInt(
        @NotNull ZellysGuard plugin,
        @NotNull Player player,
        @NotNull String configKey,
        @NotNull String hintLabel,
        int currentValue,
        int min,
        int max,
        @NotNull Consumer<Integer> onValid,
        @NotNull Runnable onCancel
    ) {
        openInt(plugin, player, configKey, hintLabel, currentValue, min, max, onValid, onCancel, null);
    }

    private static void openInt(
        @NotNull ZellysGuard plugin,
        @NotNull Player player,
        @NotNull String configKey,
        @NotNull String hintLabel,
        int currentValue,
        int min,
        int max,
        @NotNull Consumer<Integer> onValid,
        @NotNull Runnable onCancel,
        @Nullable String errorLine
    ) {
        DialogBridge bridge = DialogBridgeFactory.getBridge(plugin, player);
        if (bridge == null) {
            onCancel.run();
            return;
        }
        show(plugin, player, bridge, configKey, hintLabel, String.valueOf(currentValue), onCancel, errorLine, raw -> {
            try {
                int val = Integer.parseInt(raw.trim());
                if (min != max && (val < min || val > max)) {
                    openInt(plugin, player, configKey, hintLabel, currentValue, min, max, onValid, onCancel, plugin.translator().get(TranslationKey.DIALOG_VALUE_RANGE, min, max));
                    return;
                }
                onValid.accept(val);
            } catch (NumberFormatException e) {
                openInt(plugin, player, configKey, hintLabel, currentValue, min, max, onValid, onCancel, plugin.translator().get(TranslationKey.DIALOG_VALUE_INVALID_INT, raw));
            }
        });
    }

    public static void openDouble(
        @NotNull ZellysGuard plugin,
        @NotNull Player player,
        @NotNull String configKey,
        @NotNull String hintLabel,
        double currentValue,
        double min,
        double max,
        @NotNull Consumer<Double> onValid,
        @NotNull Runnable onCancel
    ) {
        openDouble(plugin, player, configKey, hintLabel, currentValue, min, max, onValid, onCancel, null);
    }

    private static void openDouble(
        @NotNull ZellysGuard plugin,
        @NotNull Player player,
        @NotNull String configKey,
        @NotNull String hintLabel,
        double currentValue,
        double min,
        double max,
        @NotNull Consumer<Double> onValid,
        @NotNull Runnable onCancel,
        @Nullable String errorLine
    ) {
        DialogBridge bridge = DialogBridgeFactory.getBridge(plugin, player);
        if (bridge == null) {
            onCancel.run();
            return;
        }
        show(plugin, player, bridge, configKey, hintLabel, String.valueOf(currentValue), onCancel, errorLine, raw -> {
            try {
                double val = Double.parseDouble(raw.trim());
                if (min != max && (val < min || val > max)) {
                    openDouble(plugin, player, configKey, hintLabel, currentValue, min, max, onValid, onCancel, plugin.translator().get(TranslationKey.DIALOG_VALUE_RANGE, min, max));
                    return;
                }
                onValid.accept(val);
            } catch (NumberFormatException e) {
                openDouble(plugin, player, configKey, hintLabel, currentValue, min, max, onValid, onCancel, plugin.translator().get(TranslationKey.DIALOG_VALUE_INVALID_DECIMAL, raw));
            }
        });
    }

    public static void openChoice(
        @NotNull ZellysGuard plugin,
        @NotNull Player player,
        @NotNull String configKey,
        @NotNull String hintLabel,
        @NotNull String currentValue,
        @NotNull List<String> choices,
        @NotNull Consumer<String> onValid,
        @NotNull Runnable onCancel
    ) {
        DialogBridge bridge = DialogBridgeFactory.getBridge(plugin, player);
        if (bridge == null) {
            return;
        }
        java.util.List<DialogButton> actions = new java.util.ArrayList<>();
        for (String choice : choices) {
            boolean current = choice.equalsIgnoreCase(currentValue);
            String shown = choice;
            if (configKey.endsWith("language")) {
                java.util.Locale locale = java.util.Locale.of(choice);
                String name = locale.getDisplayLanguage(locale);
                shown = Character.toUpperCase(name.charAt(0)) + name.substring(1);
            }
            actions.add(new DialogButton("choice_" + choice,
                net.kyori.adventure.text.Component.text(current ? "\u2714 " + shown : shown,
                    current ? GuardDialogStyles.PASTEL_MINT : GuardDialogStyles.SOFT_GRAY),
                null, p -> onValid.accept(choice)));
        }
        bridge.showMultiAction(player,
            net.kyori.adventure.text.Component.text(hintLabel, GuardDialogStyles.PASTEL_GOLD),
            java.util.List.of(), actions, DialogNavigation.backButton(plugin, DialogOrigin.CONFIG, p -> onCancel.run()), 1);
    }

    private static void show(
        @NotNull ZellysGuard plugin,
        @NotNull Player player,
        @NotNull DialogBridge bridge,
        @NotNull String configKey,
        @NotNull String hintLabel,
        @NotNull String currentValue,
        @NotNull Runnable onCancel,
        @Nullable String errorLine,
        @NotNull Consumer<String> onRawSubmit
    ) {
        Component title = Component.text(hintLabel, GuardDialogStyles.PASTEL_GOLD, TextDecoration.BOLD);

        List<DialogBodyEntry> body = new ArrayList<>();
        body.add(DialogBodyEntry.text(Component.text(hintLabel, GuardDialogStyles.SOFT_GRAY)));
        body.add(DialogBodyEntry.text(Component.text(GuardDialogStyles.stripColor(plugin.translator().get(TranslationKey.DIALOG_VALUE_CURRENT, currentValue)), GuardDialogStyles.SOFT_GRAY)));
        if (errorLine != null) {
            body.add(DialogBodyEntry.text(Component.text(errorLine, GuardDialogStyles.PASTEL_CORAL)));
        }

        int maxLength = Math.max(32, Math.min(4096, DialogWidth.setting(plugin, "dialog.text_max_length", 256)));
        int lines = isLongText(configKey) ? Math.max(1, Math.min(20, DialogWidth.setting(plugin, "dialog.text_lines", 4))) : 1;
        DialogTextField field = new DialogTextField(
            sanitizeInputKey(configKey),
            Component.text(hintLabel, NamedTextColor.WHITE),
            currentValue,
            maxLength,
            DialogTextField.DEFAULT_WIDTH,
            GuardDialogStyles.stripColor(plugin.translator().get(TranslationKey.DIALOG_SAVE)),
            lines
        );

        DialogButton back = DialogNavigation.backButton(plugin, DialogOrigin.CONFIG, p -> onCancel.run());

        bridge.showValueInput(player, title, body, field, onRawSubmit, back);
    }

    /** Messages, descriptions and lists of commands or names get a box of several lines. */
    static boolean isLongText(String configKey) {
        String key = configKey.toLowerCase(java.util.Locale.ROOT);
        return key.endsWith("lore") || key.endsWith("commands") || key.endsWith("command_redact")
            || key.endsWith("materials") || key.endsWith("denied_blocks") || key.endsWith("tracked_ores")
            || key.contains("greeting") || key.contains("farewell") || key.contains("message");
    }

    private static String sanitizeInputKey(String configKey) {
        return configKey.replaceAll("[^a-zA-Z0-9_]", "_");
    }
}

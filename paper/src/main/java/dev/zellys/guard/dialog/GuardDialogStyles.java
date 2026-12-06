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

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;

public final class GuardDialogStyles {
    public static final TextColor SOFT_GRAY = TextColor.color(0xE0E0E0); // light enough to read on the dark stone dialog background
    public static final TextColor DARK_GRAY = TextColor.color(0xC4C4C4); // tooltips and breadcrumbs, was 0x666666 (too dark on stone)
    public static final TextColor PASTEL_GOLD = TextColor.color(dev.zellys.guard.common.palette.GuardPalette.TAN);
    public static final TextColor GOLD_ACCENT = TextColor.color(dev.zellys.guard.common.palette.GuardPalette.WARM_GOLD);
    public static final TextColor PASTEL_MINT = TextColor.color(dev.zellys.guard.common.palette.GuardPalette.PASTEL_MINT);
    public static final TextColor PASTEL_CORAL = TextColor.color(dev.zellys.guard.common.palette.GuardPalette.PASTEL_CORAL);
    public static final TextColor CB_ON = TextColor.color(dev.zellys.guard.common.palette.GuardPalette.COLORBLIND_ON);
    public static final TextColor CB_OFF = TextColor.color(dev.zellys.guard.common.palette.GuardPalette.COLORBLIND_OFF);
    public static final TextColor SOFT_BLUE = TextColor.color(dev.zellys.guard.common.palette.GuardPalette.SOFT_BLUE);

    private static volatile TextColor stateOn = TextColor.color(0x55FF55);
    private static volatile TextColor stateOff = TextColor.color(0xAAAAAA);
    private static volatile TextColor numberValue = TextColor.color(0x55FFFF);
    private static volatile TextColor textValue = TextColor.color(0xFFFF55);

    private GuardDialogStyles() {}

    /** Reads {@code dialog.colors.*}; an unreadable colour keeps its default. */
    public static void configure(dev.zellys.guard.config.GuardConfig config) {
        stateOn = hex(config.textAt("dialog.colors.on", ""), 0x55FF55);
        stateOff = hex(config.textAt("dialog.colors.off", ""), 0xAAAAAA);
        numberValue = hex(config.textAt("dialog.colors.number", ""), 0x55FFFF);
        textValue = hex(config.textAt("dialog.colors.text", ""), 0xFFFF55);
    }

    private static TextColor hex(String raw, int fallback) {
        TextColor color = raw == null ? null : TextColor.fromHexString(raw.startsWith("#") ? raw : "#" + raw);
        return color != null ? color : TextColor.color(fallback);
    }

    public static TextColor numberColor() {
        return numberValue;
    }

    public static TextColor textColor() {
        return textValue;
    }

    public static String stripColor(String s) {
        if (s == null) {
            return "";
        }
        return s.replaceAll("[\u00a7&][0-9a-fk-orxA-F]", "");
    }

    public static Component indicator(boolean enabled, boolean colorblind) {
        TextColor color = colorblind ? (enabled ? CB_ON : CB_OFF) : (enabled ? PASTEL_MINT : PASTEL_CORAL);
        String symbol = colorblind ? (enabled ? "◆" : "◇") : (enabled ? "✔" : "✖");
        return Component.text(symbol, color);
    }

    public static String indicatorIcon(boolean enabled) {
        return enabled ? "✔ " : "✖ ";
    }

    public static Component toggleButtonLabel(String title, boolean enabled) {
        return toggleButtonLabel(title, enabled, false);
    }

    public static Component toggleButtonLabel(String title, boolean enabled, boolean colorblind) {
        TextColor color = colorblind ? (enabled ? CB_ON : CB_OFF) : (enabled ? stateOn : stateOff);
        String icon = colorblind ? (enabled ? "◆ " : "◇ ") : (enabled ? "✔ " : "✖ ");
        return Component.text(icon, color)
            .append(Component.text(title, net.kyori.adventure.text.format.NamedTextColor.WHITE));
    }

    public static void padToGrid(java.util.List<DialogButton> buttons, int targetSlots) {
        int index = buttons.size();
        while (buttons.size() < targetSlots) {
            buttons.add(new DialogButton("spacer_" + index, Component.empty(), Component.empty(), p -> {}));
            index++;
        }
    }

    public static void padToRowEnd(java.util.List<DialogButton> buttons, int columns) {
        if (columns <= 0 || buttons.isEmpty()) {
            return;
        }
        int remainder = buttons.size() % columns;
        if (remainder != 0) {
            padToGrid(buttons, buttons.size() + (columns - remainder));
        }
    }
}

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

import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.plugin.Plugin;

/** Vanilla dialog buttons are 150 pixels wide unless told otherwise: give each grid one width that fits its labels. */
public final class DialogWidth {
    public static final int VANILLA = 150;
    public static final int DEFAULT_MAX_ROW = 600;
    public static final int DEFAULT_BUTTON = 220;
    public static final int DEFAULT_BODY = 400;
    private static final int MAX_BUTTON = 300;
    private static final int PADDING = 10;
    private static final int GAP = 2;
    private static final int PAGED = DialogChrome.PAGED_COLUMNS;

    private DialogWidth() {
    }

    /** Pixel width in the default client font; characters outside ASCII are counted generously. */
    public static int textWidth(String text) {
        return text.codePoints().map(DialogWidth::charWidth).sum();
    }

    private static int charWidth(int c) {
        return switch (c) {
            case '!', '\'', ',', '.', ':', ';', 'i', '|', '·' -> 2;
            case '`', 'l' -> 3;
            case ' ', '"', '(', ')', '*', 'I', '[', ']', 't', '{', '}' -> 4;
            case '<', '>', 'f', 'k' -> 5;
            case '@', '~' -> 7;
            default -> c < 0x250 ? 6 : 9;
        };
    }

    public static int maxRow(Plugin plugin) {
        return Math.clamp(setting(plugin, "dialog_max_row_width", DEFAULT_MAX_ROW), 300, 1000);
    }

    private static int cap(int columns, int maxRow) {
        return Math.max(VANILLA, maxRow / columns - GAP);
    }

    /** Width of a whole label; bold characters are one pixel wider. */
    public static int width(Component label) {
        return width(label, false);
    }

    private static int width(Component part, boolean inheritedBold) {
        TextDecoration.State state = part.decoration(TextDecoration.BOLD);
        boolean bold = state == TextDecoration.State.NOT_SET ? inheritedBold : state == TextDecoration.State.TRUE;
        int own = 0;
        if (part instanceof TextComponent text) {
            own = textWidth(text.content()) + (bold ? text.content().codePointCount(0, text.content().length()) : 0);
        }
        for (Component child : part.children()) {
            own += width(child, bold);
        }
        return own;
    }

    private static int need(Component label) {
        return width(label) + PADDING;
    }

    /** True when the label is shown whole, picture included, even on a three column (paged) screen. */
    public static boolean fits(Component label, int maxRow) {
        return need(label) + DialogSprites.WIDTH <= cap(PAGED, maxRow);
    }

    /**
     * One width for every button of a grid: the preferred width, wider when a label needs it, never past the row.
     * {@code extra} is the room a picture takes in front of each label.
     */
    public static int uniform(List<? extends Component> labels, int columns, int maxRow, int preferred, int extra) {
        int width = preferred;
        for (Component label : labels) {
            width = Math.max(width, need(label) + extra);
        }
        return Math.min(width, cap(Math.max(1, columns), maxRow));
    }

    /** The one width every button has when dialogs keep a fixed size: the whole allowed row divided by the columns. */
    public static int fixed(int columns, int maxRow) {
        return cap(Math.max(1, columns), maxRow);
    }

    public static boolean fixedSize(Plugin plugin) {
        return flag(plugin, "dialog.fixed_size", true);
    }

    private static dev.zellys.guard.config.GuardConfig config(Plugin plugin) {
        return plugin instanceof dev.zellys.guard.ZellysGuard guard ? guard.guardConfig() : null;
    }

    /** A whole number from config.yml, or {@code fallback} while no configuration is loaded. */
    public static int setting(Plugin plugin, String path, int fallback) {
        var config = config(plugin);
        return config == null ? fallback : config.intAt(path, fallback);
    }

    public static boolean flag(Plugin plugin, String path, boolean fallback) {
        var config = config(plugin);
        return config == null ? fallback : config.flagAt(path, fallback);
    }

    public static int preferred(Plugin plugin) {
        return Math.max(VANILLA, Math.min(MAX_BUTTON, setting(plugin, "dialog.button_width", DEFAULT_BUTTON)));
    }

    public static int body(Plugin plugin) {
        return Math.max(DEFAULT_BODY / 2, Math.min(DEFAULT_MAX_ROW, setting(plugin, "dialog.body_width", DEFAULT_BODY)));
    }

    /** Width of a lone button: vanilla width unless the label needs more. */
    public static int single(Component label, int maxRow) {
        return uniform(List.of(label), 1, maxRow, VANILLA, 0);
    }
}

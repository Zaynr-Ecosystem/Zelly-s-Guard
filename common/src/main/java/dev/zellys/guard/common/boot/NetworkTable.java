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
package dev.zellys.guard.common.boot;

import dev.zellys.guard.common.palette.GuardPalette;
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.common.translation.Translator;
import java.util.ArrayList;
import java.util.List;

/**
 * The one outgoing-calls table of the Zaynr Ecosystem boot block: every plugin sends its rows, all are shown in this
 * single format. Rows travel between plugins as plain tab-separated strings (see {@link #parse}).
 */
public final class NetworkTable {
    public static final String ON = "on";
    public static final String OFF = "off";
    public static final String FIXED = "fixed";
    private static final char CELL = '	';
    private static final int CELLS = 5;

    /** One outgoing call: the plugin tag, its name, host, state ({@link #ON}, {@link #OFF} or {@link #FIXED}), what it sends and its switch. */
    public record Row(String plugin, String call, String host, String state, String sends, String key) {
        /** The cells as one string, for the hand-over between plugins. */
        public String encode() {
            return String.join(String.valueOf(CELL), call, host, state, sends, key);
        }
    }

    private NetworkTable() {
    }

    /** Reads rows sent by another plugin; a row that does not have the five cells is skipped. */
    public static List<Row> parse(String plugin, List<String> encoded) {
        List<Row> rows = new ArrayList<>();
        for (String line : encoded) {
            String[] cells = line.split(String.valueOf(CELL), -1);
            if (cells.length == CELLS) {
                rows.add(new Row(plugin, cells[0], cells[1], cells[2], cells[3], cells[4]));
            }
        }
        return rows;
    }

    public static List<BootLine> render(List<Row> rows, Translator translator) {
        List<BootLine> lines = new ArrayList<>();
        if (rows.isEmpty()) {
            return lines;
        }
        lines.add(new BootLine(" " + translator.get(TranslationKey.BOOT_NETWORK_TITLE), GuardPalette.PASTEL_YELLOW));
        int plugin = width(rows, Row::plugin);
        int call = width(rows, Row::call);
        int host = width(rows, Row::host);
        int state = Math.max(width(rows, r -> label(r, translator)), 3);
        for (Row row : rows) {
            List<BootLine.Segment> segments = new ArrayList<>();
            segments.add(new BootLine.Segment("  " + pad(row.plugin(), plugin) + "  ", GuardPalette.HONEY));
            segments.add(new BootLine.Segment(pad(row.call(), call) + "  ", GuardPalette.TEXT_WHITE));
            segments.add(new BootLine.Segment(pad(row.host(), host) + "  ", GuardPalette.SOFT_GRAY));
            segments.add(new BootLine.Segment(pad(label(row, translator), state) + "  ", stateColor(row)));
            segments.add(new BootLine.Segment(row.key(), GuardPalette.SOFT_BLUE));
            lines.add(new BootLine(segments));
            lines.add(new BootLine("      " + translator.get(TranslationKey.BOOT_NETWORK_SENDS, row.sends()), GuardPalette.HINT_GRAY));
        }
        lines.add(new BootLine("", GuardPalette.TEXT_WHITE));
        return lines;
    }

    private static String label(Row row, Translator translator) {
        return switch (row.state()) {
            case ON -> translator.get(TranslationKey.STATUS_ON);
            case OFF -> translator.get(TranslationKey.STATUS_OFF);
            default -> translator.get(TranslationKey.NETWORK_FIXED);
        };
    }

    private static int stateColor(Row row) {
        return switch (row.state()) {
            case ON -> GuardPalette.PASTEL_MINT;
            case OFF -> GuardPalette.PASTEL_CORAL;
            default -> GuardPalette.SOFT_GRAY;
        };
    }

    private static int width(List<Row> rows, java.util.function.Function<Row, String> cell) {
        return rows.stream().map(cell).mapToInt(String::length).max().orElse(0);
    }

    private static String pad(String text, int width) {
        return text + " ".repeat(Math.max(0, width - text.length()));
    }
}

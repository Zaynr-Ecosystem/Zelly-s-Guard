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

public final class BootPrinter {
    private static final char FILL = '█';

    private static final String[] FIRST_WORD = {
        "███████░███████░██░     ██░     ██░   ██░██░███████░",
        "░░░███░░██░░░░░░██░     ██░     ░██░ ██░░░░░██░░░░░░",
        "  ███░░ █████░  ██░     ██░      ░████░░    ███████░",
        " ███░░  ██░░░░  ██░     ██░       ░██░░     ░░░░░██░",
        "███████░███████░███████░███████░   ██░      ███████░",
        "░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░   ░░░      ░░░░░░░░"
    };

    private static final String[] SECOND_WORD = {
        "███████░██░   ██░ ░████░░████████░███████░░",
        "██░░░░░░██░   ██░██░  ██░██░   ██░██░   ██░",
        "██░ ███░██░   ██░███████░███████░░██░   ██░",
        "██░  ██░██░   ██░██░  ██░██░  ██░ ██░   ██░",
        "███████░░██████░░██░  ██░██░   ██░███████░░",
        "░░░░░░░░ ░░░░░░░ ░░░  ░░░░░░   ░░░░░░░░░░░░"
    };

    static final int WIDTH = FIRST_WORD[0].length();

    private BootPrinter() {
    }

    public static List<BootLine> render(BootReport report, Translator translator) {
        List<BootLine> lines = new ArrayList<>();
        lines.add(blank());
        for (String row : FIRST_WORD) {
            lines.add(logoRow(center(row)));
        }
        lines.add(blank());
        for (String row : SECOND_WORD) {
            lines.add(logoRow(center(row)));
        }
        lines.add(blank());
        lines.add(new BootLine(translator.get(TranslationKey.BOOT_DETECTING), GuardPalette.TEXT_WHITE));
        lines.add(blank());
        for (BootReport.Integration integration : report.integrations()) {
            lines.add(integration.found()
                    ? statusLine("  • ", GuardPalette.PASTEL_MINT, integration.name(), translator, TranslationKey.STATUS_FOUND, GuardPalette.PASTEL_MINT)
                    : statusLine("  • ", GuardPalette.CREAM, integration.name(), translator, TranslationKey.STATUS_NOT_FOUND, GuardPalette.SOFT_GRAY));
        }
        lines.add(blank());
        appendModules(lines, report, translator);
        return lines;
    }

    /**
     * Only the module block, in the same format as Zelly's Nexus: used when Nexus is installed, which already printed
     * the logo and the integrations. A title line tells whose modules follow.
     */
    public static List<BootLine> renderModules(BootReport report, Translator translator) {
        List<BootLine> lines = new ArrayList<>();
        lines.add(blank());
        lines.add(new BootLine(translator.get(TranslationKey.BOOT_VERSION, report.version()), GuardPalette.PASTEL_YELLOW));
        appendModules(lines, report, translator);
        return lines;
    }

    private static void appendModules(List<BootLine> lines, BootReport report, Translator translator) {
        lines.add(new BootLine(translator.get(TranslationKey.BOOT_MANAGER), GuardPalette.TEXT_WHITE));
        lines.add(blank());
        String shownGroup = null;
        List<BootReport.Module> ordered = report.modules().stream()
            .sorted(java.util.Comparator.comparingInt(m -> ModuleGroups.order(m.name()))).toList();
        for (BootReport.Module module : ordered) {
            ModuleGroups.Group group = ModuleGroups.of(module.name());
            if (!group.key().equals(shownGroup)) {
                shownGroup = group.key();
                lines.add(new BootLine(" " + translator.get(group.title()), GuardPalette.PASTEL_YELLOW));
            }
            lines.add(switch (module.state()) {
                case LOADED -> statusLine("  • ", GuardPalette.PASTEL_MINT, module.name(), translator, TranslationKey.STATUS_LOADED_IN, GuardPalette.PASTEL_MINT, module.millis());
                case DISABLED -> statusLine("  o ", GuardPalette.SOFT_GRAY, module.name(), translator, TranslationKey.STATUS_DISABLED, GuardPalette.WARM_GOLD);
                case FAILED -> statusLine("  x ", GuardPalette.PASTEL_CORAL, module.name(), translator, TranslationKey.STATUS_FAILED, GuardPalette.PASTEL_CORAL);
            });
        }
        lines.add(blank());
        long loaded = report.modules().stream().filter(m -> m.state() == BootReport.State.LOADED).count();
        long disabled = report.modules().stream().filter(m -> m.state() == BootReport.State.DISABLED).count();
        long failed = report.modules().stream().filter(m -> m.state() == BootReport.State.FAILED).count();
        long totalMs = report.modules().stream().mapToLong(BootReport.Module::millis).sum();
        lines.add(new BootLine(translator.get(TranslationKey.BOOT_SUMMARY, loaded, report.modules().size(), totalMs, disabled, failed), GuardPalette.HONEY));
        lines.add(blank());
    }

    private static BootLine blank() {
        return new BootLine("", GuardPalette.TEXT_WHITE);
    }

    static BootLine logoRow(String row) {
        List<BootLine.Segment> segments = new ArrayList<>();
        StringBuilder run = new StringBuilder();
        int color = GuardPalette.PASTEL_YELLOW;
        for (char c : row.toCharArray()) {
            int next = c == ' ' ? color : c == FILL ? GuardPalette.PASTEL_YELLOW : GuardPalette.WARM_GOLD;
            if (next != color && !run.isEmpty()) {
                segments.add(new BootLine.Segment(run.toString(), color));
                run.setLength(0);
            }
            color = next;
            run.append(c);
        }
        segments.add(new BootLine.Segment(run.toString(), color));
        return new BootLine(segments);
    }

    private static BootLine statusLine(String bullet, int bulletColor, String name, Translator translator,
            TranslationKey status, int statusColor, Object... args) {
        List<BootLine.Segment> segments = new ArrayList<>();
        segments.add(new BootLine.Segment(bullet, bulletColor));
        segments.add(new BootLine.Segment(name, GuardPalette.TEXT_WHITE));
        segments.add(new BootLine.Segment(dots(name) + " ", GuardPalette.SOFT_GRAY));
        segments.add(new BootLine.Segment(translator.get(status, args), statusColor));
        return new BootLine(segments);
    }

    static String center(String text) {
        int pad = Math.max(0, (WIDTH - text.length()) / 2);
        return " ".repeat(pad) + text;
    }

    static String dots(String name) {
        int pad = Math.max(0, 20 - name.length());
        return ".".repeat(pad);
    }
}
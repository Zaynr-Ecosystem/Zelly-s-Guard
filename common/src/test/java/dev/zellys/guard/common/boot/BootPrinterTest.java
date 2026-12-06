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

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import dev.zellys.guard.common.palette.GuardPalette;
import dev.zellys.guard.common.translation.Translator;
import java.util.List;
import org.junit.jupiter.api.Test;

class BootPrinterTest {

    @Test
    void renderContainsLogoSectionsAndStatuses() {
        Translator translator = new Translator(java.nio.file.Path.of("."), "en", "?");
        BootReport report = new BootReport("0.1.0-alpha", "en",
                List.of(new BootReport.Integration("LuckPerms", false)),
                List.of(new BootReport.Module("translation", true, 3),
                        new BootReport.Module("auth", false, 0)));
        List<BootLine> lines = BootPrinter.render(report, translator);
        String all = String.join("\n", lines.stream().map(BootPrinterTest::text).toList());
        assertTrue(all.contains("███"));
        assertTrue(all.contains("Detecting integrations..."));
        assertTrue(all.contains("Enabling manager..."));
        assertTrue(all.contains("LuckPerms"));
        assertTrue(all.contains("not found"));
        assertTrue(all.contains("loaded in 3ms"));
        assertTrue(all.contains("disabled"));
        assertEquals(GuardPalette.PASTEL_YELLOW, lines.get(1).segments().get(0).color());
        assertTrue(lines.get(1).segments().stream().anyMatch(s -> s.color() == GuardPalette.WARM_GOLD));
        BootLine integration = line(lines, "LuckPerms");
        assertEquals(GuardPalette.CREAM, integration.segments().get(0).color());
        assertEquals(GuardPalette.SOFT_GRAY, integration.segments().get(2).color());
        BootLine loaded = line(lines, "translation");
        assertEquals(GuardPalette.PASTEL_MINT, loaded.segments().get(0).color());
        assertTrue(loaded.segments().stream().anyMatch(s -> s.text().contains("3") && s.color() == GuardPalette.PASTEL_MINT));
        BootLine disabled = line(lines, "auth");
        assertEquals("  o ", disabled.segments().get(0).text());
        assertTrue(disabled.segments().stream().anyMatch(s -> s.text().equals("disabled") && s.color() == GuardPalette.WARM_GOLD));
        assertTrue(lines.get(lines.size() - 1).segments().get(0).text().isEmpty());
    }

    @Test
    void renderModulesIsTheNexusFormatModuleBlockWithoutLogoOrIntegrations() {
        Translator translator = new Translator(java.nio.file.Path.of("."), "en", "?");
        BootReport report = new BootReport("0.1.0-alpha", "en",
                List.of(new BootReport.Integration("LuckPerms", false)),
                List.of(new BootReport.Module("regions", true, 3), new BootReport.Module("auth", false, 0)));
        List<BootLine> lines = BootPrinter.renderModules(report, translator);
        String all = String.join("\n", lines.stream().map(BootPrinterTest::text).toList());
        assertTrue(all.contains("Zelly's Guard v0.1.0-alpha"));
        assertTrue(all.contains("Enabling manager..."));
        assertTrue(all.contains("regions"));
        assertTrue(all.contains("loaded in 3ms"));
        assertTrue(all.contains("1/2 modules loaded"));
        assertFalse(all.contains("███"));
        assertFalse(all.contains("LuckPerms"));
        assertEquals("  o ", line(lines, "auth").segments().get(0).text());
    }

    @Test
    void renderHandlesFailedModuleAndSummary() {
        Translator translator = new Translator(java.nio.file.Path.of("."), "en", "?");
        BootReport report = new BootReport("0.1.0-alpha", "en",
                List.of(),
                List.of(new BootReport.Module("core", BootReport.State.LOADED, 5),
                        new BootReport.Module("clans", BootReport.State.FAILED, 0),
                        new BootReport.Module("debug", BootReport.State.DISABLED, 0)));
        List<BootLine> lines = BootPrinter.render(report, translator);
        String all = String.join("\n", lines.stream().map(BootPrinterTest::text).toList());
        assertTrue(all.contains("x clans"));
        assertTrue(all.contains("failed"));
        assertTrue(all.contains("1/3 modules loaded"));
        assertTrue(all.contains("1 disabled, 1 failed"));
    }

    @Test
    void logoRowsShareOneWidthAndAreCentered() {
        List<BootLine> lines = BootPrinter.render(new BootReport("0", "en", List.of(), List.of()), new Translator(java.nio.file.Path.of("."), "en", "?"));
        for (int row = 1; row <= 6; row++) {
            assertEquals(BootPrinter.WIDTH, text(lines.get(row)).length());
        }
        for (int row = 8; row <= 13; row++) {
            String text = text(lines.get(row));
            int pad = text.length() - text.stripLeading().length();
            assertEquals((BootPrinter.WIDTH - text.stripLeading().length()) / 2, pad);
        }
    }

    private static BootLine line(List<BootLine> lines, String name) {
        return lines.stream().filter(l -> text(l).contains(name + ".")).findFirst().orElseThrow();
    }

    private static String text(BootLine line) {
        return line.segments().stream().map(BootLine.Segment::text).reduce("", String::concat);
    }
}

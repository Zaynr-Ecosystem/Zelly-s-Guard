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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import dev.zellys.guard.common.palette.GuardPalette;
import dev.zellys.guard.common.translation.Translator;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class BootPrinterStressTest {

    private Translator translatorEn;
    private Translator translatorEs;

    @BeforeEach
    void setUp() {
        translatorEn = new Translator(Path.of("."), "en", "?");
        translatorEs = new Translator(Path.of("."), "es", "?");
    }

    @Test
    void testGeometryExactColumnsAndCentering() {
        assertEquals(52, BootPrinter.WIDTH);

        BootReport emptyReport = new BootReport("0.1.0-alpha", "en", List.of(), List.of());
        List<BootLine> lines = BootPrinter.render(emptyReport, translatorEn);

        // Line 0 is blank
        assertEquals("", extractText(lines.get(0)));

        // Lines 1-6 are FIRST_WORD ("ZELLYS'")
        for (int i = 1; i <= 6; i++) {
            String rowText = extractText(lines.get(i));
            assertEquals(52, rowText.length(), "FIRST_WORD row " + i + " must have width 52");
        }

        // Line 7 is blank
        assertEquals("", extractText(lines.get(7)));

        // Lines 8-13 are SECOND_WORD ("GUARD")
        for (int i = 8; i <= 13; i++) {
            String rowText = extractText(lines.get(i));
            String stripped = rowText.stripLeading();
            int leadingSpaces = rowText.length() - stripped.length();
            assertEquals(43, stripped.length(), "SECOND_WORD row " + i + " must have stripped width 43");
            assertEquals(4, leadingSpaces, "SECOND_WORD row " + i + " must have exactly 4 leading spaces");
            assertEquals(47, rowText.length(), "Centered SECOND_WORD row " + i + " length must be 47");
        }

        // Line 14 is blank
        assertEquals("", extractText(lines.get(14)));
    }

    @Test
    void testZeroIntegrationsAndZeroModules() {
        BootReport report = new BootReport("0.1.0-alpha", "en", List.of(), List.of());
        List<BootLine> lines = BootPrinter.render(report, translatorEn);

        List<String> textLines = lines.stream().map(BootPrinterStressTest::extractText).toList();

        // Verify logo block
        assertEquals("", textLines.get(0));
        assertEquals("", textLines.get(7));
        assertEquals("", textLines.get(14));

        // Integrations block header
        assertEquals("Detecting integrations...", textLines.get(15));
        assertEquals("", textLines.get(16));
        assertEquals("", textLines.get(17)); // blank closing empty integrations block

        // Module manager header
        assertEquals("(ModuleManager) -> Enabling manager...", textLines.get(18));
        assertEquals("", textLines.get(19));
        assertEquals("", textLines.get(20)); // blank closing empty modules block

        // Summary line
        assertEquals("0/0 modules loaded in 0ms (0 disabled, 0 failed)", textLines.get(21));
        assertEquals("", textLines.get(22));
        assertEquals(23, lines.size());
    }

    @Test
    void testTenIntegrationsAlternatingFoundStatus() {
        List<BootReport.Integration> integrations = new ArrayList<>();
        for (int i = 1; i <= 10; i++) {
            boolean found = (i % 2 == 0);
            integrations.add(new BootReport.Integration("Plugin_" + i, found));
        }

        BootReport report = new BootReport("0.1.0-alpha", "en", integrations, List.of());
        List<BootLine> lines = BootPrinter.render(report, translatorEn);

        // Integrations start after detecting (15) and blank (16), so index 17..26
        for (int i = 0; i < 10; i++) {
            BootLine line = lines.get(17 + i);
            String text = extractText(line);
            assertTrue(text.startsWith("  • Plugin_" + (i + 1)));
            if ((i + 1) % 2 == 0) {
                assertTrue(text.endsWith("found"));
                assertEquals(GuardPalette.PASTEL_MINT, line.segments().get(0).color());
            } else {
                assertTrue(text.endsWith("not found"));
                assertEquals(GuardPalette.CREAM, line.segments().get(0).color());
            }
        }
    }

    @Test
    void testDisabledAndFailedModules() {
        List<BootReport.Module> modules = List.of(
            new BootReport.Module("core", BootReport.State.LOADED, 15),
            new BootReport.Module("combat", BootReport.State.DISABLED, 0),
            new BootReport.Module("economy", BootReport.State.FAILED, 2),
            new BootReport.Module("clans", BootReport.State.DISABLED, 0),
            new BootReport.Module("chat", BootReport.State.LOADED, 8),
            new BootReport.Module("audit", BootReport.State.FAILED, 5)
        );

        BootReport report = new BootReport("0.1.0-alpha", "en", List.of(), modules);
        List<BootLine> lines = BootPrinter.render(report, translatorEn);

        // Modules outside the known groups keep the report order under the "Other" header, after the grouped ones;
        // combat is a known module and is listed first, under its group header.
        List<String> shown = lines.stream().map(BootPrinterStressTest::extractText).toList();
        int combat = shown.indexOf("  o combat" + shown.stream().filter(l -> l.startsWith("  o combat")).findFirst().orElse("").substring(10));
        assertTrue(combat > 0);
        assertEquals(" Combat & PvP", shown.get(combat - 1));
        assertTrue(shown.contains(" Other"));
        for (String expected : List.of("  • core", "  x economy", "  o clans", "  • chat", "  x audit")) {
            assertTrue(shown.stream().anyMatch(l -> l.startsWith(expected)), expected);
        }
        assertTrue(shown.stream().anyMatch(l -> l.startsWith("  • core") && l.endsWith("loaded in 15ms")));
        assertTrue(shown.stream().anyMatch(l -> l.startsWith("  x economy") && l.endsWith("failed")));
        assertTrue(shown.stream().anyMatch(l -> l.startsWith("  o clans") && l.endsWith("disabled")));

        // Summary at index 27
        int at = shown.indexOf("2/6 modules loaded in 30ms (2 disabled, 2 failed)");
        assertTrue(at > 0);
        assertEquals("", shown.get(at + 1));
    }

    @Test
    void testSpanishTranslationParity() {
        List<BootReport.Integration> integrations = List.of(
            new BootReport.Integration("LuckPerms", true),
            new BootReport.Integration("Vault", false)
        );
        List<BootReport.Module> modules = List.of(
            new BootReport.Module("seguridad", BootReport.State.LOADED, 12),
            new BootReport.Module("backup", BootReport.State.DISABLED, 0),
            new BootReport.Module("teleport", BootReport.State.FAILED, 1)
        );

        BootReport report = new BootReport("0.1.0-alpha", "es", integrations, modules);
        List<BootLine> lines = BootPrinter.render(report, translatorEs);

        String all = String.join("\n", lines.stream().map(BootPrinterStressTest::extractText).toList());
        assertTrue(all.contains("Detectando integraciones..."));
        assertTrue(all.contains("(ModuleManager) -> Habilitando manager..."));
        assertTrue(all.contains("encontrado"));
        assertTrue(all.contains("no encontrado"));
        assertTrue(all.contains("cargado en 12ms"));
        assertTrue(all.contains("desactivado"));
        assertTrue(all.contains("fallido"));
        assertTrue(all.contains("1/3 módulos cargados en 13ms (1 desactivados, 1 fallidos)"));
    }

    @Test
    void testExtremeBoundaryConditionsNoExceptions() {
        List<BootReport.Integration> integrations = List.of(
            new BootReport.Integration("", true),
            new BootReport.Integration("SuperLongIntegrationPluginNameExceedingTwentyCharacters", false)
        );
        List<BootReport.Module> modules = List.of(
            new BootReport.Module("", BootReport.State.LOADED, 0),
            new BootReport.Module("SuperLongModuleNameExceedingTwentyCharacters", BootReport.State.FAILED, 999999)
        );

        BootReport report = new BootReport("99.99.99", "en", integrations, modules);
        List<BootLine> lines = BootPrinter.render(report, translatorEn);

        assertNotNull(lines);
        assertFalse(lines.isEmpty());
        for (BootLine line : lines) {
            assertNotNull(line.segments());
            for (BootLine.Segment seg : line.segments()) {
                assertNotNull(seg.text());
                assertTrue(seg.color() >= 0 && seg.color() <= 0xFFFFFF);
            }
        }
    }

    private static String extractText(BootLine line) {
        StringBuilder sb = new StringBuilder();
        for (BootLine.Segment seg : line.segments()) {
            sb.append(seg.text());
        }
        return sb.toString();
    }
}

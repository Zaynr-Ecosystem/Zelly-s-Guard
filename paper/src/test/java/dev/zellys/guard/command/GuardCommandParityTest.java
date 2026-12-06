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
package dev.zellys.guard.command;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.zellys.guard.antixray.AntiXrayCommand;
import dev.zellys.guard.blacklist.BlacklistCommand;
import dev.zellys.guard.claim.ClaimCommand;
import dev.zellys.guard.debug.DebugCommand;
import dev.zellys.guard.graves.GraveCommand;
import dev.zellys.guard.logging.LogCommand;
import dev.zellys.guard.pvp.PvPCommand;
import dev.zellys.guard.region.RegionCommand;
import dev.zellys.guard.stones.StoneCommand;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

public final class GuardCommandParityTest {

    private static final Path SOURCE_ROOT = Path.of("src", "main", "java", "dev", "zellys", "guard");
    private static final Path COMMANDS_DOC = Path.of("..", "..", "web", "docs", "guard", "commands.md");
    private static final Pattern MENU_CALL = Pattern.compile("performCommand\\(\"zg ([a-z]+)(?: ([a-z0-9-]+))?");
    private static final java.util.Set<String> ROOT_HANDLED = java.util.Set.of("menu");
    private static final Pattern DOC_ROW = Pattern.compile("\\|\\s*`/zg ([a-z]+)");
    private static final Map<String, String> MODULE_SOURCES = Map.ofEntries(
            Map.entry("config", "command/ConfigCommand.java"),
            Map.entry("user", "command/UserCommand.java"),
            Map.entry("settings", "command/SettingsCommand.java"),
            Map.entry("prank", "command/PrankCommand.java"),
            Map.entry("blockprot", "link/BlockProtCommand.java"),
            Map.entry("integrations", "command/IntegrationsCommand.java"),
            Map.entry("debug", "debug/DebugCommand.java"),
            Map.entry("antixray", "antixray/AntiXrayCommand.java"),
            Map.entry("blacklist", "blacklist/BlacklistCommand.java"),
            Map.entry("claim", "claim/ClaimCommand.java"),
            Map.entry("graves", "graves/GraveCommand.java"),
            Map.entry("log", "logging/LogCommand.java"),
            Map.entry("pvp", "pvp/PvPCommand.java"),
            Map.entry("region", "region/RegionCommand.java"),
            Map.entry("stone", "stones/StoneCommand.java"),
            Map.entry("worlds", "command/WorldsCommand.java"),
            Map.entry("data", "command/DataCommand.java"),
            Map.entry("reload", "command/ReloadCommand.java")
    );

    private static List<String[]> menuCalls() {
        List<String[]> calls = new ArrayList<>();
        try (Stream<Path> files = Files.walk(SOURCE_ROOT)) {
            for (Path file : files.filter(path -> path.toString().endsWith(".java")).toList()) {
                Matcher matcher = MENU_CALL.matcher(Files.readString(file));
                while (matcher.find()) {
                    calls.add(new String[] {matcher.group(1), matcher.group(2), file.getFileName().toString()});
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return calls;
    }

    private static GuardCommand guardCommand() {
        GuardCommand command = new GuardCommand(null);
        command.register(new AntiXrayCommand(null));
        command.register(new BlacklistCommand(null));
        command.register(new ClaimCommand(null, null, null));
        command.register(new DebugCommand(null, null));
        command.register(new GraveCommand(null, null));
        command.register(new LogCommand(null));
        command.register(new PvPCommand(null, null));
        command.register(new RegionCommand(null, null, null));
        command.register(new StoneCommand(null, null));
        return command;
    }

    private static boolean handles(String source, String action) {
        return source.contains("case \"" + action + "\"")
                || source.contains("\"" + action + "\".equalsIgnoreCase")
                || source.contains("equalsIgnoreCase(\"" + action + "\")");
    }

    @Test
    void everyMenuButtonRunsAnExistingCommand() throws IOException {
        List<String[]> calls = menuCalls();
        assertFalse(calls.isEmpty(), "No menu command calls were found");
        for (String[] call : calls) {
            String module = call[0];
            String action = call[1];
            String origin = call[2];
            String source = MODULE_SOURCES.get(module);
            assertNotNull(source, origin + " runs /zg " + module + " but this test has no source for it");
            if (action == null) {
                continue;
            }
            String body = Files.readString(SOURCE_ROOT.resolve(source));
            assertTrue(handles(body, action), origin + " runs /zg " + module + " " + action + " but its command never handles it");
        }
    }

    @Test
    void everyRegisteredSubcommandIsDocumented() throws IOException {
        Assumptions.assumeTrue(Files.exists(COMMANDS_DOC), "wiki checkout not present next to the repository");
        String docs = Files.readString(COMMANDS_DOC);
        for (Map.Entry<String, Subcommand> entry : guardCommand().subcommands().entrySet()) {
            Subcommand sub = entry.getValue();
            if (!entry.getKey().equals(sub.name())) {
                continue;
            }
            assertTrue(docs.contains("/zg " + sub.name()), "/zg " + sub.name() + " is registered but missing from the wiki command reference");
        }
    }

    @Test
    void everyDocumentedCommandIsRegistered() throws IOException {
        Assumptions.assumeTrue(Files.exists(COMMANDS_DOC), "wiki checkout not present next to the repository");
        GuardCommand command = guardCommand();
        Matcher matcher = DOC_ROW.matcher(Files.readString(COMMANDS_DOC));
        while (matcher.find()) {
            String name = matcher.group(1);
            if (ROOT_HANDLED.contains(name)) {
                continue;
            }
            assertTrue(command.subcommands().containsKey(name), "The wiki command reference documents /zg " + name + " but no command registers it");
        }
    }

    @Test
    void noSubcommandDeclaresOrRegistersAliases() {
        GuardCommand command = guardCommand();
        for (Map.Entry<String, Subcommand> entry : command.subcommands().entrySet()) {
            Subcommand sub = entry.getValue();
            assertTrue(sub.aliases().isEmpty(), "Subcommand " + sub.name() + " must not declare aliases: " + sub.aliases());
            assertTrue(entry.getKey().equals(sub.name().toLowerCase()),
                    "Registered key " + entry.getKey() + " does not match canonical subcommand name " + sub.name());
        }
        List<String> removedAliases = List.of(
                "cfg", "language", "int", "rg", "claims", "ps", "stones",
                "combat", "grave", "logs", "bl", "xray"
        );
        for (String alias : removedAliases) {
            assertFalse(command.subcommands().containsKey(alias), "Removed alias must not be registered: " + alias);
        }
    }
}

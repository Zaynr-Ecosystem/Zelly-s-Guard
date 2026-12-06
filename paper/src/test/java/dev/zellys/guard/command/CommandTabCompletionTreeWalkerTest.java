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

import dev.zellys.guard.Permissions;
import dev.zellys.guard.antixray.AntiXrayCommand;
import dev.zellys.guard.blacklist.BlacklistCommand;
import dev.zellys.guard.claim.ClaimCommand;
import dev.zellys.guard.graves.GraveCommand;
import dev.zellys.guard.logging.LogCommand;
import dev.zellys.guard.pvp.PvPCommand;
import dev.zellys.guard.region.RegionCommand;
import dev.zellys.guard.stones.StoneCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.lang.reflect.Proxy;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Queue;
import java.util.Set;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public class CommandTabCompletionTreeWalkerTest {

    private GuardCommand guardCommand;

    @BeforeEach
    void setUp() {
        guardCommand = new GuardCommand(null);

        // Register module subcommands
        guardCommand.register(new AntiXrayCommand(null));
        guardCommand.register(new BlacklistCommand(null));
        guardCommand.register(new ClaimCommand(null, null, null));
        guardCommand.register(new GraveCommand(null, null));
        guardCommand.register(new LogCommand(null));
        guardCommand.register(new PvPCommand(null, null));
        guardCommand.register(new RegionCommand(null, null, null));
        guardCommand.register(new StoneCommand(null, null));
    }

    @Test
    void testRootTreeWalkerAdmin() {
        Set<String> perms = new HashSet<>(Set.of("zg.*", "*", "zg.admin"));
        for (Permissions p : Permissions.values()) {
            perms.add(p.node());
        }
        CommandSourceStack adminSource = createSource(createPlayer(true, perms));
        walkCommandTree(guardCommand, adminSource, 3);
    }

    @Test
    void testRootTreeWalkerUnprivilegedPlayer() {
        CommandSourceStack userSource = createSource(createPlayer(false, Set.of("zg.user")));
        walkCommandTree(guardCommand, userSource, 3);
    }

    @Test
    void testRootTreeWalkerConsole() {
        Set<String> perms = new HashSet<>(Set.of("zg.*", "*", "zg.admin"));
        for (Permissions p : Permissions.values()) {
            perms.add(p.node());
        }
        CommandSourceStack consoleSource = createSource(createConsoleSender(perms));
        walkCommandTree(guardCommand, consoleSource, 3);
    }

    @Test
    void everyModuleSuggestsItsOwnHelp() {
        Set<String> perms = new HashSet<>(Set.of("zg.*", "*", "zg.admin"));
        for (Permissions p : Permissions.values()) {
            perms.add(p.node());
        }
        CommandSourceStack adminSource = createSource(createPlayer(true, perms));
        for (String module : List.of("antixray", "blacklist", "graves", "log", "pvp", "region", "stone")) {
            assertTrue(guardCommand.suggest(adminSource, new String[] { module, "he" }).contains("help"), module + " help");
        }
        assertFalse(guardCommand.suggest(adminSource, new String[] { "region", "x" }).contains("help"));
        guardCommand.register(new UserCommand(null));
        assertFalse(guardCommand.suggest(adminSource, new String[] { "" }).contains("user"), "user is what bare /zg does");
    }

    @Test
    void testPrefixFilteringAtEveryNode() {
        Set<String> perms = new HashSet<>(Set.of("zg.*", "*", "zg.admin"));
        for (Permissions p : Permissions.values()) {
            perms.add(p.node());
        }
        CommandSourceStack adminSource = createSource(createPlayer(true, perms));
        Collection<String> rootNodes = guardCommand.suggest(adminSource, new String[] { "" });
        assertNotNull(rootNodes, "Root completions must not be null");
        assertFalse(rootNodes.isEmpty(), "Root completions must not be empty for admin");

        for (String node : rootNodes) {
            assertNotNull(node, "Node name must not be null");
            if (node.length() > 1) {
                String prefix = node.substring(0, 1).toLowerCase();
                Collection<String> filtered = guardCommand.suggest(adminSource, new String[] { prefix });
                assertNotNull(filtered, "Filtered completions must not be null");
                for (String item : filtered) {
                    assertNotNull(item, "Filtered item must not be null");
                    assertTrue(item.toLowerCase().startsWith(prefix),
                            "Item '" + item + "' should start with prefix '" + prefix + "'");
                }
            }

            // Test depth 1
            Collection<String> depth1 = guardCommand.suggest(adminSource, new String[] { node, "" });
            assertNotNull(depth1, "Depth 1 suggestions for " + node + " must not be null");
            for (String sub : depth1) {
                assertNotNull(sub, "Sub-suggestion must not be null");
                if (sub.length() > 1) {
                    String prefix = sub.substring(0, 1).toLowerCase();
                    Collection<String> filteredSub = guardCommand.suggest(adminSource, new String[] { node, prefix });
                    assertNotNull(filteredSub, "Filtered sub-completions must not be null");
                    for (String fItem : filteredSub) {
                        assertTrue(fItem.toLowerCase().startsWith(prefix),
                                "Sub-item '" + fItem + "' should start with prefix '" + prefix + "'");
                    }
                }
            }
        }
    }

    @Test
    void testSpecificSubcommandCompletions() {
        Set<String> perms = new HashSet<>(Set.of("zg.*", "*", "zg.admin"));
        for (Permissions p : Permissions.values()) {
            perms.add(p.node());
        }
        CommandSourceStack adminSource = createSource(createPlayer(true, perms));

        // /zg help <tab>
        Collection<String> helpSuggestions = guardCommand.suggest(adminSource, new String[] { "help", "" });
        assertNotNull(helpSuggestions);
        assertTrue(helpSuggestions.contains("recommended"), "Help should suggest recommended");
        assertFalse(helpSuggestions.contains("prank"), "Prank is hidden unless pranks_enabled is true");
        assertTrue(helpSuggestions.contains("claim"), "Help should suggest claim");

        // /zg recommended <tab>
        Collection<String> recSuggestions = guardCommand.suggest(adminSource, new String[] { "recommended", "" });
        assertNotNull(recSuggestions);
        assertTrue(recSuggestions.contains("undo"), "Recommended should suggest undo");
        assertTrue(recSuggestions.contains("all"), "Recommended should suggest all");

        // /zg recommended undo <tab>
        Collection<String> recUndo = guardCommand.suggest(adminSource, new String[] { "recommended", "undo", "" });
        assertNotNull(recUndo);
        assertTrue(recUndo.contains("all"), "Recommended undo should suggest all");

        // /zg recommended all <tab>
        Collection<String> recAll = guardCommand.suggest(adminSource, new String[] { "recommended", "all", "" });
        assertNotNull(recAll);
        assertTrue(recAll.contains("force"), "Recommended all should suggest force");

        // /zg menu <tab>
        Collection<String> menuSuggestions = guardCommand.suggest(adminSource, new String[] { "menu", "" });
        assertNotNull(menuSuggestions);
        assertTrue(menuSuggestions.isEmpty());

        // /zg config <tab>
        Collection<String> configSuggestions = guardCommand.suggest(adminSource, new String[] { "config", "" });
        assertNotNull(configSuggestions);
        assertTrue(configSuggestions.contains("core"));
        assertTrue(configSuggestions.contains("regions"));
        assertTrue(configSuggestions.contains("combat"));

        // /zg prank is not registered while pranks_enabled is false
        assertTrue(guardCommand.suggest(adminSource, new String[] { "prank", "" }).isEmpty());

        // /zg log <tab>
        Collection<String> logSuggestions = guardCommand.suggest(adminSource, new String[] { "log", "" });
        assertNotNull(logSuggestions);
        assertTrue(logSuggestions.contains("inspect"));
        assertTrue(logSuggestions.contains("lookup"));
        assertTrue(logSuggestions.contains("rollback"));
        assertTrue(logSuggestions.contains("menu"));

        // /zg log inspect <tab>
        Collection<String> logInspect = guardCommand.suggest(adminSource, new String[] { "log", "inspect", "" });
        assertNotNull(logInspect);
        assertTrue(logInspect.contains("on"));
        assertTrue(logInspect.contains("off"));

        // /zg log menu <tab>
        Collection<String> logMenu = guardCommand.suggest(adminSource, new String[] { "log", "menu", "" });
        assertNotNull(logMenu);
        assertTrue(logMenu.isEmpty());

        // /zg log lookup <tab>
        Collection<String> logLookup = guardCommand.suggest(adminSource, new String[] { "log", "lookup", "" });
        assertNotNull(logLookup);
        assertTrue(logLookup.contains("u:"));
        assertTrue(logLookup.contains("t:"));

        // /zg pvp <tab>
        Collection<String> pvpSuggestions = guardCommand.suggest(adminSource, new String[] { "pvp", "" });
        assertNotNull(pvpSuggestions);
        assertTrue(pvpSuggestions.contains("toggle"));
        assertTrue(pvpSuggestions.contains("menu"));

        // /zg claim <tab>
        Collection<String> claimSuggestions = guardCommand.suggest(adminSource, new String[] { "claim", "" });
        assertNotNull(claimSuggestions);
        assertTrue(claimSuggestions.contains("abandon"));
        assertTrue(claimSuggestions.contains("trust"));
        assertTrue(claimSuggestions.contains("untrust"));
        assertTrue(claimSuggestions.contains("list"));

        // /zg graves <tab>
        Collection<String> graveSuggestions = guardCommand.suggest(adminSource, new String[] { "graves", "" });
        assertNotNull(graveSuggestions);
        assertTrue(graveSuggestions.contains("list"));
        assertTrue(graveSuggestions.contains("menu"));
    }

    private void walkCommandTree(GuardCommand cmd, CommandSourceStack source, int maxDepth) {
        record PathNode(List<String> path) {}
        Queue<PathNode> queue = new ArrayDeque<>();
        queue.add(new PathNode(List.of()));

        Set<List<String>> visited = new HashSet<>();

        while (!queue.isEmpty()) {
            PathNode current = queue.poll();
            List<String> path = current.path();

            if (path.size() >= maxDepth) {
                continue;
            }

            String[] args = new String[path.size() + 1];
            for (int i = 0; i < path.size(); i++) {
                args[i] = path.get(i);
            }
            args[args.length - 1] = "";

            Collection<String> suggestions = cmd.suggest(source, args);
            assertNotNull(suggestions, "Suggestions must not be null for path: " + Arrays.toString(args));

            for (String suggestion : suggestions) {
                assertNotNull(suggestion, "Suggestion item must not be null for path: " + Arrays.toString(args));
                List<String> nextPath = new ArrayList<>(path);
                nextPath.add(suggestion);

                if (visited.add(nextPath) && nextPath.size() < maxDepth) {
                    queue.add(new PathNode(nextPath));
                }
            }
        }
    }

    private static Player createPlayer(boolean op, Set<String> permissions) {
        return (Player) Proxy.newProxyInstance(
                Player.class.getClassLoader(),
                new Class<?>[] { Player.class },
                (proxy, method, args) -> {
                    String name = method.getName();
                    if (name.equals("hasPermission") && args != null && args.length > 0) {
                        return op || permissions.contains(args[0]) || permissions.contains("*") || permissions.contains("zg.*");
                    }
                    if (name.equals("isOp")) return op;
                    if (name.equals("getName")) return "TestPlayer";
                    if (name.equals("toString")) return "TestPlayer";
                    if (name.equals("hashCode")) return 1;
                    if (name.equals("equals")) return proxy == args[0];
                    Class<?> returnType = method.getReturnType();
                    if (returnType == boolean.class) return false;
                    if (returnType == int.class) return 0;
                    if (returnType == long.class) return 0L;
                    return null;
                }
        );
    }

    private static CommandSender createConsoleSender(Set<String> permissions) {
        return (CommandSender) Proxy.newProxyInstance(
                CommandSender.class.getClassLoader(),
                new Class<?>[] { CommandSender.class },
                (proxy, method, args) -> {
                    String name = method.getName();
                    if (name.equals("hasPermission") && args != null && args.length > 0) {
                        return permissions.contains(args[0]) || permissions.contains("*") || permissions.contains("zg.*");
                    }
                    if (name.equals("isOp")) return true;
                    if (name.equals("getName")) return "CONSOLE";
                    if (name.equals("toString")) return "CONSOLE";
                    if (name.equals("hashCode")) return 1;
                    if (name.equals("equals")) return proxy == args[0];
                    Class<?> returnType = method.getReturnType();
                    if (returnType == boolean.class) return false;
                    if (returnType == int.class) return 0;
                    if (returnType == long.class) return 0L;
                    return null;
                }
        );
    }

    private static CommandSourceStack createSource(CommandSender sender) {
        return (CommandSourceStack) Proxy.newProxyInstance(
                CommandSourceStack.class.getClassLoader(),
                new Class<?>[] { CommandSourceStack.class },
                (proxy, method, args) -> {
                    if (method.getName().equals("getSender")) {
                        return sender;
                    }
                    if (method.getName().equals("equals")) return proxy == args[0];
                    if (method.getName().equals("hashCode")) return 1;
                    if (method.getName().equals("toString")) return "MockCommandSourceStack";
                    Class<?> returnType = method.getReturnType();
                    if (returnType == boolean.class) return false;
                    if (returnType == int.class) return 0;
                    if (returnType == long.class) return 0L;
                    return null;
                }
        );
    }
}

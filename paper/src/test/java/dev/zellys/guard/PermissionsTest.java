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
package dev.zellys.guard;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.zellys.guard.command.AdminCommand;
import dev.zellys.guard.command.ConfigCommand;
import dev.zellys.guard.command.GuardCommand;
import dev.zellys.guard.config.RecommendedService;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.lang.reflect.Proxy;
import java.util.Collection;
import java.util.Set;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

class PermissionsTest {

    @Test
    void adminTiersUseTheBlockProtChain() {
        assertEquals("zguard.admin", Permissions.ADMIN.node());
        assertEquals(Permissions.ADMIN, Permissions.ADMIN_T1.parent());
        assertEquals(Permissions.ADMIN_T1, Permissions.ADMIN_T2.parent());
        assertEquals(Permissions.ADMIN_T2, Permissions.ADMIN_T3.parent());
        assertEquals(Permissions.ADMIN_T3, Permissions.ADMIN_OWNER.parent());
    }

    @Test
    void recommendedTargetsContainEveryGuardModule() {
        for (String module : RecommendedService.MODULE_IDS) {
            assertTrue(RecommendedService.isModule(module), module);
            assertTrue(RecommendedService.targets().contains(module), module);
        }
    }

    @Test
    void userAndOwnerPermissionsRequireExplicitGrants() {
        CommandSender nobody = sender(false, Set.of());
        CommandSender user = sender(false, Set.of(Permissions.USER.node()));
        CommandSender adminOnly = sender(false, Set.of(Permissions.ADMIN.node()));

        assertFalse(Permissions.USER.has(nobody, null));
        assertFalse(Permissions.USER.has(adminOnly, null));
        assertTrue(Permissions.USER.has(user, null));
        assertFalse(Permissions.ADMIN_OWNER.has(adminOnly, null));
    }

    @Test
    void sensitiveSubcommandsRequireAdminPermission() {
        assertEquals(Permissions.ADMIN, new ConfigCommand(null).permission());
        assertEquals(Permissions.ADMIN, new AdminCommand(null).permission());
    }

    @Test
    void guardCommandGatesMenuAndAdminSuggestionsByPermission() {
        GuardCommand cmd = new GuardCommand(null);
        cmd.register(new ConfigCommand(null));
        cmd.register(new AdminCommand(null));

        CommandSourceStack nobody = source(sender(true, Set.of()));
        CommandSourceStack user = source(sender(true, Set.of(Permissions.USER.node())));
        CommandSourceStack admin = source(sender(true, Set.of(Permissions.USER.node(), Permissions.ADMIN.node())));

        Collection<String> nobodyRoot = cmd.suggest(nobody, new String[] { "" });
        assertFalse(nobodyRoot.contains("menu"));
        assertFalse(nobodyRoot.contains("settings"));
        assertFalse(nobodyRoot.contains("config"));
        assertFalse(nobodyRoot.contains("admin"));
        assertTrue(cmd.suggest(nobody, new String[] { "menu", "" }).isEmpty());

        Collection<String> userRoot = cmd.suggest(user, new String[] { "" });
        assertTrue(userRoot.contains("menu"));
        assertFalse(userRoot.contains("settings"));
        assertFalse(userRoot.contains("config"));
        assertFalse(userRoot.contains("admin"));
        assertTrue(cmd.suggest(user, new String[] { "menu", "" }).isEmpty());

        Collection<String> adminRoot = cmd.suggest(admin, new String[] { "" });
        assertTrue(adminRoot.contains("menu"));
        assertTrue(adminRoot.contains("config"));
        assertTrue(adminRoot.contains("admin"));
    }

    private static CommandSender sender(boolean player, Set<String> permissions) {
        Class<?>[] interfaces = player ? new Class<?>[] { Player.class } : new Class<?>[] { CommandSender.class };
        return (CommandSender) Proxy.newProxyInstance(
            CommandSender.class.getClassLoader(),
            interfaces,
            (proxy, method, args) -> {
                if ("hasPermission".equals(method.getName()) && args != null && args.length == 1) {
                    return permissions.contains(args[0]);
                }
                if ("isOp".equals(method.getName())) {
                    return false;
                }
                if ("getName".equals(method.getName())) {
                    return "Tester";
                }
                return method.getReturnType() == boolean.class ? false : null;
            }
        );
    }

    private static CommandSourceStack source(CommandSender sender) {
        return (CommandSourceStack) Proxy.newProxyInstance(
            CommandSourceStack.class.getClassLoader(),
            new Class<?>[] { CommandSourceStack.class },
            (proxy, method, args) -> "getSender".equals(method.getName()) ? sender : null
        );
    }
}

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
package dev.zellys.guard.debug;

import dev.zellys.guard.Permissions;
import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.command.Subcommand;
import dev.zellys.guard.thread.ThreadRouter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.bukkit.command.CommandSender;

public class DebugCommand implements Subcommand {
    private final ZellysGuard plugin;
    private final DebugSuite suite;
    private final E2ECommand e2e;

    public DebugCommand(ZellysGuard plugin, DebugSuite suite) {
        this.plugin = plugin;
        this.suite = suite;
        this.e2e = E2ECommand.enabled() ? new E2ECommand(plugin) : null;
    }

    @Override
    public String name() {
        return "debug";
    }

    @Override
    public List<String> aliases() {
        return List.of();
    }

    @Override
    public Permissions permission() {
        return Permissions.ADMIN_T3;
    }

    @Override
    public boolean playerOnly() {
        return false;
    }

    @Override
    public void run(CommandSender sender, String[] args) {
        if (e2e != null && args.length > 0 && "e2e".equalsIgnoreCase(args[0])) {
            e2e.run(sender, java.util.Arrays.copyOfRange(args, 1, args.length));
            return;
        }
        Optional<String> group = Optional.empty();
        if (args.length > 0) {
            if ("run".equalsIgnoreCase(args[0])) {
                group = args.length > 1 ? Optional.of(args[1]) : Optional.empty();
            } else {
                group = Optional.of(args[0]);
            }
        }
        Optional<String> target = group;
        if (plugin.getServer().isPrimaryThread() || plugin.getServer().isGlobalTickThread()) {
            suite.run(sender, target);
        } else {
            ThreadRouter.global(plugin, () -> suite.run(sender, target));
        }
    }

    @Override
    public List<String> complete(CommandSender sender, String[] args) {
        if (args.length == 1) {
            List<String> suggestions = new ArrayList<>();
            suggestions.add("run");
            suggestions.addAll(suite.groupIds());
            if (e2e != null) {
                suggestions.add("e2e");
            }
            return suggestions.stream().filter(s -> s.startsWith(args[0].toLowerCase())).toList();
        }
        if (args.length == 2 && "run".equalsIgnoreCase(args[0])) {
            return suite.groupIds().stream().filter(s -> s.startsWith(args[1].toLowerCase())).toList();
        }
        return List.of();
    }
}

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

import dev.zellys.guard.Permissions;
import org.bukkit.command.CommandSender;
import java.util.List;

public interface Subcommand {
    String name();
    default List<String> aliases() { return List.of(); }
    Permissions permission();
    boolean playerOnly();
    void run(CommandSender sender, String[] args);
    default List<String> complete(CommandSender sender, String[] args) { return List.of(); }
    default List<String> tab(CommandSender sender, String[] args) { return complete(sender, args); }
}


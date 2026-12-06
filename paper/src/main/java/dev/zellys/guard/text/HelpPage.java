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
package dev.zellys.guard.text;

import dev.zellys.guard.common.palette.GuardPalette;
import dev.zellys.guard.common.translation.Translator;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import org.bukkit.command.CommandSender;

public final class HelpPage {
    public record Row(String command, String description, String example) {
        public Row(String command, String description) {
            this(command, description, null);
        }
    }

    private HelpPage() {
    }

    public static void send(CommandSender sender, Translator t, String titleKey, String hintKey, List<Row> rows) {
        sender.sendMessage(Messages.prefixed(Component.text(t.raw(titleKey), Messages.role("accent", GuardPalette.INFO))));
        for (Row row : rows) {
            sender.sendMessage(line(row));
        }
        sender.sendMessage(Component.text("  " + t.raw(hintKey), Messages.color(Messages.Tone.HINT)));
    }

    public static Component line(Row row) {
        String command = row.command();
        String suggest = command.endsWith(" ") ? command : command + " ";
        return Component.text("  " + command, Messages.role("highlight", GuardPalette.HIGHLIGHT))
            .append(Component.text(" - ", Messages.color(Messages.Tone.HINT)))
            .append(Component.text(row.description(), Messages.color(Messages.Tone.INFO)))
            .clickEvent(ClickEvent.suggestCommand(suggest))
            .hoverEvent(HoverEvent.showText(Component.text(row.example() == null ? command : row.example(), Messages.color(Messages.Tone.HINT))));
    }
}

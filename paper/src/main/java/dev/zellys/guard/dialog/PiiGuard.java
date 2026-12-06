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
package dev.zellys.guard.dialog;

import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.text.Messages;
import dev.zellys.guard.text.PiiFilter;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** Warning line and e-mail/phone filter for the free-text boxes players fill in (names, welcome and farewell texts). */
public final class PiiGuard {
    private PiiGuard() {}

    /** The body with the personal-data warning added, when {@code privacy.pii.warn} is on. */
    public static @NotNull List<DialogBodyEntry> withWarning(@NotNull ZellysGuard plugin, @NotNull List<DialogBodyEntry> body) {
        if (plugin.guardConfig() == null || !plugin.guardConfig().flagAt("privacy.pii.warn", true)) {
            return body;
        }
        List<DialogBodyEntry> all = new ArrayList<>(body);
        all.add(DialogBodyEntry.text(Component.text(GuardDialogStyles.stripColor(plugin.translator().get(TranslationKey.PRIVACY_WARNING)),
            GuardDialogStyles.PASTEL_CORAL)));
        return all;
    }

    /**
     * The command-side check, for text typed as a command argument: the text to store (masked when the mode is mask),
     * or {@code null} when it was blocked (the sender is told why). The console is not screened.
     */
    public static String screen(@NotNull ZellysGuard plugin, @NotNull org.bukkit.command.CommandSender sender, String raw) {
        if (raw == null || !(sender instanceof Player)) {
            return raw;
        }
        PiiFilter.Mode mode = PiiFilter.Mode.parse(plugin.guardConfig() == null ? null : plugin.guardConfig().textAt("privacy.pii.mode", "block"));
        int digits = plugin.guardConfig() == null ? 7 : plugin.guardConfig().intAt("privacy.pii.min_phone_digits", 7);
        PiiFilter.Result result = PiiFilter.check(raw, mode, digits);
        if (!result.found()) {
            return raw;
        }
        if (mode == PiiFilter.Mode.MASK) {
            Messages.send(sender, plugin.translator(), Messages.Tone.WARNING, TranslationKey.PRIVACY_MASKED);
            return result.text();
        }
        Messages.send(sender, plugin.translator(), Messages.Tone.WARNING, TranslationKey.PRIVACY_BLOCKED);
        return null;
    }

    /** Blocks (asks again) or masks e-mail and phone patterns before {@code onSubmit}; the typed text is never logged. */
    public static @NotNull Consumer<String> guard(@NotNull ZellysGuard plugin, @NotNull Player player,
                                                  @NotNull Consumer<String> onSubmit, @NotNull Runnable reopen) {
        return raw -> {
            PiiFilter.Mode mode = PiiFilter.Mode.parse(plugin.guardConfig() == null ? null : plugin.guardConfig().textAt("privacy.pii.mode", "block"));
            int digits = plugin.guardConfig() == null ? 7 : plugin.guardConfig().intAt("privacy.pii.min_phone_digits", 7);
            PiiFilter.Result result = PiiFilter.check(raw, mode, digits);
            if (!result.found()) {
                onSubmit.accept(raw);
            } else if (mode == PiiFilter.Mode.MASK) {
                Messages.send(player, plugin.translator(), Messages.Tone.WARNING, TranslationKey.PRIVACY_MASKED);
                onSubmit.accept(result.text());
            } else {
                Messages.send(player, plugin.translator(), Messages.Tone.WARNING, TranslationKey.PRIVACY_BLOCKED);
                reopen.run();
            }
        };
    }
}

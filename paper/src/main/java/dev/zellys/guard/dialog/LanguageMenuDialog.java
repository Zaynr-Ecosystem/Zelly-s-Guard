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

import dev.zellys.guard.text.ConsoleLines;
import dev.zellys.guard.text.Messages;
import dev.zellys.guard.Permissions;
import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.common.translation.Translator;
import dev.zellys.guard.link.NexusLink;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public final class LanguageMenuDialog {
    private LanguageMenuDialog() {}

    public static void show(@NotNull ZellysGuard plugin, @NotNull Player player) {
        show(plugin, player, DialogOrigin.NONE);
    }

    public static void show(@NotNull ZellysGuard plugin, @NotNull Player player, @NotNull DialogOrigin backOrigin) {
        if (!Permissions.ADMIN.has(player, plugin)) {
            Messages.send(player, plugin.translator(), TranslationKey.CMD_NO_PERMISSION);
            return;
        }
        DialogBridge bridge = DialogBridgeFactory.getBridge(plugin, player);
        if (bridge == null) {
            DialogUnavailable.notify(plugin, player);
            return;
        }

        Translator t = plugin.translator();
        Component title = Component.text(
            GuardDialogStyles.stripColor(t.get(TranslationKey.LANG_TITLE)),
            GuardDialogStyles.PASTEL_GOLD,
            TextDecoration.BOLD
        );

        String active = t.language();
        List<DialogBodyEntry> body = new ArrayList<>(List.of(
            DialogChrome.breadcrumb(t, TranslationKey.HUB_ADMIN_TITLE, TranslationKey.HUB_LANGUAGES),
            DialogBodyEntry.icon(org.bukkit.Material.BOOK, Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.LANG_ACTIVE, active)), GuardDialogStyles.SOFT_GRAY))
        ));
        if (NexusLink.followingLanguage(plugin)) {
            body.add(DialogBodyEntry.icon(org.bukkit.Material.COMPASS, Component.text(
                    GuardDialogStyles.stripColor(t.get(TranslationKey.LANG_FOLLOWING)), GuardDialogStyles.PASTEL_GOLD)));
        }

        List<DialogButton> actions = new ArrayList<>();
        for (String code : available(plugin)) {
            boolean en = "en".equals(code);
            boolean es = "es".equals(code);
            String label = en ? t.get(TranslationKey.LANG_OPTION_EN) : es ? t.get(TranslationKey.LANG_OPTION_ES) : code.toUpperCase(java.util.Locale.ROOT);
            String tip = en ? t.get(TranslationKey.LANG_OPTION_EN_TIP) : es ? t.get(TranslationKey.LANG_OPTION_ES_TIP) : t.get(TranslationKey.LANG_OPTION_OTHER_TIP, code);
            actions.add(new DialogButton(
                "lang_" + code,
                Component.text(GuardDialogStyles.stripColor(label), code.equalsIgnoreCase(active) ? GuardDialogStyles.PASTEL_MINT : GuardDialogStyles.GOLD_ACCENT),
                Component.text(GuardDialogStyles.stripColor(tip), GuardDialogStyles.DARK_GRAY),
                p -> selectLanguage(plugin, p, code, backOrigin)
            ));
        }

        DialogButton exit = DialogNavigation.backButton(plugin, backOrigin, null);

        bridge.showMultiAction(player, title, body, actions, exit, 2);
    }

    /** Language codes with a translations file: the two built in plus any {@code lang/translations_<code>.yml} an admin added. */
    public static @NotNull List<String> available(@NotNull ZellysGuard plugin) {
        return availableIn(new File(plugin.getDataFolder(), "lang"));
    }

    public static @NotNull List<String> availableIn(@NotNull File dir) {
        java.util.TreeSet<String> codes = new java.util.TreeSet<>(List.of("en", "es"));
        File[] files = dir.listFiles((d, n) -> n.startsWith("translations_") && n.endsWith(".yml"));
        if (files != null) {
            for (File f : files) {
                String code = f.getName().substring("translations_".length(), f.getName().length() - ".yml".length()).toLowerCase(java.util.Locale.ROOT);
                if (code.matches("[a-z]{2,3}(_[a-z]{2})?")) {
                    codes.add(code);
                }
            }
        }
        return new ArrayList<>(codes);
    }

    private static void selectLanguage(ZellysGuard plugin, Player player, String lang, DialogOrigin backOrigin) {
        if (!Permissions.ADMIN.has(player, plugin)) {
            Messages.send(player, plugin.translator(), TranslationKey.CMD_NO_PERMISSION);
            return;
        }
        select(plugin, player, lang);
        show(plugin, player, backOrigin);
    }

    public static void select(@NotNull ZellysGuard plugin, @NotNull CommandSender sender, @NotNull String lang) {
        boolean wasFollowing = NexusLink.followingLanguage(plugin);
        applyLanguage(plugin, lang, wasFollowing);
        Messages.send(sender, plugin.translator(), TranslationKey.LANG_ACTIVE, lang);
        if (wasFollowing) {
            Messages.send(sender, plugin.translator(), Messages.Tone.WARNING, TranslationKey.LANG_FOLLOW_OFF);
        }
    }

    static void applyLanguage(@NotNull ZellysGuard plugin, @NotNull String lang, boolean stopFollowing) {
        File cfgFile = new File(plugin.getDataFolder(), "config.yml");
        if (cfgFile.exists()) {
            try {
                YamlConfiguration yaml = YamlConfiguration.loadConfiguration(cfgFile);
                yaml.set("language_file", lang);
                if (stopFollowing) {
                    yaml.set("nexus.follow_language", false);
                }
                yaml.save(cfgFile);
            } catch (IOException e) { plugin.getLogger().warning(ConsoleLines.of(plugin, TranslationKey.CONSOLE_SAVE_FAILED, cfgFile.getName(), e.getMessage())); }
        }
        plugin.reloadAll();
    }
}

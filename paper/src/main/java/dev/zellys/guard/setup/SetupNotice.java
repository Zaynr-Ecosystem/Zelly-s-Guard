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
package dev.zellys.guard.setup;

import dev.zellys.guard.text.ConsoleLines;
import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.common.palette.GuardPalette;
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.common.translation.Translator;
import dev.zellys.guard.config.RecommendedService;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.entity.Player;

public final class SetupNotice {
    private static final String RULE = "-".repeat(48);
    private static final String RECOMMENDED_COMMAND = "/zg recommended all";
    private static final String DOCS_URL = "https://zaynr-ecosystem.github.io/guard/";
    private static volatile boolean pending;
    private static volatile int disabledModules;

    private SetupNotice() {
    }

    public static void refresh(ZellysGuard plugin) {
        List<String> disabled = RecommendedService.disabledModulesAll(plugin);
        disabledModules = disabled.size();
        pending = RecommendedService.setupPending(plugin);
    }

    private static java.io.File flagFile(ZellysGuard plugin) {
        return new java.io.File(new java.io.File(plugin.getDataFolder(), "data"), "setup-guide.yml");
    }

    /** True once the guide was shown to {@code who} ("console" or "admin"): it appears on the first start only. */
    public static boolean seen(ZellysGuard plugin, String who) {
        return org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(flagFile(plugin)).getBoolean(who, false);
    }

    public static void markSeen(ZellysGuard plugin, String who) {
        java.io.File file = flagFile(plugin);
        org.bukkit.configuration.file.YamlConfiguration yaml = org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(file);
        yaml.set(who, true);
        try {
            dev.zellys.guard.storage.Dirs.ensure(file.getParentFile());
            yaml.save(file);
        } catch (java.io.IOException e) {
            plugin.getLogger().warning(ConsoleLines.of(plugin, TranslationKey.CONSOLE_SAVE_FAILED, file.getName(), e.getMessage()));
        }
    }

    public static boolean pending() {
        return pending;
    }

    public static int disabledModules() {
        return disabledModules;
    }

    public static void printBanner(ZellysGuard plugin) {
        if (!pending || seen(plugin, "console")) {
            return;
        }
        markSeen(plugin, "console");
        if (plugin.getServer().getPluginManager().isPluginEnabled("ZellysNexus")) {
            return;
        }
        Translator translator = plugin.translator();
        var logger = plugin.getLogger();
        logger.info(RULE);
        logger.info("   " + translator.get(TranslationKey.SETUP_GUIDE_TITLE));
        logger.info("   1. " + translator.get(TranslationKey.SETUP_GUIDE_STEP_1, disabledModules));
        logger.info("   2. " + translator.get(TranslationKey.SETUP_GUIDE_STEP_2));
        logger.info("   3. " + translator.get(TranslationKey.SETUP_GUIDE_STEP_3) + " " + RECOMMENDED_COMMAND);
        logger.info("   4. " + translator.get(TranslationKey.SETUP_GUIDE_STEP_4) + " " + DOCS_URL);
        logger.info(RULE);
    }

    public static void sendGuide(Player player, Translator translator) {
        player.sendMessage(rule());
        player.sendMessage(Component.text("   " + translator.get(TranslationKey.SETUP_GUIDE_TITLE),
                TextColor.color(GuardPalette.PASTEL_YELLOW), TextDecoration.BOLD));
        player.sendMessage(step(translator, 1, TranslationKey.SETUP_GUIDE_STEP_1, disabledModules));
        player.sendMessage(step(translator, 2, TranslationKey.SETUP_GUIDE_STEP_2));
        player.sendMessage(commandStep(translator, 3, TranslationKey.SETUP_GUIDE_STEP_3, RECOMMENDED_COMMAND));
        player.sendMessage(linkStep(translator, 4, TranslationKey.SETUP_GUIDE_STEP_4, DOCS_URL));
        player.sendMessage(rule());
    }

    private static Component rule() {
        return Component.text(RULE, TextColor.color(GuardPalette.KEY_GRAY));
    }

    private static Component step(Translator translator, int number, TranslationKey key, Object... args) {
        return Component.empty()
                .append(number(number))
                .append(Component.text(translator.get(key, args), TextColor.color(GuardPalette.TEXT_WHITE)));
    }

    private static Component commandStep(Translator translator, int number, TranslationKey key, String command) {
        return Component.empty()
                .append(number(number))
                .append(Component.text(translator.get(key), TextColor.color(GuardPalette.TEXT_WHITE)))
                .append(Component.space())
                .append(Component.text(command, TextColor.color(GuardPalette.PASTEL_MINT))
                        .clickEvent(ClickEvent.runCommand(command))
                        .hoverEvent(HoverEvent.showText(Component.text(
                                translator.get(TranslationKey.SETUP_GUIDE_CLICK), TextColor.color(GuardPalette.HINT_GRAY)))));
    }

    private static Component linkStep(Translator translator, int number, TranslationKey key, String url) {
        return Component.empty()
                .append(number(number))
                .append(Component.text(translator.get(key), TextColor.color(GuardPalette.TEXT_WHITE)))
                .append(Component.space())
                .append(Component.text(url, TextColor.color(GuardPalette.PASTEL_MINT))
                        .clickEvent(ClickEvent.openUrl(url))
                        .hoverEvent(HoverEvent.showText(Component.text(
                                translator.get(TranslationKey.SETUP_GUIDE_OPEN), TextColor.color(GuardPalette.HINT_GRAY)))));
    }

    private static Component number(int number) {
        return Component.text("   " + number + ". ", TextColor.color(GuardPalette.WARM_GOLD));
    }
}

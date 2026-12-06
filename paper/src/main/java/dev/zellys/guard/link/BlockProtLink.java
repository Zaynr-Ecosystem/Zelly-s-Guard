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
package dev.zellys.guard.link;

import dev.zellys.guard.text.Messages;
import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.common.translation.Translator;
import java.io.File;
import java.util.function.BooleanSupplier;
import java.util.logging.Logger;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;

public final class BlockProtLink {
    public enum State { ABSENT, DISABLED, MENUS_OFF, READY }

    static final String[] PLUGIN_NAMES = {"BlockProtReloaded", "BlockProt"};
    static final String USER_PERMISSION = "blockprot.user";
    static final String ADMIN_PERMISSION = "blockprot.user.admin";
    static final String[] ADMIN_TIER_PERMISSIONS = {
        "blockprot.user.admin.t1", "blockprot.user.admin.t2",
        "blockprot.user.admin.t3", "blockprot.user.admin.owner",
        "blockprot.user.admin.custom"
    };
    static final String USER_COMMAND = "bp user";
    static final String ADMIN_COMMAND = "bp admin";

    private final PluginManager pluginManager;
    private final Translator translator;
    private final BooleanSupplier recommendation;

    public BlockProtLink(PluginManager pluginManager, Translator translator, BooleanSupplier recommendation) {
        this.pluginManager = pluginManager;
        this.translator = translator;
        this.recommendation = recommendation;
    }

    public static BlockProtLink of(ZellysGuard plugin) {
        return new BlockProtLink(
            plugin.getServer().getPluginManager(),
            plugin.translator(),
            () -> plugin.guardConfig() != null && plugin.guardConfig().blockprotRecommendation()
        );
    }

    public static void warnIfMenusOff(PluginManager pluginManager, Translator translator, Logger logger) {
        if (pluginManager == null || translator == null || logger == null) {
            return;
        }
        if (new BlockProtLink(pluginManager, translator, () -> false).state() == State.MENUS_OFF) {
            logger.info(translator.get(TranslationKey.LOCK_BLOCKPROT_MENUS_DISABLED));
        }
    }

    public Plugin resolve() {
        for (String name : PLUGIN_NAMES) {
            Plugin p = pluginManager.getPlugin(name);
            if (p != null) {
                return p;
            }
        }
        return null;
    }

    public State state() {
        Plugin bp = resolve();
        if (bp == null) {
            return State.ABSENT;
        }
        if (!bp.isEnabled()) {
            return State.DISABLED;
        }
        if (!readBoolean(bp, "use_menus", false)) {
            return State.MENUS_OFF;
        }
        return State.READY;
    }

    public boolean isInstalled() {
        return resolve() != null;
    }

    public boolean isAvailable() {
        return state() == State.READY;
    }

    public boolean shouldShowEntry() {
        return isInstalled() || (recommendation != null && recommendation.getAsBoolean());
    }

    public boolean canOpenUserMenu(Player p) {
        return state() == State.READY && p.hasPermission(USER_PERMISSION);
    }

    public boolean canOpenAdminMenu(Player p) {
        Plugin bp = resolve();
        return state() == State.READY && isAdmin(p, bp);
    }

    public boolean openUserMenu(Player p) {
        Plugin bp = resolve();
        if (bp == null) {
            boolean rec = recommendation != null && recommendation.getAsBoolean();
            Messages.send(p, translator, rec ? TranslationKey.LOCK_BLOCKPROT_RECOMMENDED : TranslationKey.LOCK_BLOCKPROT_MISSING);
            return false;
        }
        if (!bp.isEnabled()) {
            Messages.send(p, translator, TranslationKey.LOCK_BLOCKPROT_DISABLED);
            return false;
        }
        if (!readBoolean(bp, "use_menus", false)) {
            // A player cannot edit the config: tell them the commands that work instead.
            Messages.send(p, translator, isAdmin(p, bp)
                    ? TranslationKey.LOCK_BLOCKPROT_MENUS_DISABLED
                    : TranslationKey.LOCK_BLOCKPROT_USE_COMMANDS);
            return false;
        }
        if (!p.hasPermission(USER_PERMISSION)) {
            Messages.send(p, translator, TranslationKey.CMD_NO_PERMISSION);
            return false;
        }
        p.performCommand(USER_COMMAND);
        return true;
    }

    public boolean openAdminMenu(Player p) {
        Plugin bp = resolve();
        if (bp == null) {
            boolean rec = recommendation != null && recommendation.getAsBoolean();
            Messages.send(p, translator, rec ? TranslationKey.LOCK_BLOCKPROT_RECOMMENDED : TranslationKey.LOCK_BLOCKPROT_MISSING);
            return false;
        }
        if (!bp.isEnabled()) {
            Messages.send(p, translator, TranslationKey.LOCK_BLOCKPROT_DISABLED);
            return false;
        }
        if (!readBoolean(bp, "use_menus", false)) {
            Messages.send(p, translator, TranslationKey.LOCK_BLOCKPROT_MENUS_DISABLED);
            return false;
        }
        if (!isAdmin(p, bp)) {
            Messages.send(p, translator, TranslationKey.CMD_NO_PERMISSION);
            return false;
        }
        p.performCommand(ADMIN_COMMAND);
        return true;
    }

    private boolean isAdmin(Player p, Plugin bp) {
        if (p.hasPermission(ADMIN_PERMISSION)) {
            return true;
        }
        if (bp != null && readBoolean(bp, "admin_tiers.enabled", false)) {
            for (String perm : ADMIN_TIER_PERMISSIONS) {
                if (p.hasPermission(perm)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean readBoolean(Plugin bp, String path, boolean fallback) {
        try {
            File cfg = new File(bp.getDataFolder(), "config.yml");
            if (!cfg.exists()) {
                return fallback;
            }
            return YamlConfiguration.loadConfiguration(cfg).getBoolean(path, fallback);
        } catch (Exception ignored) {
            return fallback;
        }
    }
}

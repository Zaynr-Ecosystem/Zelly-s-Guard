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

import dev.zellys.guard.text.ConsoleLines;
import dev.zellys.guard.text.Messages;
import dev.zellys.guard.Permissions;
import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.common.translation.Translator;
import dev.zellys.guard.config.GuardConfig;
import dev.zellys.guard.dialog.DialogOrigin;
import dev.zellys.guard.dialog.UserMenuDialog;
import dev.zellys.guard.dialog.impl.ModDialogBridge;
import dev.zellys.nexus.api.NexusApi;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

public class NexusLink {
    private static final String MOD_MENU_PREFIX = "gd-";
    private static NexusApi cachedApi;

    public static boolean present() {
        return cachedApi != null || (Bukkit.getServer() != null && Bukkit.getPluginManager().getPlugin("ZellysNexus") != null);
    }

    public static void registerModBridge(ZellysGuard plugin) {
        if (plugin == null) {
            return;
        }
        NexusApi api = loadApi(plugin);
        if (api != null) {
            cachedApi = api;
            registerModBridge(plugin, api);
        }
    }

    public static void registerModBridge(ZellysGuard plugin, NexusApi api) {
        if (plugin == null || api == null) {
            return;
        }
        api.registerModMenuHandler(
                MOD_MENU_PREFIX,
                (p, data) -> ModDialogBridge.onAction(plugin, p, data),
                ModDialogBridge::onClose);
    }

    public static boolean detect(ZellysGuard plugin, Translator translator) {
        NexusApi api = loadApi(plugin);
        if (api == null) {
            return false;
        }

        try {
            cachedApi = api;
            registerModBridge(plugin, api);
            if (plugin == null || plugin.guardConfig() == null || plugin.guardConfig().integrateNexusCommandAndMenu()) {
                api.registerMenuEntry(plugin, "zellys_guard", Material.SHIELD,
                        p -> Component.text("Zelly's Guard"),
                        p -> {
                            MenuOriginLink.mark(p, "zn");
                            UserMenuDialog.show(plugin, p, DialogOrigin.NONE);
                        });
                api.registerSubcommand(
                        plugin,
                        "guard",
                        Permissions.USER.node(),
                        (sender, args) -> {
                            if (plugin != null && plugin.guardCommand() != null) {
                                plugin.guardCommand().onCommand(sender, args);
                            }
                        },
                        (sender, args) -> plugin != null && plugin.guardCommand() != null
                                ? plugin.guardCommand().complete(sender, args)
                                : List.of());
            }

            if (plugin != null && plugin.getLogger() != null && translator != null) {
                plugin.getLogger().info(translator.get(TranslationKey.LINK_NEXUS_FOUND));
            }
            return true;
        } catch (LinkageError | RuntimeException failure) {
            dev.zellys.guard.link.ApiDrift.record("NexusLink.detect", failure);
            if (plugin != null && plugin.getLogger() != null) {
                plugin.getLogger().warning(ConsoleLines.of(plugin, TranslationKey.CONSOLE_NEXUS_LINK_FAILED, failure.getMessage()));
            }
            return false;
        }
    }

    private static NexusApi loadApi(ZellysGuard plugin) {
        try {
            org.bukkit.Server server = plugin != null ? plugin.getServer() : null;
            if (server == null) {
                server = Bukkit.getServer();
            }
            if (server != null && server.getPluginManager() != null) {
                Plugin nexusPlugin = server.getPluginManager().getPlugin("ZellysNexus");
                if (nexusPlugin == null || !nexusPlugin.isEnabled()) {
                    return null;
                }
                if (server.getServicesManager() != null) {
                    NexusApi loaded = server.getServicesManager().load(NexusApi.class);
                    if (loaded != null) {
                        return loaded;
                    }
                }
            }
        } catch (LinkageError | RuntimeException failure) {
            dev.zellys.guard.link.ApiDrift.record("NexusLink.loadApi", failure);
            return cachedApi;
        }
        return cachedApi;
    }

    public static NexusApi api() {
        return cachedApi;
    }

    public static void setApiForTest(NexusApi api) {
        cachedApi = api;
    }

    public static void notifyAuthRequired(ZellysGuard plugin, Player player) {
        if (player != null && plugin != null && plugin.translator() != null) {
            Messages.send(player, plugin.translator(), TranslationKey.CMD_AUTH_REQUIRED);
        }
    }

    public static boolean isAuthenticated(java.util.UUID playerId) {
        NexusApi api = cachedApi;
        return api == null || playerId == null || api.isAuthenticated(playerId);
    }

    public static boolean isAuthWorld(org.bukkit.World world) {
        NexusApi api = cachedApi;
        return api != null && world != null && api.isAuthWorld(world.getName());
    }

    public static boolean shouldSkipAuth(org.bukkit.entity.Player player) {
        if (player == null) {
            return false;
        }
        NexusApi api = cachedApi;
        if (api == null) {
            return false;
        }
        if (player.getWorld() != null && api.isAuthWorld(player.getWorld().getName())) {
            return true;
        }
        return !api.isAuthenticated(player.getUniqueId());
    }

    public static String language(ZellysGuard plugin, GuardConfig config, Path langDir) {
        NexusApi api = loadApi(plugin);
        if (api == null || !config.followNexusLanguage()) {
            return config.language();
        }
        String nexus = api.language();
        if (nexus == null) {
            return config.language();
        }
        String code = nexus.trim().toLowerCase(Locale.ROOT);
        boolean known = code.matches("[a-z0-9_-]+") && (Translator.bundled(code).containsKey(TranslationKey.LANG_TITLE.key())
                || Files.exists(langDir.resolve("translations_" + code + ".yml")));
        return known ? code : config.language();
    }

    public static boolean followingLanguage(ZellysGuard plugin) {
        return plugin != null && plugin.guardConfig() != null && plugin.guardConfig().followNexusLanguage()
                && loadApi(plugin) != null;
    }

    public static boolean prefersModMenus(Player player) {
        if (player == null) {
            return false;
        }
        NexusApi api = cachedApi;
        return api != null && api.prefersModMenus(player.getUniqueId());
    }

    public static void openModDialog(Player player, String payloadType, String jsonData) {
        NexusApi api = cachedApi;
        if (api != null && player != null && payloadType != null && jsonData != null) {
            api.openModDialog(player, payloadType, jsonData);
        }
    }

    public static void clearWorldProfileCache(ZellysGuard plugin) {
        if (plugin == null || plugin.getServer() == null) {
            return;
        }
        var services = plugin.getServer().getServicesManager();
        for (Class<?> serviceClass : services.getKnownServices()) {
            if ("dev.zellys.nexus.world.WorldProfileService".equals(serviceClass.getName())) {
                var reg = services.getRegistration(serviceClass);
                if (reg != null) {
                    invokeClearCache(reg.getProvider(), plugin);
                }
                return;
            }
        }
    }

    public static boolean invokeClearCache(Object provider, ZellysGuard plugin) {
        if (provider == null) {
            return false;
        }
        try {
            provider.getClass().getMethod("clearCache").invoke(provider);
            return true;
        } catch (ReflectiveOperationException ex) {
            if (plugin != null) {
                plugin.getLogger().finest("Unable to clear Nexus WorldProfileService cache: " + ex.getMessage());
            }
            return false;
        }
    }
}

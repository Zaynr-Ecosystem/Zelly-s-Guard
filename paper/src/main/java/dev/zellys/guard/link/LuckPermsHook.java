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

import dev.zellys.guard.ZellysGuard;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.RegisteredServiceProvider;

public final class LuckPermsHook {

    private static Object luckPermsApi;
    private static MethodHandle getUserManager;
    private static MethodHandle getUser;
    private static MethodHandle getCachedData;
    private static MethodHandle getMetaData;
    private static MethodHandle getMetaValue;
    private static MethodHandle getPrimaryGroup;
    private static boolean initialized = false;

    private LuckPermsHook() {}

    public static synchronized void init(ZellysGuard plugin) {
        if (initialized) return;
        initialized = true;

        if (Bukkit.getPluginManager().getPlugin("LuckPerms") == null) {
            return;
        }

        try {
            Class<?> lpClass = Class.forName("net.luckperms.api.LuckPerms");
            RegisteredServiceProvider<?> provider = Bukkit.getServicesManager().getRegistration(lpClass);
            if (provider == null) {
                return;
            }
            luckPermsApi = provider.getProvider();
            if (luckPermsApi == null) {
                return;
            }

            MethodHandles.Lookup lookup = MethodHandles.publicLookup();
            getUserManager = lookup.findVirtual(lpClass, "getUserManager", MethodType.methodType(Class.forName("net.luckperms.api.model.user.UserManager")));

            Class<?> userManagerClass = Class.forName("net.luckperms.api.model.user.UserManager");
            Class<?> userClass = Class.forName("net.luckperms.api.model.user.User");
            getUser = lookup.findVirtual(userManagerClass, "getUser", MethodType.methodType(userClass, java.util.UUID.class));

            Class<?> cachedDataClass = Class.forName("net.luckperms.api.cacheddata.CachedDataManager");
            getCachedData = lookup.findVirtual(userClass, "getCachedData", MethodType.methodType(cachedDataClass));

            Class<?> metaDataClass = Class.forName("net.luckperms.api.cacheddata.CachedMetaData");
            getMetaData = lookup.findVirtual(cachedDataClass, "getMetaData", MethodType.methodType(metaDataClass));

            getMetaValue = lookup.findVirtual(metaDataClass, "getMetaValue", MethodType.methodType(String.class, String.class));
            getPrimaryGroup = lookup.findVirtual(userClass, "getPrimaryGroup", MethodType.methodType(String.class));

            registerRegionContext(plugin);
        } catch (Throwable failure) {
            dev.zellys.guard.link.ApiDrift.record("LuckPermsHook.init", failure);
            luckPermsApi = null;
        }
    }

    private static void registerRegionContext(ZellysGuard plugin) {
        if (luckPermsApi == null || plugin == null) return;
        try {
            Class<?> contextManagerClass = Class.forName("net.luckperms.api.context.ContextManager");
            java.lang.reflect.Method getContextManager = luckPermsApi.getClass().getMethod("getContextManager");
            Object contextManager = getContextManager.invoke(luckPermsApi);
            if (contextManager == null) return;

            Class<?> contextCalculatorClass = Class.forName("net.luckperms.api.context.ContextCalculator");
            Class<?> contextConsumerClass = Class.forName("net.luckperms.api.context.ContextConsumer");
            java.lang.reflect.Method acceptMethod = contextConsumerClass.getMethod("accept", String.class, String.class);

            Object proxy = java.lang.reflect.Proxy.newProxyInstance(
                LuckPermsHook.class.getClassLoader(),
                new Class<?>[]{contextCalculatorClass},
                (p, method, args) -> {
                    if ("calculate".equals(method.getName()) && args.length >= 2) {
                        Object target = args[0];
                        Object consumer = args[1];
                        if (target instanceof Player player) {
                            plugin.modules().get("regions").ifPresent(mod -> {
                                if (mod instanceof dev.zellys.guard.region.RegionsModule rm && rm.manager() != null) {
                                    for (dev.zellys.guard.region.Region r : rm.manager().getRegionsAt(player.getLocation())) {
                                        if (r.name() != null) {
                                            try {
                                                acceptMethod.invoke(consumer, "guard:region", r.name().toLowerCase());
                                            } catch (Throwable failure) { dev.zellys.guard.link.ApiDrift.record("LuckPermsHook.registerRegionContext", failure); continue; }
                                        }
                                    }
                                }
                            });
                        }
                    }
                    return null;
                }
            );

            java.lang.reflect.Method registerCalculator = contextManagerClass.getMethod("registerCalculator", contextCalculatorClass);
            registerCalculator.invoke(contextManager, proxy);
        } catch (Throwable failure) { dev.zellys.guard.link.ApiDrift.record("LuckPermsHook.registerRegionContext", failure); return; }
    }

    public static boolean isAvailable() {
        return luckPermsApi != null;
    }

    public static int getMetaInt(Player player, String key, int def) {
        if (player == null || luckPermsApi == null || getUserManager == null) {
            return def;
        }
        try {
            Object userManager = getUserManager.invoke(luckPermsApi);
            if (userManager == null) return def;
            Object user = getUser.invoke(userManager, player.getUniqueId());
            if (user == null) return def;
            Object cachedData = getCachedData.invoke(user);
            if (cachedData == null) return def;
            Object metaData = getMetaData.invoke(cachedData);
            if (metaData == null) return def;
            String val = (String) getMetaValue.invoke(metaData, key);
            if (val != null) {
                return Integer.parseInt(val.trim());
            }
        } catch (Throwable failure) { dev.zellys.guard.link.ApiDrift.record("LuckPermsHook.getMetaInt", failure); return def; }
        return def;
    }

    public static String getPrimaryGroup(Player player) {
        if (player == null || luckPermsApi == null || getUserManager == null) {
            return "default";
        }
        try {
            Object userManager = getUserManager.invoke(luckPermsApi);
            if (userManager == null) return "default";
            Object user = getUser.invoke(userManager, player.getUniqueId());
            if (user == null) return "default";
            String group = (String) getPrimaryGroup.invoke(user);
            return group != null ? group : "default";
        } catch (Throwable failure) {
            dev.zellys.guard.link.ApiDrift.record("LuckPermsHook.getPrimaryGroup", failure);
            return "default";
        }
    }
}

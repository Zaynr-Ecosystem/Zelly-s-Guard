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
package dev.zellys.guard.update;

import dev.zellys.guard.BuildInfo;
import dev.zellys.guard.Permissions;
import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.common.update.UpdateChecker;
import dev.zellys.guard.common.update.UpdateNotices;
import dev.zellys.guard.config.ConfigFiles;
import dev.zellys.guard.module.GuardModule;
import dev.zellys.guard.text.Messages;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import java.io.File;
import java.util.concurrent.TimeUnit;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

/** Asks GitHub for newer releases and tells the console and joining admins. Never downloads anything. */
public final class UpdaterModule implements GuardModule, Listener {
    private final ZellysGuard plugin;
    private volatile UpdateChecker.UpdateResult available;
    private volatile boolean notifyAdmins;
    private final UpdateNotices notices = new UpdateNotices();
    private ScheduledTask task;

    public UpdaterModule(ZellysGuard plugin) {
        this.plugin = plugin;
    }

    @Override
    public String id() {
        return "updater";
    }

    @Override
    public void enable() {
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        reload();
    }

    @Override
    public void disable() {
        HandlerList.unregisterAll(this);
        cancel();
        available = null;
    }

    @Override
    public void reload() {
        cancel();
        available = null;
        if (!plugin.guardConfig().flagAt("network.update_checks", true)) {
            return;
        }
        YamlConfiguration config = YamlConfiguration.loadConfiguration(new File(plugin.getDataFolder(), ConfigFiles.moduleFile(id())));
        notifyAdmins = config.getBoolean("notify_admins", true);
        String repository = config.getString("repository", "Zaynr-Ecosystem/Zelly-s-Guard").trim();
        long period = Math.max(0, config.getInt("check_interval_hours", 24)) * 3600L;
        boolean onStart = config.getBoolean("check_on_start", true);
        if (period > 0) {
            task = plugin.getServer().getAsyncScheduler().runAtFixedRate(plugin, t -> check(repository),
                    onStart ? 1 : period, period, TimeUnit.SECONDS);
        } else if (onStart) {
            task = plugin.getServer().getAsyncScheduler().runNow(plugin, t -> check(repository));
        }
    }

    private void cancel() {
        if (task != null) {
            task.cancel();
            task = null;
        }
    }

    private void check(String repository) {
        String current = BuildInfo.load().version();
        UpdateChecker.UpdateResult result = UpdateChecker.check(current, repository, () -> UpdateChecker.githubTags(repository));
        boolean tell = notices.firstTime(result);
        switch (result.status()) {
            case UPDATE_AVAILABLE -> {
                available = result;
                if (tell) plugin.getLogger().info(plugin.translator().get(TranslationKey.UPDATE_AVAILABLE, result.latestVersion(), result.url()));
            }
            case NO_PUBLIC_RELEASES -> {
                available = null;
                if (tell) plugin.getLogger().info(plugin.translator().get(TranslationKey.UPDATE_NO_RELEASES, current));
            }
            case CHECK_FAILED -> {
                if (tell) plugin.getLogger().warning(plugin.translator().get(TranslationKey.UPDATE_CHECK_FAILED, result.url()));
            }
            case UP_TO_DATE -> {
                available = null;
                if (tell) plugin.getLogger().info(plugin.translator().get(TranslationKey.UPDATE_UPTODATE, current));
            }
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        UpdateChecker.UpdateResult result = available;
        if (notifyAdmins && result != null && event.getPlayer().hasPermission(Permissions.ADMIN.node())) {
            Messages.send(event.getPlayer(), plugin.translator(), TranslationKey.UPDATE_AVAILABLE, result.latestVersion(), result.url());
        }
    }
}

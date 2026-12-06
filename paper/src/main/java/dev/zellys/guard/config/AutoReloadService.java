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
package dev.zellys.guard.config;

import dev.zellys.guard.Permissions;
import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.common.translation.TranslationKey;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;
import java.util.stream.Stream;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

public final class AutoReloadService {

    private final ZellysGuard plugin;
    private final Map<Path, Long> lastTimestamps = new ConcurrentHashMap<>();
    private final AtomicBoolean reloading = new AtomicBoolean(false);
    private ScheduledTask task;

    public AutoReloadService(ZellysGuard plugin) {
        this.plugin = plugin;
    }

    public synchronized void start() {
        stop();
        GuardConfig.AutoReloadSettings settings = plugin.guardConfig() != null && plugin.guardConfig().autoReload() != null
                ? plugin.guardConfig().autoReload()
                : new GuardConfig.AutoReloadSettings();

        if (!settings.enabled()) {
            return;
        }

        snapshotFiles();
        long intervalSeconds = Math.max(1, settings.checkIntervalSeconds());
        this.task = Bukkit.getAsyncScheduler().runAtFixedRate(plugin, t -> checkChanges(), intervalSeconds, intervalSeconds, TimeUnit.SECONDS);
    }

    public synchronized void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
    }

    private List<Path> collectWatchFiles() {
        return collectWatchFiles(plugin.getDataFolder(), plugin.getLogger());
    }

    public static List<Path> collectWatchFiles(File dataDir, java.util.logging.Logger logger) {
        List<Path> files = new ArrayList<>();
        if (dataDir == null || !dataDir.exists()) {
            return files;
        }

        Path rootConfig = dataDir.toPath().resolve("config.yml");
        if (Files.exists(rootConfig)) {
            files.add(rootConfig);
        }

        Path modulesDir = dataDir.toPath().resolve("modules");
        if (Files.isDirectory(modulesDir)) {
            try (Stream<Path> stream = Files.walk(modulesDir, 4)) {
                stream.filter(Files::isRegularFile)
                        .filter(p -> p.getFileName().toString().equals("config.yml"))
                        .forEach(files::add);
            } catch (IOException e) {
                if (logger != null) {
                    logger.log(Level.WARNING, "Error scanning modules directory for auto-reload", e);
                }
            }
        }

        Path langDir = dataDir.toPath().resolve("lang");
        if (Files.isDirectory(langDir)) {
            try (Stream<Path> stream = Files.walk(langDir, 2)) {
                stream.filter(Files::isRegularFile)
                        .filter(p -> p.getFileName().toString().startsWith("translations_") && p.getFileName().toString().endsWith(".yml"))
                        .forEach(files::add);
            } catch (IOException e) {
                if (logger != null) {
                    logger.log(Level.WARNING, "Error scanning lang directory for auto-reload", e);
                }
            }
        }

        return files;
    }

    private void snapshotFiles() {
        lastTimestamps.clear();
        for (Path p : collectWatchFiles()) {
            try {
                lastTimestamps.put(p, Files.getLastModifiedTime(p).toMillis());
            } catch (IOException e) {
                plugin.getLogger().log(Level.FINE, "Could not read modified time for " + p, e);
            }
        }
    }

    private void checkChanges() {
        if (reloading.get()) {
            return;
        }

        boolean changed = false;
        Map<Path, Long> current = new ConcurrentHashMap<>();
        List<Path> files = collectWatchFiles();
        for (Path p : files) {
            try {
                long mtime = Files.getLastModifiedTime(p).toMillis();
                current.put(p, mtime);
                Long prev = lastTimestamps.get(p);
                if (prev == null || mtime > prev) {
                    changed = true;
                }
            } catch (IOException e) {
                plugin.getLogger().log(Level.FINE, "Could not check file for auto-reload: " + p, e);
            }
        }

        if (changed || current.size() != lastTimestamps.size()) {
            lastTimestamps.clear();
            lastTimestamps.putAll(current);
            if (reloading.compareAndSet(false, true)) {
                dev.zellys.guard.thread.ThreadRouter.global(plugin, () -> {
                    try {
                        long took = plugin.reloadAll();
                        GuardConfig.AutoReloadSettings settings = plugin.guardConfig() != null ? plugin.guardConfig().autoReload() : null;
                        if (settings != null && settings.notifyAdmins()) {
                            plugin.getLogger().info(dev.zellys.guard.text.ConsoleLines.of(plugin, TranslationKey.CONSOLE_AUTO_RELOAD));
                            String reloadedMsg = plugin.translator().get(TranslationKey.CMD_RELOADED, String.valueOf(took));
                            for (Player p : Bukkit.getOnlinePlayers()) {
                                dev.zellys.guard.thread.ThreadRouter.owner(plugin, p, () -> {
                                    if (p.isOnline() && Permissions.ADMIN.has(p, plugin)) {
                                        p.sendMessage(dev.zellys.guard.text.Messages.prefixed(net.kyori.adventure.text.Component.text(reloadedMsg, dev.zellys.guard.text.Messages.color(dev.zellys.guard.text.Messages.Tone.INFO))));
                                    }
                                });
                            }
                        }
                    } finally {
                        reloading.set(false);
                    }
                });
            }
        }
    }
}

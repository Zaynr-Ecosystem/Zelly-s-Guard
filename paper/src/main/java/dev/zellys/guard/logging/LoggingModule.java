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
package dev.zellys.guard.logging;

import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.module.GuardModule;
import dev.zellys.guard.thread.ThreadRouter;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;

public class LoggingModule implements GuardModule {
    private final ZellysGuard plugin;
    private final LogDatabase database;
    private final ActionQueue queue;
    private final ActionConsumer consumer;
    private final LoggingListener listener;
    public record PendingPreview(java.util.List<RollbackEngine.Change> changes, boolean restore) {}

    private final Set<UUID> inspectors = ConcurrentHashMap.newKeySet();
    private final java.util.Map<UUID, PendingPreview> previews = new ConcurrentHashMap<>();
    private ScheduledTask purgeTask;
    private volatile boolean enabled;
    private ScheduledTask flushTask;

    public LoggingModule(ZellysGuard plugin) {
        this(plugin, new LogDatabase(plugin != null ? plugin::database : null));
    }

    public LoggingModule(ZellysGuard plugin, LogDatabase database) {
        this.plugin = plugin;
        this.database = database != null ? database : new LogDatabase();
        this.queue = new ActionQueue();
        this.consumer = new ActionConsumer(queue, this.database);
        this.listener = new LoggingListener(plugin, this, queue);
    }

    @Override
    public String id() {
        return "logging";
    }

    @Override
    public void enable() {
        this.enabled = true;
        if (plugin != null && plugin.getServer() != null) {
            Bukkit.getPluginManager().registerEvents(listener, plugin);
            this.flushTask = ThreadRouter.asyncRepeating(plugin, 1000L,
                    () -> consumer.flush(plugin.guardConfig() != null ? plugin.guardConfig().loggingQueueBatchSize() : 100));
            this.purgeTask = ThreadRouter.asyncRepeating(plugin, 6L * 3_600_000L, this::purgeExpired);
            ThreadRouter.async(plugin, this::purgeExpired);
            ThreadRouter.async(plugin, this::redactStoredCommands);
        }
    }

    @Override
    public void disable() {
        this.enabled = false;
        if (flushTask != null) {
            flushTask.cancel();
            flushTask = null;
        }
        if (purgeTask != null) {
            purgeTask.cancel();
            purgeTask = null;
        }
        previews.clear();
        if (plugin != null && plugin.getServer() != null) {
            HandlerList.unregisterAll(listener);
        }
        inspectors.clear();
        consumer.flush();
    }

    @Override
    public void reload() {
        runAsyncLookup(consumer::flush);
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public LogDatabase database() {
        return database;
    }

    public ActionQueue queue() {
        return queue;
    }

    public ActionConsumer consumer() {
        return consumer;
    }

    public LoggingListener listener() {
        return listener;
    }

    public void flush() {
        consumer.flush();
    }

    public boolean isInspecting(UUID playerId) {
        return playerId != null && inspectors.contains(playerId);
    }

    public void setInspecting(UUID playerId, boolean active) {
        if (playerId == null) {
            return;
        }
        if (active) {
            inspectors.add(playerId);
        } else {
            inspectors.remove(playerId);
        }
    }

    public boolean toggleInspector(UUID playerId) {
        if (playerId == null) {
            return false;
        }
        if (inspectors.remove(playerId)) {
            return false;
        }
        inspectors.add(playerId);
        return true;
    }

    public void setPendingPreview(UUID playerId, PendingPreview preview) {
        previews.put(playerId, preview);
    }

    public PendingPreview takePendingPreview(UUID playerId) {
        return previews.remove(playerId);
    }

    public PendingPreview pendingPreview(UUID playerId) {
        return previews.get(playerId);
    }

    void purgeExpired() {
        int days = plugin != null && plugin.guardConfig() != null ? plugin.guardConfig().loggingRetentionDays() : 30;
        if (days > 0) {
            consumer.flush();
            database.purgeOlderThan(System.currentTimeMillis() - days * 86_400_000L);
        }
    }

    public void runAsyncLookup(Runnable asyncWork) {
        if (plugin != null && plugin.getServer() != null) {
            ThreadRouter.async(plugin, asyncWork);
        } else {
            asyncWork.run();
        }
    }

    public void replyToSender(CommandSender sender, Runnable replyTask) {
        if (sender == null) {
            return;
        }
        if (plugin != null && plugin.getServer() != null) {
            ThreadRouter.owner(plugin, sender, () -> {
                if (sender instanceof Player player && !player.isOnline()) {
                    return;
                }
                replyTask.run();
            });
        } else {
            replyTask.run();
        }
    }

    void redactStoredCommands() {
        int changed = database().redactCommands(text -> LoggingListener.redact(text, redactLabels()));
        if (changed > 0 && plugin != null) {
            plugin.getLogger().info(dev.zellys.guard.text.ConsoleLines.of(plugin, dev.zellys.guard.common.translation.TranslationKey.CONSOLE_COMMANDS_REDACTED, changed));
        }
    }

    private java.util.List<String> redactLabels() {
        return plugin == null || plugin.guardConfig() == null
                ? dev.zellys.guard.config.GuardConfig.DEFAULT_COMMAND_REDACT : plugin.guardConfig().loggingCommandRedact();
    }

    public static String formatEntry(LogDatabase.LogEntry entry) {
        String details = "command".equals(entry.action())
                ? LoggingListener.redact(entry.details(), dev.zellys.guard.config.GuardConfig.DEFAULT_COMMAND_REDACT) : entry.details();
        String extra = "chat".equals(entry.action()) || "command".equals(entry.action()) || "kill".equals(entry.action())
                ? " " + details : "";
        String amount = entry.action().startsWith("container-") && entry.details().indexOf(':') > 0
                ? " x" + entry.details().substring(0, entry.details().indexOf(':')) : "";
        long ageSeconds = Math.max(0L, (System.currentTimeMillis() - entry.createdAt()) / 1000L);
        return "[" + age(ageSeconds) + "] [" + entry.world() + " " + entry.x() + "," + entry.y() + "," + entry.z() + "] "
                + entry.actorName() + " " + entry.action() + " " + entry.material() + amount + extra;
    }

    static String age(long seconds) {
        if (seconds < 60) {
            return seconds + "s";
        }
        if (seconds < 3600) {
            return seconds / 60 + "m";
        }
        if (seconds < 86_400) {
            return seconds / 3600 + "h";
        }
        return seconds / 86_400 + "d";
    }
}

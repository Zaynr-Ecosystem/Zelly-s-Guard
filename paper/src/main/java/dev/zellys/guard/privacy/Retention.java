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
package dev.zellys.guard.privacy;

import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.common.translation.TranslationKey;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import org.jetbrains.annotations.NotNull;

/** Deletes what is past its retention time: old log files and old audit lines. Runs at start and daily. */
public final class Retention {
    public record Result(int logFiles, int auditLines) {
    }

    private Retention() {
    }

    public static void start(@NotNull ZellysGuard plugin) {
        plugin.getServer().getAsyncScheduler().runAtFixedRate(plugin, task -> {
            Result result = run(plugin);
            if (result.logFiles() + result.auditLines() > 0) {
                plugin.getLogger().info(plugin.translator().get(TranslationKey.DATA_PURGED, result.logFiles(), result.auditLines()));
            }
        }, 1, TimeUnit.DAYS.toSeconds(1), TimeUnit.SECONDS);
    }

    public static @NotNull Result run(@NotNull ZellysGuard plugin) {
        int files = plugin.fileLog().prune(plugin.guardConfig().logsKeepDays());
        int lines = 0;
        try {
            lines = purgeAudit(plugin.getDataFolder().toPath().resolve("logs").resolve("data-deletions.log"),
                    plugin.guardConfig().intAt("privacy.audit_days", 365), Instant.now());
        } catch (IOException failed) {
            plugin.getLogger().log(Level.WARNING, plugin.translator().get(TranslationKey.DATA_FAILED), failed);
        }
        return new Result(files, lines);
    }

    /** Drops audit lines older than {@code days}; 0 keeps everything. Returns how many lines were removed. */
    public static int purgeAudit(@NotNull Path file, int days, @NotNull Instant now) throws IOException {
        if (days <= 0 || !Files.isRegularFile(file)) {
            return 0;
        }
        Instant cutoff = now.minus(Duration.ofDays(days));
        List<String> kept = new ArrayList<>();
        int removed = 0;
        for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
            if (expired(line, cutoff)) {
                removed++;
            } else {
                kept.add(line);
            }
        }
        if (removed > 0) {
            Files.write(file, kept, StandardCharsets.UTF_8);
        }
        return removed;
    }

    private static boolean expired(String line, Instant cutoff) {
        int space = line.indexOf(' ');
        try {
            return Instant.parse(space < 0 ? line : line.substring(0, space)).isBefore(cutoff);
        } catch (java.time.format.DateTimeParseException notALogLine) {
            return false;
        }
    }
}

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
package dev.zellys.guard.storage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.function.BooleanSupplier;
import java.util.stream.Stream;

/** Daily log files: logs/guard-DATE.log, and logs/debug/guard-debug-DATE.log when debug logging is on. */
public final class FileLog {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");
    private final Path logs;
    private final BooleanSupplier debugOn;

    public FileLog(Path root, BooleanSupplier debugOn) {
        this.logs = root.resolve("logs");
        this.debugOn = debugOn;
    }

    public void info(String line) {
        write(logs.resolve("guard-" + LocalDate.now() + ".log"), line);
    }

    public void debug(String line) {
        if (debugOn.getAsBoolean()) write(logs.resolve("debug").resolve("guard-debug-" + LocalDate.now() + ".log"), line);
    }

    private synchronized void write(Path file, String line) {
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, "[" + LocalDateTime.now().format(TIME) + "] " + line + System.lineSeparator(),
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException ignored) {
            // file logging must never break the plugin
        }
    }

    /** Deletes log files older than keepDays (rotation). */
    public int prune(int keepDays) {
        int removed = 0;
        long cutoff = Instant.now().minusSeconds(keepDays * 86400L).toEpochMilli();
        for (Path dir : new Path[] {logs, logs.resolve("debug")}) {
            if (!Files.isDirectory(dir)) continue;
            try (Stream<Path> s = Files.list(dir)) {
                for (Path f : s.filter(Files::isRegularFile).toList()) {
                    if (Files.getLastModifiedTime(f).toMillis() < cutoff && Files.deleteIfExists(f)) removed++;
                }
            } catch (IOException ignored) {
                // best effort
            }
        }
        return removed;
    }

}

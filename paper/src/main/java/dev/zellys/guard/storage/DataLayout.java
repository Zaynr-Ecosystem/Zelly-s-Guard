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
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/**
 * BPR-style data folder: config.yml, modules/, lang/, data/, logs/ (with debug/) and backups/.
 * Legacy files that used to sit in the plugin root are copied to a timestamped backup, then moved into data/.
 */
public final class DataLayout {
    /** Files that older builds wrote next to config.yml; each moves into data/. */
    static final List<String> LEGACY = List.of("guard.db", "guard.db-wal", "guard.db-shm", "recommended-backup.yml");
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");

    private DataLayout() {}

    /** Creates the folders and migrates legacy files. Returns the backup folder, or null when nothing moved. */
    public static Path migrate(Path root) throws IOException {
        for (String dir : List.of("modules", "lang", "data", "logs/debug", "backups")) {
            Files.createDirectories(root.resolve(dir));
        }
        List<String> found = new ArrayList<>();
        for (String name : LEGACY) {
            if (Files.isRegularFile(root.resolve(name))) found.add(name);
        }
        if (found.isEmpty()) return null;
        Path backup = root.resolve("backups").resolve("pre-layout_" + STAMP.format(LocalDateTime.now()));
        Files.createDirectories(backup);
        for (String name : found) {
            Files.copy(root.resolve(name), backup.resolve(name), StandardCopyOption.COPY_ATTRIBUTES);
        }
        for (String name : found) {
            Path target = root.resolve("data").resolve(name);
            if (Files.exists(target)) {
                // Never overwrite newer data: the legacy copy stays in the backup only.
                Files.delete(root.resolve(name));
            } else {
                Files.move(root.resolve(name), target);
            }
        }
        return backup;
    }

    /** Undo for {@link #migrate}: puts the backed-up files back in the plugin root. */
    public static void restore(Path root, Path backup) throws IOException {
        try (Stream<Path> files = Files.list(backup)) {
            for (Path f : files.toList()) {
                Files.copy(f, root.resolve(f.getFileName().toString()), StandardCopyOption.REPLACE_EXISTING);
            }
        }
    }

    /** Keeps only the newest {@code keep} folders in backups/. */
    public static void pruneBackups(Path root, int keep) {
        Path dir = root.resolve("backups");
        if (!Files.isDirectory(dir)) return;
        try (Stream<Path> s = Files.list(dir)) {
            List<Path> old = s.filter(Files::isDirectory).sorted(Comparator.comparing((Path p) -> p.getFileName().toString()).reversed()).skip(Math.max(1, keep)).toList();
            for (Path p : old) deleteTree(p);
        } catch (IOException ignored) {
            // pruning is best effort
        }
    }

    private static void deleteTree(Path p) throws IOException {
        try (Stream<Path> s = Files.walk(p)) {
            for (Path f : s.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(f);
        }
    }
}

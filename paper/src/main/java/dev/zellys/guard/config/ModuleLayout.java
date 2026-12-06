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

import dev.zellys.guard.common.boot.ModuleGroups;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Stream;

/**
 * Where a module lives on disk: {@code modules/<group>/<module>/} for its settings and {@code data/<group>/<module>/}
 * for the data files only that module owns. The group is the one of {@link ModuleGroups}, so folders follow the same
 * order as the boot list and the menus (same layout as Nexus).
 */
public final class ModuleLayout {
    public static final String MODULES_DIR = "modules";
    public static final String DATA_DIR = "data";

    /** Data files owned by one module that older builds kept directly in {@code data/}. The shared database stays there. */
    private static final Map<String, List<String>> MODULE_DATA = Map.of(
            "graves", List.of("graves.yml"),
            "antixray", List.of("antixray.txt"),
            "claims", List.of("pending-lock-transfers.yml"));

    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");

    private ModuleLayout() {
    }

    /** Config path relative to the data folder, with forward slashes: {@code modules/<group>/<module>/config.yml}. */
    public static String configPath(String module) {
        return MODULES_DIR + "/" + ModuleGroups.of(module).key() + "/" + module + "/config.yml";
    }

    /** Path of the default config inside the jar (the jar is flat: {@code modules/<module>/config.yml}). */
    public static String resourcePath(String module) {
        return MODULES_DIR + "/" + module + "/config.yml";
    }

    public static Path moduleDir(Path dataFolder, String module) {
        return dataFolder.resolve(MODULES_DIR).resolve(ModuleGroups.of(module).key()).resolve(module);
    }

    public static File configFile(File dataFolder, String module) {
        return dataFolder.toPath().resolve(configPath(module)).toFile();
    }

    public static Path dataDir(Path dataFolder, String module) {
        return dataFolder.resolve(DATA_DIR).resolve(ModuleGroups.of(module).key()).resolve(module);
    }

    public static File dataFile(File dataFolder, String module, String name) {
        return dataDir(dataFolder.toPath(), module).resolve(name).toFile();
    }

    /** Where the same module config lived before the groups: {@code modules/<module>/}. */
    public static Path legacyModuleDir(Path dataFolder, String module) {
        return dataFolder.resolve(MODULES_DIR).resolve(module);
    }

    /**
     * Moves the flat folders and data files into their group, after a timestamped backup of everything that will move.
     * Nothing is overwritten: when the target already exists the old one stays and a warning says so. Returns the
     * backup folder, or null when there was nothing to move (or the backup failed, in which case nothing is moved).
     */
    public static Path migrate(Path dataFolder, Consumer<String> info, Consumer<String> warn) {
        List<Path[]> moves = new ArrayList<>();
        for (String module : ModuleGroups.orderedIds()) {
            addMove(moves, legacyModuleDir(dataFolder, module), moduleDir(dataFolder, module), warn);
            for (String name : MODULE_DATA.getOrDefault(module, List.of())) {
                addMove(moves, dataFolder.resolve(DATA_DIR).resolve(name), dataDir(dataFolder, module).resolve(name), warn);
            }
        }
        if (moves.isEmpty()) {
            return null;
        }
        Path backup = dataFolder.resolve("backups").resolve(STAMP.format(LocalDateTime.now()) + "_pre-module-groups");
        try {
            for (Path[] move : moves) {
                copyTree(move[0], backup.resolve(dataFolder.relativize(move[0]).toString()));
            }
        } catch (IOException e) {
            warn.accept("Could not back up the module folders to " + backup + ": " + e.getMessage() + "; nothing was moved.");
            return null;
        }
        info.accept("Backed up " + moves.size() + " module folders and files to " + backup + " before grouping them.");
        for (Path[] move : moves) {
            try {
                Files.createDirectories(move[1].getParent());
                Files.move(move[0], move[1]);
                info.accept("Moved " + dataFolder.relativize(move[0]) + " to " + dataFolder.relativize(move[1]) + ".");
            } catch (IOException e) {
                warn.accept("Could not move " + move[0] + " to " + move[1] + ": " + e.getMessage() + "; keeping the old one.");
            }
        }
        return backup;
    }

    private static void addMove(List<Path[]> moves, Path from, Path to, Consumer<String> warn) {
        if (!Files.exists(from)) {
            return;
        }
        if (Files.exists(to)) {
            warn.accept("Both " + from + " and " + to + " exist; using the grouped one and keeping the old one untouched.");
            return;
        }
        moves.add(new Path[] {from, to});
    }

    private static void copyTree(Path source, Path target) throws IOException {
        try (Stream<Path> walk = Files.walk(source)) {
            for (Path path : (Iterable<Path>) walk::iterator) {
                Path destination = target.resolve(source.relativize(path).toString());
                if (Files.isDirectory(path)) {
                    Files.createDirectories(destination);
                } else {
                    Files.createDirectories(destination.getParent());
                    Files.copy(path, destination, StandardCopyOption.REPLACE_EXISTING);
                }
            }
        }
    }
}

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

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.Location;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

final class PendingLockQueue {
    record Job(String world, int x, int y, int z, UUID from, UUID to) {
        static Job at(Location location, UUID from, UUID to) {
            return new Job(location.getWorld().getName(), location.getBlockX(), location.getBlockY(), location.getBlockZ(), from, to);
        }

        private String line() {
            return String.join(";", world, Integer.toString(x), Integer.toString(y), Integer.toString(z),
                    from.toString(), to == null ? "" : to.toString());
        }

        private static Job parse(String line) {
            String[] p = line.split(";", -1);
            return new Job(p[0], Integer.parseInt(p[1]), Integer.parseInt(p[2]), Integer.parseInt(p[3]),
                    UUID.fromString(p[4]), p[5].isEmpty() ? null : UUID.fromString(p[5]));
        }
    }

    private static final java.util.concurrent.ExecutorService WRITER = java.util.concurrent.Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "guard-pending-locks-writer");
        thread.setDaemon(true);
        return thread;
    });

    private final File file;
    private final List<Job> jobs = new ArrayList<>();

    PendingLockQueue(File file, Consumer<String> onBroken) {
        this.file = file;
        if (!file.isFile()) {
            return;
        }
        try {
            YamlConfiguration yaml = new YamlConfiguration();
            yaml.load(file);
            for (String line : yaml.getStringList("jobs")) {
                jobs.add(Job.parse(line));
            }
        } catch (IOException | InvalidConfigurationException | IllegalArgumentException | ArrayIndexOutOfBoundsException broken) {
            jobs.clear();
            File kept = new File(file.getParentFile(), file.getName() + ".broken-" + System.currentTimeMillis());
            try {
                Files.move(file.toPath(), kept.toPath());
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
            onBroken.accept(kept.getPath());
        }
    }

    synchronized List<Job> all() {
        return List.copyOf(jobs);
    }

    synchronized List<Job> in(String world, int chunkX, int chunkZ) {
        return jobs.stream().filter(job -> job.world().equals(world) && job.x() >> 4 == chunkX && job.z() >> 4 == chunkZ).toList();
    }

    synchronized void add(List<Job> added) {
        if (!added.isEmpty()) {
            jobs.addAll(added);
            save();
        }
    }

    synchronized void remove(List<Job> done) {
        done.forEach(jobs::remove);
        save();
    }

    synchronized void forget(UUID player) {
        if (jobs.removeIf(job -> player.equals(job.from()) || player.equals(job.to()))) {
            save();
        }
    }

    /** Snapshots the jobs now and writes them on the single writer thread, so a slow disk never stalls an event or command. */
    private void save() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("jobs", jobs.stream().map(Job::line).toList());
        String text = yaml.saveToString();
        WRITER.execute(() -> write(text));
    }

    private void write(String text) {
        try {
            Path target = file.toPath();
            Files.createDirectories(target.toAbsolutePath().getParent());
            Path temp = target.resolveSibling(target.getFileName() + ".tmp");
            Files.writeString(temp, text, StandardCharsets.UTF_8);
            Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            Logger.getLogger("ZellysGuard").log(Level.WARNING, "Could not save " + file.getName(), e);
        }
    }

    /** Test seam: blocks until every queued write has reached the disk. */
    static void awaitWrites() throws InterruptedException, java.util.concurrent.ExecutionException {
        WRITER.submit(() -> { }).get();
    }
}

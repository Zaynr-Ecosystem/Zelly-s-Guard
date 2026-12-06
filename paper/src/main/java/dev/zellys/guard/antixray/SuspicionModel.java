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
package dev.zellys.guard.antixray;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class SuspicionModel {
    public record Stats(UUID player, String name, int stone, int veins, int score) {}

    private record Mined(long at, String world, int x, int y, int z, boolean ore) {}

    private static final int VEIN_DISTANCE = 4;

    private final Map<UUID, Deque<Mined>> history = new ConcurrentHashMap<>();
    private final Map<UUID, String> names = new ConcurrentHashMap<>();
    private final Map<UUID, Long> alertedAt = new ConcurrentHashMap<>();

    public void record(UUID player, String name, String world, int x, int y, int z, boolean ore, long now, long windowMillis) {
        names.put(player, name);
        Deque<Mined> mined = history.computeIfAbsent(player, id -> new ArrayDeque<>());
        synchronized (mined) {
            prune(mined, now, windowMillis);
            mined.addLast(new Mined(now, world, x, y, z, ore));
        }
    }

    public Stats stats(UUID player, long now, long windowMillis) {
        Deque<Mined> mined = history.get(player);
        if (mined == null) {
            return new Stats(player, names.getOrDefault(player, player.toString()), 0, 0, 0);
        }
        int stone = 0;
        List<Mined> ores = new ArrayList<>();
        synchronized (mined) {
            prune(mined, now, windowMillis);
            for (Mined m : mined) {
                if (m.ore()) {
                    ores.add(m);
                } else {
                    stone++;
                }
            }
        }
        int veins = 0;
        for (int i = 0; i < ores.size(); i++) {
            Mined current = ores.get(i);
            boolean joined = false;
            for (int j = 0; j < i && !joined; j++) {
                Mined earlier = ores.get(j);
                joined = earlier.world().equals(current.world())
                        && Math.abs(earlier.x() - current.x()) <= VEIN_DISTANCE
                        && Math.abs(earlier.y() - current.y()) <= VEIN_DISTANCE
                        && Math.abs(earlier.z() - current.z()) <= VEIN_DISTANCE;
            }
            if (!joined) {
                veins++;
            }
        }
        int score = veins * 100 / Math.max(stone, 1);
        return new Stats(player, names.getOrDefault(player, player.toString()), stone, veins, score);
    }

    public boolean shouldAlert(UUID player, Stats stats, int threshold, int minVeins, long now, long windowMillis) {
        if (stats.veins() < minVeins || stats.score() < threshold) {
            return false;
        }
        Long last = alertedAt.get(player);
        if (last != null && now - last < windowMillis) {
            return false;
        }
        alertedAt.put(player, now);
        return true;
    }

    public List<Stats> report(long now, long windowMillis) {
        List<Stats> all = new ArrayList<>();
        for (UUID player : history.keySet()) {
            Stats stats = stats(player, now, windowMillis);
            if (stats.veins() > 0) {
                all.add(stats);
            }
        }
        all.sort(Comparator.comparingInt(Stats::score).reversed());
        return all;
    }

    public UUID find(String name) {
        for (Map.Entry<UUID, String> entry : names.entrySet()) {
            if (entry.getValue().equalsIgnoreCase(name)) {
                return entry.getKey();
            }
        }
        return null;
    }

    public void reset(UUID player) {
        history.remove(player);
        alertedAt.remove(player);
        names.remove(player);
    }

    public void clear() {
        history.clear();
        names.clear();
        alertedAt.clear();
    }

    private static void prune(Deque<Mined> mined, long now, long windowMillis) {
        while (!mined.isEmpty() && now - mined.peekFirst().at() > windowMillis) {
            mined.pollFirst();
        }
    }

    public void save(java.nio.file.Path file) throws java.io.IOException {
        List<String> lines = new java.util.ArrayList<>();
        for (Map.Entry<UUID, Deque<Mined>> entry : history.entrySet()) {
            String name = names.getOrDefault(entry.getKey(), "?");
            synchronized (entry.getValue()) {
                for (Mined m : entry.getValue()) {
                    lines.add(entry.getKey() + ";" + name + ";" + m.at() + ";" + m.world() + ";" + m.x() + ";" + m.y() + ";" + m.z() + ";" + m.ore());
                }
            }
        }
        java.nio.file.Files.createDirectories(file.getParent());
        java.nio.file.Files.write(file, lines, java.nio.charset.StandardCharsets.UTF_8);
    }

    public int load(java.nio.file.Path file, long now, long windowMillis) throws java.io.IOException {
        if (!java.nio.file.Files.exists(file)) {
            return 0;
        }
        int loaded = 0;
        for (String line : java.nio.file.Files.readAllLines(file, java.nio.charset.StandardCharsets.UTF_8)) {
            String[] p = line.split(";", -1);
            if (p.length != 8) {
                continue;
            }
            try {
                long at = Long.parseLong(p[2]);
                if (now - at > windowMillis) {
                    continue;
                }
                UUID player = UUID.fromString(p[0]);
                names.put(player, p[1]);
                Deque<Mined> mined = history.computeIfAbsent(player, id -> new ArrayDeque<>());
                synchronized (mined) {
                    mined.addLast(new Mined(at, p[3], Integer.parseInt(p[4]), Integer.parseInt(p[5]), Integer.parseInt(p[6]), Boolean.parseBoolean(p[7])));
                }
                loaded++;
            } catch (IllegalArgumentException corrupt) {
                continue;
            }
        }
        return loaded;
    }
}

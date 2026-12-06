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

import dev.zellys.guard.storage.Database;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

public class LogDatabase {
    public static final int MAX_MEMORY_FALLBACK = 2_000;
    @FunctionalInterface
    public interface ConnectionProvider {
        Connection get() throws SQLException;
    }

    public record LogEntry(
            String world,
            int x,
            int y,
            int z,
            String actorUuid,
            String actorName,
            String action,
            String material,
            String details,
            long createdAt) {}

    public record LookupFilter(
            String actorName,
            long sinceMillis,
            String world,
            Integer centerX,
            Integer centerY,
            Integer centerZ,
            Integer radius,
            String action,
            int limit,
            int offset) {
        public LookupFilter(String actorName, long sinceMillis, String world, Integer centerX, Integer centerY,
                            Integer centerZ, Integer radius, String action, int limit) {
            this(actorName, sinceMillis, world, centerX, centerY, centerZ, radius, action, limit, 0);
        }
    }

    private final ConnectionProvider connectionProvider;
    private final Deque<LogEntry> memoryFallback = new ArrayDeque<>();

    public LogDatabase() {
        this((ConnectionProvider) null);
    }

    public LogDatabase(Database database) {
        this(database != null ? database::connection : null);
    }

    public LogDatabase(Supplier<Database> databaseSupplier) {
        this(() -> {
            if (databaseSupplier == null) {
                return null;
            }
            Database db = databaseSupplier.get();
            return db != null ? db.connection() : null;
        });
    }

    public LogDatabase(ConnectionProvider connectionProvider) {
        this.connectionProvider = connectionProvider;
    }

    public void save(Object action) {
        if (action instanceof LogEntry entry) {
            insert(entry);
        }
    }

    public void forgetUnsaved(java.util.UUID id, String name) {
        synchronized (memoryFallback) {
            memoryFallback.removeIf(e -> id.toString().equals(e.actorUuid())
                    || name != null && name.equalsIgnoreCase(e.actorName()));
        }
    }

    public void insert(LogEntry entry) {
        if (entry == null) {
            return;
        }
        LogEntry normalized = new LogEntry(
                entry.world() != null ? entry.world() : "world",
                entry.x(),
                entry.y(),
                entry.z(),
                entry.actorUuid() != null ? entry.actorUuid() : "",
                entry.actorName() != null ? entry.actorName() : "unknown",
                normalizeAction(entry.action()),
                entry.material() != null ? entry.material() : "AIR",
                entry.details() != null ? entry.details() : "",
                entry.createdAt());

        if (connectionProvider != null) {
            try (Connection c = connectionProvider.get()) {
                if (c != null) {
                    try (PreparedStatement ps = c.prepareStatement(
                            "INSERT INTO guard_logs (world, x, y, z, actor_uuid, actor_name, action, material, details, created_at) "
                                    + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
                        ps.setString(1, normalized.world());
                        ps.setInt(2, normalized.x());
                        ps.setInt(3, normalized.y());
                        ps.setInt(4, normalized.z());
                        ps.setString(5, normalized.actorUuid());
                        ps.setString(6, normalized.actorName());
                        ps.setString(7, normalized.action());
                        ps.setString(8, normalized.material());
                        ps.setString(9, normalized.details());
                        ps.setLong(10, normalized.createdAt());
                        ps.executeUpdate();
                        return;
                    }
                }
            } catch (SQLException e) {
                addMemoryFallback(normalized);
                return;
            }
        }
        addMemoryFallback(normalized);
    }

    private void addMemoryFallback(LogEntry entry) {
        synchronized (memoryFallback) {
            while (memoryFallback.size() >= MAX_MEMORY_FALLBACK) {
                memoryFallback.pollFirst();
            }
            memoryFallback.addLast(entry);
        }
    }

    private List<LogEntry> snapshotMemoryFallback() {
        synchronized (memoryFallback) {
            return new ArrayList<>(memoryFallback);
        }
    }

    public List<LogEntry> lookupAt(String world, int x, int y, int z, int limit) {
        int maxRows = Math.max(1, limit);
        if (connectionProvider != null) {
            try (Connection c = connectionProvider.get()) {
                if (c != null) {
                    try (PreparedStatement ps = c.prepareStatement(
                            "SELECT world, x, y, z, actor_uuid, actor_name, action, material, details, created_at "
                                    + "FROM guard_logs WHERE world = ? AND x = ? AND y = ? AND z = ? "
                                    + "ORDER BY created_at DESC LIMIT ?")) {
                        ps.setString(1, world);
                        ps.setInt(2, x);
                        ps.setInt(3, y);
                        ps.setInt(4, z);
                        ps.setInt(5, maxRows);
                        try (ResultSet rs = ps.executeQuery()) {
                            return readRows(rs);
                        }
                    }
                }
            } catch (SQLException e) {
                return lookupMemoryAt(world, x, y, z, maxRows);
            }
        }
        return lookupMemoryAt(world, x, y, z, maxRows);
    }

    private List<LogEntry> lookupMemoryAt(String world, int x, int y, int z, int maxRows) {
        return snapshotMemoryFallback().stream()
                .filter(e -> e.world().equals(world) && e.x() == x && e.y() == y && e.z() == z)
                .sorted(Comparator.comparingLong(LogEntry::createdAt).reversed())
                .limit(maxRows)
                .toList();
    }

    public List<LogEntry> lookup(LookupFilter filter) {
        return query(filter, null, false);
    }

    public List<LogEntry> lookupForUndo(LookupFilter filter, boolean rolledBack) {
        return query(filter, rolledBack ? 1 : 0, rolledBack);
    }

    public int markRolledBack(List<LogEntry> entries, boolean rolledBack) {
        if (connectionProvider == null || entries.isEmpty()) {
            return 0;
        }
        int updated = 0;
        try (Connection c = connectionProvider.get()) {
            if (c == null) {
                return 0;
            }
            try (PreparedStatement ps = c.prepareStatement(
                    "UPDATE guard_logs SET rolled_back = ? WHERE world = ? AND x = ? AND y = ? AND z = ? "
                            + "AND created_at = ? AND action = ? AND actor_uuid = ?")) {
                for (LogEntry entry : entries) {
                    ps.setInt(1, rolledBack ? 1 : 0);
                    ps.setString(2, entry.world());
                    ps.setInt(3, entry.x());
                    ps.setInt(4, entry.y());
                    ps.setInt(5, entry.z());
                    ps.setLong(6, entry.createdAt());
                    ps.setString(7, entry.action());
                    ps.setString(8, entry.actorUuid());
                    updated += ps.executeUpdate();
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
        return updated;
    }

    public int redactCommands(java.util.function.UnaryOperator<String> redactor) {
        int changed = 0;
        synchronized (memoryFallback) {
            List<LogEntry> copy = new ArrayList<>(memoryFallback);
            memoryFallback.clear();
            for (LogEntry e : copy) {
                String clean = "command".equals(e.action()) ? redactor.apply(e.details()) : e.details();
                if (!clean.equals(e.details())) {
                    changed++;
                }
                memoryFallback.add(new LogEntry(e.world(), e.x(), e.y(), e.z(), e.actorUuid(), e.actorName(), e.action(),
                        e.material(), clean, e.createdAt()));
            }
        }
        if (connectionProvider == null) {
            return changed;
        }
        try (Connection c = connectionProvider.get()) {
            if (c == null) {
                return changed;
            }
            java.util.Map<String, String> updates = new java.util.LinkedHashMap<>();
            try (PreparedStatement ps = c.prepareStatement("SELECT DISTINCT details FROM guard_logs WHERE action = 'command'");
                 java.sql.ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String raw = rs.getString(1);
                    String clean = raw == null ? null : redactor.apply(raw);
                    if (clean != null && !clean.equals(raw)) {
                        updates.put(raw, clean);
                    }
                }
            }
            try (PreparedStatement ps = c.prepareStatement("UPDATE guard_logs SET details = ? WHERE action = 'command' AND details = ?")) {
                for (java.util.Map.Entry<String, String> u : updates.entrySet()) {
                    ps.setString(1, u.getValue());
                    ps.setString(2, u.getKey());
                    changed += ps.executeUpdate();
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
        return changed;
    }

    public int purgeOlderThan(long cutoffMillis) {
        synchronized (memoryFallback) {
            memoryFallback.removeIf(e -> e.createdAt() < cutoffMillis);
        }
        if (connectionProvider == null) {
            return 0;
        }
        try (Connection c = connectionProvider.get()) {
            if (c == null) {
                return 0;
            }
            try (PreparedStatement ps = c.prepareStatement("DELETE FROM guard_logs WHERE created_at < ?")) {
                ps.setLong(1, cutoffMillis);
                return ps.executeUpdate();
            }
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    private List<LogEntry> query(LookupFilter filter, Integer rolledBackState, boolean oldestFirst) {
        int maxRows = filter != null && filter.limit() > 0 ? filter.limit() : 10;
        String actor = filter != null && filter.actorName() != null && !filter.actorName().isBlank()
                ? filter.actorName().trim()
                : null;
        long since = filter != null ? filter.sinceMillis() : 0L;
        String world = filter != null && filter.world() != null && !filter.world().isBlank()
                ? filter.world().trim()
                : null;
        Integer cx = filter != null ? filter.centerX() : null;
        Integer cy = filter != null ? filter.centerY() : null;
        Integer cz = filter != null ? filter.centerZ() : null;
        Integer radius = filter != null && filter.radius() != null && filter.radius() >= 0 ? filter.radius() : null;
        String action = filter != null && filter.action() != null && !filter.action().isBlank()
                ? normalizeAction(filter.action().trim())
                : null;

        if (connectionProvider != null) {
            try (Connection c = connectionProvider.get()) {
                if (c != null) {
                    StringBuilder sql = new StringBuilder(
                            "SELECT world, x, y, z, actor_uuid, actor_name, action, material, details, created_at "
                                    + "FROM guard_logs WHERE 1=1");
                    List<Object> params = new ArrayList<>();
                    if (actor != null) {
                        sql.append(" AND LOWER(actor_name) = LOWER(?)");
                        params.add(actor);
                    }
                    if (since > 0L) {
                        sql.append(" AND created_at >= ?");
                        params.add(since);
                    }
                    if (world != null && cx != null && cy != null && cz != null && radius != null) {
                        sql.append(" AND world = ? AND x BETWEEN ? AND ? AND y BETWEEN ? AND ? AND z BETWEEN ? AND ?");
                        params.add(world);
                        params.add(cx - radius);
                        params.add(cx + radius);
                        params.add(cy - radius);
                        params.add(cy + radius);
                        params.add(cz - radius);
                        params.add(cz + radius);
                    } else if (world != null) {
                        sql.append(" AND world = ?");
                        params.add(world);
                    }
                    if (action != null) {
                        sql.append(" AND LOWER(action) = LOWER(?)");
                        params.add(action);
                    }
                    if (rolledBackState != null) {
                        sql.append(" AND rolled_back = ?");
                        params.add(rolledBackState);
                    }
                    sql.append(oldestFirst ? " ORDER BY created_at ASC LIMIT ? OFFSET ?" : " ORDER BY created_at DESC LIMIT ? OFFSET ?");
                    params.add(maxRows);
                    params.add(filter != null ? Math.max(0, filter.offset()) : 0);

                    try (PreparedStatement ps = c.prepareStatement(sql.toString())) {
                        for (int i = 0; i < params.size(); i++) {
                            Object val = params.get(i);
                            if (val instanceof String s) {
                                ps.setString(i + 1, s);
                            } else if (val instanceof Integer n) {
                                ps.setInt(i + 1, n);
                            } else if (val instanceof Long l) {
                                ps.setLong(i + 1, l);
                            }
                        }
                        try (ResultSet rs = ps.executeQuery()) {
                            return readRows(rs);
                        }
                    }
                }
            } catch (SQLException e) {
                return lookupMemory(actor, since, world, cx, cy, cz, radius, action, maxRows, filter != null ? Math.max(0, filter.offset()) : 0);
            }
        }

        return lookupMemory(actor, since, world, cx, cy, cz, radius, action, maxRows, filter != null ? Math.max(0, filter.offset()) : 0);
    }

    private List<LogEntry> lookupMemory(
            String actor,
            long since,
            String world,
            Integer cx,
            Integer cy,
            Integer cz,
            Integer radius,
            String action,
            int maxRows,
            int offset) {
        return snapshotMemoryFallback().stream()
                .filter(e -> actor == null || e.actorName().equalsIgnoreCase(actor))
                .filter(e -> since <= 0L || e.createdAt() >= since)
                .filter(e -> {
                    if (world != null && cx != null && cy != null && cz != null && radius != null) {
                        return e.world().equals(world)
                                && Math.abs(e.x() - cx) <= radius
                                && Math.abs(e.y() - cy) <= radius
                                && Math.abs(e.z() - cz) <= radius;
                    }
                    return world == null || e.world().equals(world);
                })
                .filter(e -> action == null || e.action().equalsIgnoreCase(action))
                .sorted(Comparator.comparingLong(LogEntry::createdAt).reversed())
                .skip(offset)
                .limit(maxRows)
                .toList();
    }

    public static String normalizeAction(String raw) {
        if (raw == null || raw.isBlank()) {
            return "unknown";
        }
        String lower = raw.trim().toLowerCase(Locale.ROOT);
        return switch (lower) {
            case "block_break", "destroy", "mine" -> "break";
            case "block_place", "build" -> "place";
            case "container_open", "chest", "interact" -> "container";
            default -> lower;
        };
    }

    private static List<LogEntry> readRows(ResultSet rs) throws SQLException {
        List<LogEntry> rows = new ArrayList<>();
        while (rs.next()) {
            rows.add(new LogEntry(
                    rs.getString(1),
                    rs.getInt(2),
                    rs.getInt(3),
                    rs.getInt(4),
                    rs.getString(5),
                    rs.getString(6),
                    rs.getString(7),
                    rs.getString(8),
                    rs.getString(9),
                    rs.getLong(10)));
        }
        return rows;
    }
}

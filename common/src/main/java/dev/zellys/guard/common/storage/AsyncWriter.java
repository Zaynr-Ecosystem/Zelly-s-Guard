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
package dev.zellys.guard.common.storage;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.Consumer;

public final class AsyncWriter {
    @FunctionalInterface
    public interface ConnectionSource {
        Connection get() throws SQLException;
    }

    private static final int BATCH = 500;
    public static final int DEFAULT_MAX_PENDING = 10_000;

    private final ConnectionSource source;
    private final Consumer<String> warn;
    private final long retryMillis;
    private final int maxPending;
    private final Deque<SqlTask> queue = new ArrayDeque<>();
    private long retryAt;

    public AsyncWriter(ConnectionSource source, Consumer<String> warn, long retryMillis) {
        this(source, warn, retryMillis, DEFAULT_MAX_PENDING);
    }

    public AsyncWriter(ConnectionSource source, Consumer<String> warn, long retryMillis, int maxPending) {
        this.source = source;
        this.warn = warn;
        this.retryMillis = retryMillis;
        this.maxPending = Math.max(1, maxPending);
    }

    public synchronized void submit(SqlTask task) {
        if (task == null) {
            return;
        }
        while (queue.size() >= maxPending) {
            queue.pollFirst();
        }
        queue.addLast(task);
    }

    public synchronized int pending() {
        return queue.size();
    }

    public int drainOnce() {
        List<SqlTask> batch = new ArrayList<>();
        synchronized (this) {
            if (System.currentTimeMillis() < retryAt) {
                return 0;
            }
            while (batch.size() < BATCH && !queue.isEmpty()) {
                batch.add(queue.pollFirst());
            }
        }
        if (batch.isEmpty()) {
            return 0;
        }
        try (Connection connection = source.get()) {
            boolean auto = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try {
                for (SqlTask task : batch) {
                    task.run(connection);
                }
                connection.commit();
            } catch (SQLException e) {
                connection.rollback();
                throw e;
            } finally {
                connection.setAutoCommit(auto);
            }
            return batch.size();
        } catch (SQLException e) {
            synchronized (this) {
                for (int i = batch.size() - 1; i >= 0; i--) {
                    queue.addFirst(batch.get(i));
                }
                retryAt = System.currentTimeMillis() + retryMillis;
            }
            warn.accept(e.getMessage());
            return 0;
        }
    }

    public int flush(Duration timeout) {
        long end = System.nanoTime() + timeout.toNanos();
        synchronized (this) {
            retryAt = 0;
        }
        while (pending() > 0 && System.nanoTime() < end) {
            if (drainOnce() == 0) {
                synchronized (this) {
                    retryAt = 0;
                }
                try {
                    Thread.sleep(50);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }
        return pending();
    }
}
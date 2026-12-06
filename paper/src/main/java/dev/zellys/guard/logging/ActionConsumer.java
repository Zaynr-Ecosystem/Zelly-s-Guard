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

public class ActionConsumer implements Runnable {
    private final ActionQueue queue;
    private final LogDatabase database;

    public ActionConsumer(ActionQueue queue, LogDatabase database) {
        this.queue = queue;
        this.database = database;
    }

    @Override
    public void run() {
        flush();
    }

    public void flush() {
        Object action;
        while ((action = queue.poll()) != null) {
            database.save(action);
        }
    }

    public void flush(int maxItems) {
        int limit = Math.max(1, maxItems);
        for (int i = 0; i < limit; i++) {
            Object action = queue.poll();
            if (action == null) {
                break;
            }
            database.save(action);
        }
    }
}

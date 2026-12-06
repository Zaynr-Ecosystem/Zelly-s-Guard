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

import java.util.concurrent.LinkedBlockingQueue;

public class ActionQueue {
    public static final int DEFAULT_MAX_SIZE = 10_000;

    private final LinkedBlockingQueue<Object> queue;

    public ActionQueue() {
        this(DEFAULT_MAX_SIZE);
    }

    public ActionQueue(int maxSize) {
        this.queue = new LinkedBlockingQueue<>(Math.max(1, maxSize));
    }

    public void push(Object action) {
        if (action == null) {
            return;
        }
        if (!queue.offer(action)) {
            queue.poll();
            queue.offer(action);
        }
    }

    public Object poll() {
        return queue.poll();
    }

    public int size() {
        return queue.size();
    }
}

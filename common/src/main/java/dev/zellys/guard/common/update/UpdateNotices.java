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
package dev.zellys.guard.common.update;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Lets each updater outcome be logged once per server start, so a private repository does not repeat its failure every interval. */
public final class UpdateNotices {
    private final Set<String> told = ConcurrentHashMap.newKeySet();

    public boolean firstTime(UpdateChecker.UpdateResult result) {
        return told.add(result.status() + "|" + result.latestVersion());
    }
}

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

import java.util.logging.Level;
import java.util.logging.Logger;

/** Records, at fine level, that an optional integration's API is missing or has changed; the caller falls back. */
public final class ApiDrift {
    private static final Logger LOG = Logger.getLogger("ZellysGuard");

    private ApiDrift() {}

    /** Method handles declare {@code Throwable}; a dying JVM (out of memory, stack overflow) is never swallowed. */
    public static void record(String where, Throwable cause) {
        if (cause instanceof VirtualMachineError fatal) {
            throw fatal;
        }
        LOG.log(Level.FINE, where + ": optional integration unavailable", cause);
    }
}

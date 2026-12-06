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

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

final class AsyncWriterBoundsTest {

    @Test
    void submitCapsQueueUnderSustainedDatabaseOutage() {
        List<String> warnings = new ArrayList<>();
        AsyncWriter writer = new AsyncWriter(() -> {
            throw new SQLException("offline");
        }, warnings::add, 5000);

        for (int i = 0; i < 15_000; i++) {
            writer.submit(c -> {});
        }

        assertTrue(writer.pending() <= 10_000, "AsyncWriter queue must be bounded, found: " + writer.pending());
    }
}

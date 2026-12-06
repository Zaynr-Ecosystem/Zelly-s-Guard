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

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class UpdateNoticesTest {
    private static UpdateChecker.UpdateResult check(UpdateChecker.TagSource tags) {
        return UpdateChecker.check("1.2.0", "owner/repo", tags);
    }

    @Test
    void sameOutcomeIsToldOnce() {
        UpdateNotices notices = new UpdateNotices();
        UpdateChecker.UpdateResult failed = check(() -> {
            throw new IllegalStateException("private repository");
        });
        assertTrue(notices.firstTime(failed));
        assertFalse(notices.firstTime(failed));
    }

    @Test
    void aNewerVersionIsToldAgain() {
        UpdateNotices notices = new UpdateNotices();
        assertTrue(notices.firstTime(check(() -> List.of("v1.3.0"))));
        assertFalse(notices.firstTime(check(() -> List.of("v1.3.0"))));
        assertTrue(notices.firstTime(check(() -> List.of("v1.4.0"))));
    }
}

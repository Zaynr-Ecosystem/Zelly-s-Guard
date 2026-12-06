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

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

class UpdateCheckerTest {
    private static UpdateChecker.UpdateResult check(String current, String... tags) {
        return UpdateChecker.check(current, "owner/repo", () -> List.of(tags));
    }

    @Test
    void reportsOnlyNewerVersions() {
        assertEquals(UpdateChecker.Status.UP_TO_DATE, check("1.2.0", "v1.2.0", "v1.1.0", "notes").status());
        assertEquals("v1.3.0", check("1.2.0", "v1.3.0", "v1.4.0-beta", "v1.1.0").latestVersion());
        assertEquals("https://github.com/owner/repo/releases/tag/v1.3.0", check("1.2.0", "v1.3.0").url());
    }

    @Test
    void anUnreachableSourceIsAFailureNotUpToDate() {
        assertEquals(UpdateChecker.Status.CHECK_FAILED,
                UpdateChecker.check("1.0.0", "owner/repo", () -> { throw new java.io.IOException("offline"); }).status());
        assertEquals(UpdateChecker.Status.NO_PUBLIC_RELEASES,
                UpdateChecker.check("1.0.0", "owner/repo", () -> { throw new java.io.FileNotFoundException("404"); }).status());
    }

    @Test
    void readsTagNamesFromTheGithubAnswer() {
        assertEquals(List.of("v1.0.0", "v0.9.0"),
                UpdateChecker.tagNames("[{\"name\": \"v1.0.0\"},{\"name\":\"v0.9.0\"}]"));
    }
}

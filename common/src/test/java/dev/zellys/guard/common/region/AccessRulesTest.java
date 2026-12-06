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
package dev.zellys.guard.common.region;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AccessRulesTest {

    private static final UUID OWNER = UUID.randomUUID();
    private static final UUID MEMBER = UUID.randomUUID();
    private static final UUID STRANGER = UUID.randomUUID();

    @Test
    void ownersAndMembersMayBuildStrangersMayNot() {
        Set<UUID> owners = Set.of(OWNER);
        Set<UUID> members = Set.of(MEMBER);
        assertTrue(AccessRules.mayBuild(owners, members, OWNER));
        assertTrue(AccessRules.mayBuild(owners, members, MEMBER));
        assertFalse(AccessRules.mayBuild(owners, members, STRANGER));
    }

    @Test
    void flagParsesBooleansAndStrings() {
        assertTrue(AccessRules.flag(true, false));
        assertFalse(AccessRules.flag(false, true));
        assertTrue(AccessRules.flag("TRUE", false));
        assertFalse(AccessRules.flag("false", true));
    }

    @Test
    void flagFallsBackWhenMissingOrUnreadable() {
        assertTrue(AccessRules.flag(null, true));
        assertFalse(AccessRules.flag("maybe", false));
        assertTrue(AccessRules.flag(42, true));
    }
}
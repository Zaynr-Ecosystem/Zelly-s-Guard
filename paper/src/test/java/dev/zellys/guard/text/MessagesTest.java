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
package dev.zellys.guard.text;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.zellys.guard.common.translation.TranslationKey;
import java.util.List;
import org.junit.jupiter.api.Test;

class MessagesTest {
    @Test
    void formatArgumentsBecomeHighlightedParts() {
        List<Messages.Part> parts = Messages.parts("Claim %s uses %d of %d blocks (100%%).", "home", 3, 10);
        assertEquals(List.of(
            new Messages.Part("Claim ", false), new Messages.Part("home", true),
            new Messages.Part(" uses ", false), new Messages.Part("3", true),
            new Messages.Part(" of ", false), new Messages.Part("10", true),
            new Messages.Part(" blocks (100%).", false)), parts);
    }

    @Test
    void toneFollowsKeyName() {
        assertEquals(Messages.Tone.ERROR, Messages.toneOf(TranslationKey.CMD_NO_PERMISSION));
        assertEquals(Messages.Tone.HINT, Messages.toneOf(TranslationKey.CMD_USAGE));
    }
}

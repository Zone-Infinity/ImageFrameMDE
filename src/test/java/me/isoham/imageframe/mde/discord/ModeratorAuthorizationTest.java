// SPDX-FileCopyrightText: 2026 Soham Dokhale (iSoham, Zone-Infinity)
// SPDX-License-Identifier: GPL-3.0-or-later

package me.isoham.imageframe.mde.discord;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModeratorAuthorizationTest {

    @Test
    void allowsAnyoneWhenNoRestrictionsAreConfigured() {
        assertTrue(ModeratorAuthorization.isModerator(List.of(), List.of(), "user-1", List.of()));
        assertFalse(ModeratorAuthorization.isModerator(List.of(), List.of(), null, List.of()));
    }

    @Test
    void allowsConfiguredRole() {
        assertTrue(ModeratorAuthorization.isModerator(
                List.of("mod-role"), List.of(), "user-1", List.of("other", "mod-role")
        ));
    }

    @Test
    void allowsConfiguredUser() {
        assertTrue(ModeratorAuthorization.isModerator(
                List.of("mod-role"), List.of("user-1"), "user-1", List.of()
        ));
    }

    @Test
    void deniesUnlistedUsersAndMissingMembers() {
        assertFalse(ModeratorAuthorization.isModerator(
                List.of("mod-role"), List.of("user-1"), "user-2", List.of("other")
        ));
        assertFalse(ModeratorAuthorization.isModerator(
                List.of("mod-role"), List.of("user-1"), null, List.of("mod-role")
        ));
    }
}

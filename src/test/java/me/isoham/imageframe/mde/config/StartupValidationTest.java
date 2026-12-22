// SPDX-FileCopyrightText: 2026 Soham Dokhale (iSoham, Zone-Infinity)
// SPDX-License-Identifier: GPL-3.0-or-later

package me.isoham.imageframe.mde.config;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StartupValidationTest {

    @Test
    void rejectsMissingBlankAndPlaceholderTokens() {
        assertFalse(StartupValidation.isTokenConfigured(null));
        assertFalse(StartupValidation.isTokenConfigured(""));
        assertFalse(StartupValidation.isTokenConfigured("   "));
        assertFalse(StartupValidation.isTokenConfigured("TOKEN"));
        assertFalse(StartupValidation.isTokenConfigured("  TOKEN  "));
    }

    @Test
    void acceptsConfiguredBotTokens() {
        assertTrue(StartupValidation.isTokenConfigured("abc.def.ghi"));
        assertTrue(StartupValidation.isTokenConfigured("  abc.def.ghi  "));
    }

    @Test
    void detectsEmptyWhitelist() {
        assertTrue(StartupValidation.isWhitelistEmpty(null));
        assertTrue(StartupValidation.isWhitelistEmpty(List.of()));
        assertTrue(StartupValidation.isWhitelistEmpty(List.of("", "  ")));
        assertFalse(StartupValidation.isWhitelistEmpty(List.of("https://cdn.discordapp.com")));
    }

    @Test
    void detectsEmptyModeratorRestrictions() {
        assertTrue(StartupValidation.areModeratorRestrictionsEmpty(List.of(), List.of()));
        assertTrue(StartupValidation.areModeratorRestrictionsEmpty(List.of(" "), List.of("")));
        assertFalse(StartupValidation.areModeratorRestrictionsEmpty(List.of("123"), List.of()));
        assertFalse(StartupValidation.areModeratorRestrictionsEmpty(List.of(), List.of("456")));
    }
}

// SPDX-FileCopyrightText: 2026 Soham Dokhale (iSoham, Zone-Infinity)
// SPDX-License-Identifier: GPL-3.0-or-later

package me.isoham.imageframe.mde.config;

import java.util.List;

public final class StartupValidation {

    private StartupValidation() {
    }

    public static boolean isTokenConfigured(String token) {
        if (token == null) {
            return false;
        }
        String trimmed = token.trim();
        return !trimmed.isEmpty() && !trimmed.equalsIgnoreCase("TOKEN");
    }

    public static boolean isWhitelistEmpty(List<String> whitelist) {
        return allBlank(whitelist);
    }

    public static boolean areModeratorRestrictionsEmpty(List<String> roleIds, List<String> userIds) {
        return allBlank(roleIds) && allBlank(userIds);
    }

    private static boolean allBlank(List<String> values) {
        if (values == null) {
            return true;
        }
        return values.stream().allMatch(value -> value == null || value.isBlank());
    }
}

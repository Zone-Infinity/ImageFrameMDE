// SPDX-FileCopyrightText: 2026 Soham Dokhale (iSoham, Zone-Infinity)
// SPDX-License-Identifier: GPL-3.0-or-later

package me.isoham.imageframe.mde.discord;

import java.util.Collection;

public final class ModeratorAuthorization {

    private ModeratorAuthorization() {
    }

    public static boolean isModerator(
            Collection<String> moderatorRoleIds,
            Collection<String> moderatorUserIds,
            String memberId,
            Collection<String> memberRoleIds
    ) {
        if (memberId == null) {
            return false;
        }
        if (moderatorRoleIds.isEmpty() && moderatorUserIds.isEmpty()) {
            return true;
        }
        if (moderatorUserIds.contains(memberId)) {
            return true;
        }
        if (memberRoleIds == null) {
            return false;
        }
        for (String roleId : memberRoleIds) {
            if (moderatorRoleIds.contains(roleId)) {
                return true;
            }
        }
        return false;
    }
}

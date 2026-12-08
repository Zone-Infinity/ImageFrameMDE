// SPDX-FileCopyrightText: 2026 Soham Dokhale (iSoham, Zone-Infinity)
// SPDX-License-Identifier: GPL-3.0-or-later

package me.isoham.imageframe.mde.storage;

public record ModerationRequest(
        String id,
        String playerUUID,
        String playerName,
        String command,
        String url,
        String hash,
        RequestStatus status,
        long createdAt
) {
}

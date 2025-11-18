package com.triplog.utils;

import java.util.UUID;

public final class ShareLinkIdGenerator {

    private ShareLinkIdGenerator() {}

    public static String generateShareLinkId() {
        // 예: share_123e4567...
        return "share_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
    }
}
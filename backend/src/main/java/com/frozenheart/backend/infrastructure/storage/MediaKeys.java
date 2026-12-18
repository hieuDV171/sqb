package com.frozenheart.backend.infrastructure.storage;

/** Redis keys shared by upload, evidence attachment and orphan cleanup. */
public final class MediaKeys {
    private MediaKeys() {}

    public static final String REDIS_PENDING_MEDIA_KEY = "sqb:media:pending";
    public static final String LEGACY_OWNER_PREFIX = "sqb:report:legacy-owner:";
}

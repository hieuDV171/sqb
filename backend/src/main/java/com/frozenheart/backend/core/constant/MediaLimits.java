package com.frozenheart.backend.core.constant;

public final class MediaLimits {
    public static final int POST_VIDEO_MAX_MIB = 100;
    public static final long POST_VIDEO_MAX_BYTES = POST_VIDEO_MAX_MIB * 1024L * 1024L;

    private MediaLimits() {}
}

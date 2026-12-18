package com.frozenheart.backend.modules.media.service;

import com.frozenheart.backend.core.entity.media.MediaItem;
import java.util.List;

public interface PostMediaPolicy {
    List<MediaItem> preparePostMedia(List<MediaItem> requested, List<MediaItem> existing, boolean lecturePost, long ownerId);

    boolean isLectureUploadKey(String key);
}

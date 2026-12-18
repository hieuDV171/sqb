package com.frozenheart.backend.modules.post.service.impl;

import com.frozenheart.backend.core.security.CurrentActor;
import com.frozenheart.backend.core.dto.social.AuthorDto;
import com.frozenheart.backend.modules.notification.service.SocialNotifications;

import com.frozenheart.backend.core.constant.ResponseCode;
import com.frozenheart.backend.core.entity.media.MediaItem;
import com.frozenheart.backend.core.entity.media.MediaType;
import com.frozenheart.backend.core.entity.post.Post;
import com.frozenheart.backend.core.entity.post.PostType;
import com.frozenheart.backend.core.entity.post.PostVisibility;
import com.frozenheart.backend.core.entity.session.Subject;
import com.frozenheart.backend.core.entity.user.User;
import com.frozenheart.backend.core.entity.user.UserProfile;
import com.frozenheart.backend.core.entity.user.UserRole;
import com.frozenheart.backend.core.exception.AppException;
import com.frozenheart.backend.core.dto.event.EntitySearchSyncEvent;
import com.frozenheart.backend.core.dto.event.EntitySearchSyncEvent.EntityType;
import com.frozenheart.backend.core.dto.event.MediaCleanupEvent;
import com.frozenheart.backend.core.dto.jwt.JwtPayload;
import com.frozenheart.backend.core.dto.pagination.CursorPaginationDto;
import com.frozenheart.backend.core.dto.pagination.CursorResponse;
import com.frozenheart.backend.core.entity.activityfeed.ActionType;
import com.frozenheart.backend.core.entity.activityfeed.ActivityFeedMetaData;
import com.frozenheart.backend.core.entity.activityfeed.ActivityFeedTargetType;
import com.frozenheart.backend.core.entity.socialinteraction.FriendshipStatus;
import com.frozenheart.backend.core.entity.socialinteraction.InteractionTargetType;
import com.frozenheart.backend.core.entity.socialinteraction.React;
import com.frozenheart.backend.core.entity.socialinteraction.ReactionType;
import com.frozenheart.backend.modules.activityfeed.service.ActivityFeedService;
import com.frozenheart.backend.core.util.MetricService;
import com.frozenheart.backend.persistence.socialgraph.friendship.FriendshipRepository;
import com.frozenheart.backend.modules.media.service.MediaService;
import com.frozenheart.backend.modules.media.service.LectureVideoUploadService;
import com.frozenheart.backend.modules.post.dto.*;
import com.frozenheart.backend.persistence.post.PostRepository;
import com.frozenheart.backend.shared.post.LecturerNoteAccess;
import com.frozenheart.backend.modules.post.service.PostService;
import com.frozenheart.backend.persistence.session.SubjectRepository;
import com.frozenheart.backend.persistence.socialinteraction.ReactRepository;
import com.frozenheart.backend.persistence.socialgraph.block.BlockRepository;
import com.frozenheart.backend.persistence.user.UserProfileRepository;
import com.frozenheart.backend.persistence.user.UserRepository;
import lombok.RequiredArgsConstructor;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PostServiceImpl implements PostService {
    private static final int MAX_POST_IMAGES = 10;

    private final PostRepository postRepository;
    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;
    private final SubjectRepository subjectRepository;
    private final MediaService mediaService;
    private final LectureVideoUploadService lectureVideoUploadService;
    private final ActivityFeedService activityFeedService;
    private final ApplicationEventPublisher eventPublisher;
    private final BlockRepository blockRepository;
    private final FriendshipRepository friendshipRepository;
    private final ReactRepository reactRepository;
    private final MetricService metricService;
    private final LecturerNoteAccess lecturerNoteAccess;

    @Override
    @Transactional
    public PostResponseDto createPost(CreatePostRequest request) {
        JwtPayload payload = CurrentActor.getCurrentUserPayload();
        Long currentUserId = payload.getUserId();
        String roleStr = payload.getRole();

        PostType postType = request.getPostType();
        if (postType == PostType.QUESTION_APPROVED_NOTIFICATION) {
            throw new AppException(ResponseCode.ACCESS_DENIED, "Bài vinh danh được tạo tự động khi chốt phiên");
        }

        User currentUser = userRepository.findById(currentUserId)
                .orElseThrow(() -> new AppException(ResponseCode.USER_NOT_FOUND));
        Subject subject = null;

        if (request.getSubjectId() != null || postType == PostType.LEARNING_VIDEO) {
            if (isNotLecturerAndAdmin(roleStr)) {
                throw new AppException(ResponseCode.ACCESS_DENIED,
                        "Chỉ Giảng viên hoặc Admin mới có quyền đăng video bài giảng");
            }
            if (request.getSubjectId() == null) {
                throw new AppException(ResponseCode.MISSING_REQUIRED_PARAMETER,
                        "Vui lòng chọn môn học cho video bài giảng");
            }
            subject = subjectRepository.findById(request.getSubjectId())
                    .orElseThrow(() -> new AppException(ResponseCode.INVALID_PARAMETER_VALUE, "Môn học không tồn tại"));
            postType = PostType.LEARNING_VIDEO;
        } else {
            postType = PostType.SOCIAL_POST;
        }

        validateImageLimit(request.getMediaUrls(), null);
        if (postType == PostType.SOCIAL_POST) {
            mediaService.validatePostVideos(request.getMediaUrls(), null);
        }
        List<MediaItem> media = lectureVideoUploadService.preparePostMedia(request.getMediaUrls(), null,
                postType == PostType.LEARNING_VIDEO, currentUserId);
        confirmMediaItemsPermanent(media);

        Instant now = Instant.now();

        Post post = new Post();
        post.setContent(request.getContent());
        post.setPostType(postType);
        post.setMediaUrls(media);
        post.setVisibility(request.getVisibility() != null ? request.getVisibility() : PostVisibility.PUBLIC);
        post.setPoster(currentUser);
        post.setSubject(subject);
        post.setReactCount(0);
        post.setCommentCount(0);
        post.setCreatedAt(now);
        post.setUpdatedAt(now);

        Post savedPost = postRepository.save(post);
        eventPublisher
                .publishEvent(EntitySearchSyncEvent.upsert(EntitySearchSyncEvent.EntityType.POST, savedPost.getId()));

        boolean hasMedia = media != null && !media.isEmpty();
        metricService.incrementCounter("sqb.posts.created", "type", postType.name(), "has_media", String.valueOf(hasMedia));

        ActionType feedAction = (postType == PostType.LEARNING_VIDEO) ? ActionType.PUBLISHED_LECTURE_VIDEO
                : ActionType.CREATED_POST;
        String firstMediaUrl = hasMedia ? media.getFirst().url() : null;
        ActivityFeedMetaData feedMeta = ActivityFeedMetaData.builder()
                .title(request.getContent())
                .mediaUrl(firstMediaUrl)
                .subjectCode(subject != null ? subject.getCode() : null)
                .subjectName(subject != null ? subject.getName() : null)
                .build();

        activityFeedService.logActivity(currentUser, feedAction, ActivityFeedTargetType.POST, savedPost.getId(),
                feedMeta);

        return mapToPostResponseDto(savedPost);
    }

    @Override
    @Transactional(readOnly = true)
    public PostResponseDto getPostById(Long id) {
        JwtPayload payload = CurrentActor.getCurrentUserPayload();
        Long currentUserId = payload.getUserId();
        String roleStr = payload.getRole();

        Post post = postRepository.findByIdAndDeletedAtIsNull(id)
                .filter(item -> item.getActiveModerationAction() == null)
                .orElseThrow(() -> new AppException(ResponseCode.POST_NOT_FOUND));

        Long authorId = (post.getPoster() != null) ? post.getPoster().getId() : null;
        boolean isAuthor = Objects.equals(currentUserId, authorId);
        boolean isAdmin = UserRole.ADMIN.name().equalsIgnoreCase(roleStr);

        if (post.getPostType() == PostType.LEARNING_VIDEO && !isAuthor && !isAdmin
                && !postRepository.canViewLectureVideo(id, currentUserId, false)) {
            throw new AppException(ResponseCode.ACCESS_DENIED, "Bạn chưa đăng ký học môn của video này");
        }
        if (!isAuthor && !isAdmin && authorId != null) {
            // 1. Kiểm tra quan hệ Chặn giữa 2 người dùng
            if (blockRepository.isBlockedBetween(currentUserId, authorId)) {
                throw new AppException(ResponseCode.USER_IS_BLOCKED, "Bạn không thể xem bài viết này");
            }

            // 2. Kiểm tra chế độ hiển thị bài viết (Visibility)
            PostVisibility visibility = post.getVisibility() != null ? post.getVisibility() : PostVisibility.PUBLIC;
            switch (visibility) {
                case ONLY_ME -> throw new AppException(ResponseCode.ACCESS_DENIED, "Bài viết ở chế độ riêng tư");
                case FRIENDS -> {
                    boolean isFriend = friendshipRepository.findFriendshipsBetween(currentUserId, authorId)
                            .map(f -> f.getStatus() == FriendshipStatus.ACCEPTED)
                            .orElse(false);
                    if (!isFriend) {
                        throw new AppException(ResponseCode.ACCESS_DENIED, "Chỉ bạn bè của tác giả mới có thể xem bài viết này");
                    }
                }
                case PUBLIC -> {
                    // Được phép xem
                }
            }
        }

        ReactionType myReaction = reactRepository
                .findByUserIdAndTargetTypeAndTargetId(currentUserId, InteractionTargetType.POST, id)
                .map(React::getReactionType)
                .orElse(null);
        return mapToPostResponseDto(post, myReaction);
    }

    @Override
    @Transactional
    public UpdatePostResponseDto updatePost(Long id, UpdatePostRequest request) {
        Long currentUserId = CurrentActor.getCurrentUserPayload().getUserId();

        Post post = postRepository.findByIdAndDeletedAtIsNull(id)
                .filter(item -> item.getActiveModerationAction() == null)
                .orElseThrow(() -> new AppException(ResponseCode.POST_NOT_FOUND));

        if (post.getPoster() == null || !Objects.equals(post.getPoster().getId(), currentUserId)) {
            throw new AppException(ResponseCode.ACCESS_DENIED, "Bạn không có quyền sửa bài viết này");
        }

        validateImageLimit(request.getMediaUrls(), post.getMediaUrls());
        if (post.getPostType() == PostType.SOCIAL_POST) {
            mediaService.validatePostVideos(request.getMediaUrls(), post.getMediaUrls());
        }
        List<MediaItem> media = lectureVideoUploadService.preparePostMedia(request.getMediaUrls(), post.getMediaUrls(),
                post.getPostType() == PostType.LEARNING_VIDEO, currentUserId);
        confirmMediaItemsPermanent(media);

        // Dọn dẹp media cũ bị gỡ bỏ khỏi bài viết
        List<String> oldKeys = extractMediaKeys(post.getMediaUrls());
        List<String> newKeys = extractMediaKeys(media);
        Set<String> newKeySet = new HashSet<>(newKeys);
        List<String> removedKeys = oldKeys.stream()
                .filter(k -> !newKeySet.contains(k))
                .toList();
        if (!removedKeys.isEmpty()) {
            eventPublisher.publishEvent(MediaCleanupEvent.of(removedKeys));
        }

        post.setContent(request.getContent());
        post.setMediaUrls(media);
        if (request.getVisibility() != null) {
            post.setVisibility(request.getVisibility());
        }
        post.setUpdatedAt(Instant.now());

        Post updated = postRepository.save(post);
        eventPublisher.publishEvent(new SocialNotifications.VisibilityChanged("POST", post.getId()));
        eventPublisher
                .publishEvent(EntitySearchSyncEvent.upsert(EntitySearchSyncEvent.EntityType.POST, updated.getId()));

        return UpdatePostResponseDto.builder()
                .postId(updated.getId())
                .updatedAt(updated.getUpdatedAt())
                .build();
    }

    @Override
    @Transactional
    public void updateLecturerNote(Long id, UpdateLecturerNoteRequest request) {
        JwtPayload payload = CurrentActor.getCurrentUserPayload();

        Post post = postRepository.findByIdAndDeletedAtIsNull(id)
                .filter(item -> item.getActiveModerationAction() == null)
                .orElseThrow(() -> new AppException(ResponseCode.POST_NOT_FOUND));

        if (!lecturerNoteAccess.findEditablePostIds(payload, List.of(post)).contains(id)) {
            throw new AppException(ResponseCode.ACCESS_DENIED,
                    "Chỉ giảng viên phụ trách lớp học phần của phiên mới có thể ghi chú trên bài vinh danh này");
        }

        post.setLecturerNote(request.getContent());
        post.setLecturerNoteAddedAt(Instant.now());
        post.setNotedLecturer(userRepository.getReferenceById(payload.getUserId()));

        Post savedPost = postRepository.save(post);
        eventPublisher.publishEvent(EntitySearchSyncEvent.upsert(EntityType.POST, savedPost.getId()));
    }

    @Override
    @Transactional
    public DeletePostResponseDto deletePost(Long id) {
        JwtPayload payload = CurrentActor.getCurrentUserPayload();
        Long currentUserId = payload.getUserId();
        String roleStr = payload.getRole();

        Post post = postRepository.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new AppException(ResponseCode.POST_NOT_FOUND));

        boolean isOwner = post.getPoster() != null && Objects.equals(post.getPoster().getId(), currentUserId);
        boolean isAdmin = UserRole.ADMIN.name().equalsIgnoreCase(roleStr);

        if (!isOwner && !isAdmin) {
            throw new AppException(ResponseCode.ACCESS_DENIED,
                    "Chỉ tác giả bài viết hoặc Admin mới có quyền xóa bài viết");
        }

        List<String> mediaKeysToDelete = extractMediaKeys(post.getMediaUrls());

        post.setDeletedAt(Instant.now());
        eventPublisher.publishEvent(new SocialNotifications.VisibilityChanged("POST", id));
        post.setContent("Bài viết này đã bị xóa");
        post.setMediaUrls(null);

        Post savedPost = postRepository.save(post);
        eventPublisher
                .publishEvent(EntitySearchSyncEvent.delete(EntitySearchSyncEvent.EntityType.POST, savedPost.getId()));

        if (!mediaKeysToDelete.isEmpty()) {
            eventPublisher.publishEvent(MediaCleanupEvent.of(mediaKeysToDelete));
        }

        return DeletePostResponseDto.builder()
                .postId(id)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public CursorResponse<VideoPostItemDto> getVideoPosts(Long subjectId, Long after, Integer limit) {
        JwtPayload viewer = CurrentActor.getCurrentUserPayload();
        boolean admin = UserRole.ADMIN.name().equalsIgnoreCase(viewer.getRole());
        int pageSize = (limit != null && limit > 0) ? Math.min(limit, 3) : 1;
        Pageable pageable = PageRequest.of(0, pageSize + 1);
        Long cursor = (after != null && after > 0) ? after : Long.MAX_VALUE;

        List<Post> postsList = postRepository.findVisibleLectureVideos(
                viewer.getUserId(), admin, subjectId, cursor, pageable);

        boolean hasNext = false;
        Long nextCursor = null;

        if (postsList.size() > pageSize) {
            hasNext = true;
            postsList = postsList.subList(0, pageSize);
            nextCursor = postsList.getLast().getId();
        }

        Map<Long, UserProfile> profileMap = loadProfilesForPosts(postsList);
        Map<Long, ReactionType> reactions = loadPostReactions(viewer.getUserId(), postsList);

        List<VideoPostItemDto> items = postsList.stream()
                .map(post -> mapToVideoPostItemDto(post, profileMap, reactions.get(post.getId())))
                .collect(Collectors.toList());

        return CursorResponse.<VideoPostItemDto>builder()
                .items(items)
                .pagination(CursorPaginationDto.builder()
                        .after(nextCursor)
                        .hasNext(hasNext)
                        .build())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public CursorResponse<PostResponseDto> getMyPosts(Long after, Integer limit) {
        Long currentUserId = CurrentActor.getCurrentUserPayload().getUserId();
        return getUserPostsInternal(currentUserId, after, limit, true);
    }

    @Override
    @Transactional(readOnly = true)
    public CursorResponse<PostResponseDto> getUserPosts(Long userId, Long after, Integer limit) {
        Long currentUserId = CurrentActor.getCurrentUserPayload().getUserId();
        boolean isSelf = Objects.equals(currentUserId, userId);
        return getUserPostsInternal(userId, after, limit, isSelf);
    }

    private CursorResponse<PostResponseDto> getUserPostsInternal(Long userId, Long after, Integer limit,
            boolean isSelf) {
        JwtPayload viewer = CurrentActor.getCurrentUserPayload();
        Long currentUserId = viewer.getUserId();
        int pageSize = (limit != null && limit > 0) ? Math.min(limit, 50) : 10;
        Pageable pageable = PageRequest.of(0, pageSize + 1);
        Long cursor = (after != null && after > 0) ? after : Long.MAX_VALUE;

        List<Post> postsList;

        if (isSelf) {
            postsList = postRepository.findByPosterIdAndIdLessThanAndDeletedAtIsNullOrderByIdDesc(
                    userId, cursor, pageable);
        } else {
            // 1. Kiểm tra quan hệ Chặn giữa 2 người dùng
            if (blockRepository.isBlockedBetween(currentUserId, userId)) {
                throw new AppException(ResponseCode.USER_IS_BLOCKED, "Không thể xem bài viết của người dùng này do quan hệ chặn");
            }

            // 2. Xác định danh sách visibility được phép xem
            Set<PostVisibility> allowedVisibilities = new HashSet<>();
            allowedVisibilities.add(PostVisibility.PUBLIC);

            boolean isFriend = friendshipRepository.findFriendshipsBetween(currentUserId, userId)
                    .map(f -> f.getStatus() == FriendshipStatus.ACCEPTED)
                    .orElse(false);
            if (isFriend) {
                allowedVisibilities.add(PostVisibility.FRIENDS);
            }

            // Truy vấn trực tiếp tại DB theo allowedVisibilities để đảm bảo phân trang cursor chính xác
            postsList = postRepository.findVisibleProfilePosts(userId, currentUserId,
                    UserRole.ADMIN.name().equalsIgnoreCase(viewer.getRole()), allowedVisibilities, cursor, pageable);
        }

        boolean hasNext = false;
        Long nextCursor = null;

        if (postsList.size() > pageSize) {
            hasNext = true;
            postsList = postsList.subList(0, pageSize);
            nextCursor = postsList.getLast().getId();
        }

        // Batch toàn bộ reaction và hồ sơ trước khi map DTO, tuyệt đối không query trong vòng lặp.
        Map<Long, ReactionType> reactionByPostId = loadPostReactions(currentUserId, postsList);
        Map<Long, UserProfile> profileByUserId = loadProfilesForPosts(postsList);
        Set<Long> editableNotePostIds = lecturerNoteAccess.findEditablePostIds(viewer, postsList);

        List<PostResponseDto> items = postsList.stream()
                .map(post -> mapToPostResponseDto(
                        post,
                        reactionByPostId.get(post.getId()),
                        profileByUserId,
                        editableNotePostIds.contains(post.getId())))
                .collect(Collectors.toList());

        return CursorResponse.<PostResponseDto>builder()
                .items(items)
                .pagination(CursorPaginationDto.builder()
                        .after(nextCursor)
                        .hasNext(hasNext)
                        .build())
                .build();
    }

    // --- Helper Methods ---

    private static void validateImageLimit(List<MediaItem> requested, List<MediaItem> existing) {
        long requestedImageCount = countImages(requested);
        // Allow older posts to keep or reduce their current image count.
        if (requestedImageCount > MAX_POST_IMAGES && requestedImageCount > countImages(existing)) {
            throw new AppException(ResponseCode.INVALID_PARAMETER_VALUE, "Mỗi bài đăng tối đa " + MAX_POST_IMAGES + " ảnh.");
        }
    }

    private static long countImages(List<MediaItem> mediaItems) {
        if (mediaItems == null) return 0;
        return mediaItems.stream()
                .filter(Objects::nonNull)
                .filter(item -> item.type() == MediaType.IMAGE || item.type() == null)
                .count();
    }

    private List<String> extractMediaKeys(List<MediaItem> mediaItems) {
        if (mediaItems == null || mediaItems.isEmpty())
            return Collections.emptyList();
        return mediaItems.stream()
                .map(item -> {
                    if (item.key() != null && !item.key().isBlank()) {
                        return item.key();
                    }
                    return item.url();
                })
                .filter(Objects::nonNull)
                .filter(s -> !s.isBlank())
                .collect(Collectors.toList());
    }

    private void confirmMediaItemsPermanent(List<MediaItem> mediaItems) {
        List<String> keys = extractMediaKeys(mediaItems).stream()
                .filter(key -> !lectureVideoUploadService.isLectureUploadKey(key))
                .toList();
        if (!keys.isEmpty()) {
            mediaService.confirmMediaPermanent(keys);
        }
    }

    private boolean isNotLecturerAndAdmin(String roleStr) {
        if (roleStr == null)
            return true;
        return !UserRole.LECTURER.name().equalsIgnoreCase(roleStr) && !UserRole.ADMIN.name().equalsIgnoreCase(roleStr);
    }

    private PostResponseDto mapToPostResponseDto(Post post) {
        return mapToPostResponseDto(post, null);
    }

    private PostResponseDto mapToPostResponseDto(Post post, ReactionType myReaction) {
        List<Post> posts = List.of(post);
        boolean canEditLecturerNote = lecturerNoteAccess.findEditablePostIds(CurrentActor.getCurrentUserPayload(), posts)
                .contains(post.getId());
        return mapToPostResponseDto(post, myReaction, loadProfilesForPosts(posts), canEditLecturerNote);
    }

    private PostResponseDto mapToPostResponseDto(
            Post post,
            ReactionType myReaction,
            Map<Long, UserProfile> profileByUserId,
            boolean canEditLecturerNote) {
        boolean approvalPost = post.getPostType() == PostType.QUESTION_APPROVED_NOTIFICATION;
        AuthorDto authorDto = approvalPost
                ? AuthorDto.getSystemAuthor()
                : mapUserToAuthorDto(post.getPoster(), profileByUserId);
        User notedLecturer = post.getNotedLecturer();
        AuthorDto notedLecturerDto = approvalPost && post.getLecturerNote() != null && notedLecturer != null
                ? AuthorDto.fromUser(notedLecturer, profileByUserId.get(notedLecturer.getId())) : null;

        return PostResponseDto.builder()
                .postId(post.getId())
                .content(post.getContent())
                .postType(post.getPostType())
                .mediaUrls(post.getMediaUrls())
                .visibility(post.getVisibility())
                .author(authorDto)
                .reactCount(post.getReactCount())
                .commentCount(post.getCommentCount())
                .reactedByMe(myReaction != null)
                .myReaction(myReaction)
                .createdAt(post.getCreatedAt())
                .updatedAt(post.getUpdatedAt())
                .lecturerNote(approvalPost ? post.getLecturerNote() : null)
                .canEditLecturerNote(canEditLecturerNote)
                .lecturerNoteAddedAt(approvalPost ? post.getLecturerNoteAddedAt() : null)
                .notedLecturer(notedLecturerDto)
                .subjectId(post.getSubject() != null ? post.getSubject().getId() : null)
                .subjectName(post.getSubject() != null ? post.getSubject().getName() : null)
                .subjectCode(post.getSubject() != null ? post.getSubject().getCode() : null)
                .sessionId(post.getSession() != null ? post.getSession().getId() : null)
                .build();
    }

    private Map<Long, UserProfile> loadProfilesForPosts(List<Post> posts) {
        Set<Long> userIds = new HashSet<>();
        for (Post post : posts) {
            if (post.getPostType() != PostType.QUESTION_APPROVED_NOTIFICATION && post.getPoster() != null) {
                userIds.add(post.getPoster().getId());
            }
            if (post.getNotedLecturer() != null) {
                userIds.add(post.getNotedLecturer().getId());
            }
        }
        if (userIds.isEmpty()) {
            return Collections.emptyMap();
        }
        return userProfileRepository.findAllById(userIds).stream()
                .collect(Collectors.toMap(UserProfile::getUserId, profile -> profile));
    }

    private Map<Long, ReactionType> loadPostReactions(Long viewerId, List<Post> posts) {
        if (posts.isEmpty()) {
            return Map.of();
        }
        List<Long> ids = posts.stream().map(Post::getId).toList();
        return reactRepository.findUserReactsByTargetIds(viewerId, InteractionTargetType.POST, ids).stream()
                .filter(react -> react.getReactionType() != null)
                .collect(Collectors.toMap(React::getTargetId, React::getReactionType, (existing, ignored) -> existing));
    }

    private VideoPostItemDto mapToVideoPostItemDto(Post post, Map<Long, UserProfile> profileMap, ReactionType reaction) {
        return VideoPostItemDto.builder()
                .postId(post.getId())
                .content(post.getContent())
                .visibility(post.getVisibility())
                .reactCount(post.getReactCount())
                .commentCount(post.getCommentCount())
                .reactedByMe(reaction != null)
                .myReaction(reaction)
                .mediaUrls(post.getMediaUrls())
                .author(mapUserToAuthorDto(post.getPoster(), profileMap))
                .createdAt(post.getCreatedAt())
                .updatedAt(post.getUpdatedAt())
                .subjectId(post.getSubject() != null ? post.getSubject().getId() : null)
                .subjectName(post.getSubject() != null ? post.getSubject().getName() : null)
                .subjectCode(post.getSubject() != null ? post.getSubject().getCode() : null)
                .build();
    }

    private AuthorDto mapUserToAuthorDto(User user, Map<Long, UserProfile> profileByUserId) {
        if (user == null) {
            return AuthorDto.getSystemAuthor();
        }
        return AuthorDto.fromUserWithRole(user, profileByUserId.get(user.getId()));
    }
}

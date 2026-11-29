package com.frozenheart.backend.modules.post.service.impl;

import com.frozenheart.backend.core.dto.jwt.JwtPayload;
import com.frozenheart.backend.core.constant.ResponseCode;
import com.frozenheart.backend.core.dto.pagination.CursorResponse;
import com.frozenheart.backend.core.entity.media.MediaItem;
import com.frozenheart.backend.core.entity.media.MediaType;
import com.frozenheart.backend.core.entity.post.Post;
import com.frozenheart.backend.core.entity.post.PostType;
import com.frozenheart.backend.core.entity.post.PostVisibility;
import com.frozenheart.backend.core.entity.session.Session;
import com.frozenheart.backend.core.entity.session.SessionStatus;
import com.frozenheart.backend.core.entity.socialinteraction.InteractionTargetType;
import com.frozenheart.backend.core.entity.socialinteraction.React;
import com.frozenheart.backend.core.entity.socialinteraction.ReactionType;
import com.frozenheart.backend.core.entity.user.User;
import com.frozenheart.backend.core.entity.user.UserProfile;
import com.frozenheart.backend.core.entity.user.UserRole;
import com.frozenheart.backend.core.exception.AppException;
import com.frozenheart.backend.core.util.MetricService;
import com.frozenheart.backend.modules.activityfeed.service.ActivityFeedService;
import com.frozenheart.backend.modules.socialgraph.friendship.repository.FriendshipRepository;
import com.frozenheart.backend.modules.media.service.MediaService;
import com.frozenheart.backend.modules.media.service.LectureVideoUploadService;
import com.frozenheart.backend.modules.post.dto.CreatePostRequest;
import com.frozenheart.backend.modules.post.dto.PostResponseDto;
import com.frozenheart.backend.modules.post.dto.UpdateLecturerNoteRequest;
import com.frozenheart.backend.modules.post.dto.UpdatePostRequest;
import com.frozenheart.backend.modules.post.repository.PostRepository;
import com.frozenheart.backend.modules.post.service.LecturerNoteAccess;
import com.frozenheart.backend.modules.session.repository.SubjectRepository;
import com.frozenheart.backend.modules.socialinteraction.repository.ReactRepository;
import com.frozenheart.backend.modules.socialgraph.block.repository.BlockRepository;
import com.frozenheart.backend.modules.user.repository.UserProfileRepository;
import com.frozenheart.backend.modules.user.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PostServiceImplTest {

    @Mock PostRepository postRepository;
    @Mock UserRepository userRepository;
    @Mock UserProfileRepository userProfileRepository;
    @Mock SubjectRepository subjectRepository;
    @Mock MediaService mediaService;
    @Mock LectureVideoUploadService lectureVideoUploadService;
    @Mock ActivityFeedService activityFeedService;
    @Mock ApplicationEventPublisher eventPublisher;
    @Mock BlockRepository blockRepository;
    @Mock FriendshipRepository friendshipRepository;
    @Mock ReactRepository reactRepository;
    @Mock MetricService metricService;

    private PostServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new PostServiceImpl(postRepository, userRepository, userProfileRepository, subjectRepository,
                mediaService, lectureVideoUploadService, activityFeedService, eventPublisher, blockRepository, friendshipRepository,
                reactRepository, metricService, new LecturerNoteAccess(postRepository));
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void creatingPostWithElevenImagesFailsBeforeMediaIsMadePermanent() {
        setCurrentUser(7L);
        when(userRepository.findById(7L)).thenReturn(Optional.of(post(42L, 7L).getPoster()));
        var request = CreatePostRequest.builder().mediaUrls(images(11)).build();

        var error = assertThrows(AppException.class, () -> service.createPost(request));

        assertEquals(ResponseCode.INVALID_PARAMETER_VALUE, error.getResponseCode());
        verifyNoInteractions(lectureVideoUploadService, mediaService, postRepository);
    }

    @Test
    void creatingPostWithTenImagesAndVideoConfirmsAllAttachments() {
        setCurrentUser(7L);
        var video = new MediaItem("posts/video.mp4", "https://example.test/video.mp4", MediaType.VIDEO,
                null, null, null, null, null, null);
        var media = Stream.concat(images(10).stream(), Stream.of(video)).toList();
        when(userRepository.findById(7L)).thenReturn(Optional.of(post(42L, 7L).getPoster()));
        when(lectureVideoUploadService.preparePostMedia(media, null, false, 7L)).thenReturn(media);
        when(postRepository.save(any(Post.class))).thenAnswer(invocation -> {
            Post saved = invocation.getArgument(0);
            saved.setId(42L);
            return saved;
        });

        var response = service.createPost(CreatePostRequest.builder().mediaUrls(media).build());

        assertEquals(media, response.getMediaUrls());
        verify(mediaService).validatePostVideos(media, null);
        verify(mediaService).confirmMediaPermanent(media.stream().map(MediaItem::key).toList());
    }

    @Test
    void editingOlderPostCanKeepButCannotIncreaseAnImageCountAboveTen() {
        setCurrentUser(7L);
        var post = post(42L, 7L);
        post.setPostType(PostType.SOCIAL_POST);
        var existing = images(11);
        post.setMediaUrls(existing);
        when(postRepository.findByIdAndDeletedAtIsNull(42L)).thenReturn(Optional.of(post));
        var oversized = UpdatePostRequest.builder().mediaUrls(images(12)).build();

        var error = assertThrows(AppException.class, () -> service.updatePost(42L, oversized));
        assertEquals(ResponseCode.INVALID_PARAMETER_VALUE, error.getResponseCode());
        verifyNoInteractions(lectureVideoUploadService, mediaService);

        when(lectureVideoUploadService.preparePostMedia(existing, existing, false, 7L)).thenReturn(existing);
        when(postRepository.save(post)).thenReturn(post);
        service.updatePost(42L, UpdatePostRequest.builder().content("Nội dung mới").mediaUrls(existing).build());
        verify(mediaService).validatePostVideos(existing, existing);
        assertEquals(existing, post.getMediaUrls());
        assertEquals("Nội dung mới", post.getContent());
    }

    private static List<MediaItem> images(int count) {
        return IntStream.rangeClosed(1, count)
                .mapToObj(index -> MediaItem.of("https://example.test/image-" + index + ".jpg"))
                .toList();
    }

    @Test
    void lectureVideoListUsesViewerAndSubjectBeforeApplyingPageLimit() {
        setCurrentUser(7L);
        when(postRepository.findVisibleLectureVideos(7L, false, 12L, 45L, PageRequest.of(0, 3)))
                .thenReturn(List.of(post(44L, 9L), post(40L, 9L), post(39L, 9L)));
        when(reactRepository.findUserReactsByTargetIds(7L, InteractionTargetType.POST, List.of(44L, 40L)))
                .thenReturn(List.of(react(40L, ReactionType.LOVE)));

        var response = service.getVideoPosts(12L, 45L, 2);

        assertEquals(2, response.items().size());
        assertEquals(40L, response.pagination().after());
        assertTrue(response.pagination().hasNext());
        assertFalse(response.items().getFirst().isReactedByMe());
        assertNull(response.items().getFirst().getMyReaction());
        assertEquals("STUDENT", response.items().getFirst().getAuthor().getRole());
        assertTrue(response.items().getLast().isReactedByMe());
        assertEquals(ReactionType.LOVE, response.items().getLast().getMyReaction());
        verify(reactRepository).findUserReactsByTargetIds(7L, InteractionTargetType.POST, List.of(44L, 40L));
    }

    @Test
    void lectureVideoDetailRejectsViewerWhoHasNotEnrolled() {
        setCurrentUser(7L);
        Post video = post(42L, 9L);
        video.setPostType(PostType.LEARNING_VIDEO);
        when(postRepository.findByIdAndDeletedAtIsNull(42L)).thenReturn(Optional.of(video));

        AppException error = assertThrows(AppException.class, () -> service.getPostById(42L));

        assertEquals(ResponseCode.ACCESS_DENIED, error.getResponseCode());
        verify(postRepository).canViewLectureVideo(42L, 7L, false);
        verifyNoInteractions(reactRepository, userProfileRepository);
    }

    @ParameterizedTest(name = "GET detail preserves reaction {0}")
    @MethodSource("reactionCases")
    void getPostByIdReturnsExactReactionAfterReload(ReactionType reactionType) {
        long userId = 7L;
        long postId = 42L;
        setCurrentUser(userId);
        Post post = post(postId, userId);

        when(postRepository.findByIdAndDeletedAtIsNull(postId)).thenReturn(Optional.of(post));
        when(reactRepository.findByUserIdAndTargetTypeAndTargetId(
                userId, InteractionTargetType.POST, postId))
                .thenReturn(reactionType == null
                        ? Optional.empty()
                        : Optional.of(react(postId, reactionType)));
        when(userProfileRepository.findAllById(any())).thenReturn(List.of(profile(userId)));

        PostResponseDto response = service.getPostById(postId);

        assertEquals(reactionType, response.getMyReaction());
        assertEquals(reactionType != null, response.isReactedByMe());
        assertEquals(userId, response.getAuthor().getUserId());
        assertEquals("STUDENT", response.getAuthor().getRole());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(longs = 9L)
    void sessionClassLecturerCanSaveNoteRegardlessOfReviewer(Long reviewerId) {
        setCurrentUser(7L, UserRole.LECTURER);
        Post post = approvalPost(reviewerId);
        when(postRepository.findApprovalPostIdsForLecturer(List.of(42L), 7L)).thenReturn(List.of(42L));
        when(postRepository.findByIdAndDeletedAtIsNull(42L)).thenReturn(Optional.of(post));
        when(postRepository.save(post)).thenReturn(post);
        when(userRepository.getReferenceById(7L)).thenReturn(User.builder().id(7L).role(UserRole.LECTURER).build());

        var response = service.getPostById(42L);
        assertTrue(response.isCanEditLecturerNote());
        assertEquals("Hệ thống", response.getAuthor().getFullName());
        assertEquals("SYSTEM", response.getAuthor().getRole());
        assertNull(response.getAuthor().getUserId());
        assertEquals("/assets/system-avatar.png", response.getAuthor().getAvatarUrl());
        assertNull(response.getAuthor().getFrameUrl());
        service.updateLecturerNote(42L, UpdateLecturerNoteRequest.builder().content("Ghi chú").build());

        assertEquals("Ghi chú", post.getLecturerNote());
        assertEquals(7L, post.getNotedLecturer().getId());
        verify(postRepository).save(post);
    }

    @ParameterizedTest
    @MethodSource("deniedNoteCases")
    void cannotSaveNoteOutsideSessionClassOrApprovalPost(UserRole role, Post post) {
        setCurrentUser(7L, role);
        when(postRepository.findByIdAndDeletedAtIsNull(42L)).thenReturn(Optional.of(post));

        assertFalse(service.getPostById(42L).isCanEditLecturerNote());
        AppException error = assertThrows(AppException.class, () -> service.updateLecturerNote(
                42L, UpdateLecturerNoteRequest.builder().content("Ghi chú").build()));

        assertEquals(ResponseCode.ACCESS_DENIED, error.getResponseCode());
        assertNull(post.getLecturerNote());
        verifyNoInteractions(eventPublisher);
    }

    private static Stream<Arguments> deniedNoteCases() {
        return Stream.of(
                Arguments.of(UserRole.LECTURER, approvalPost(7L)),
                Arguments.of(UserRole.LECTURER, approvalPost(null)),
                Arguments.of(UserRole.ADMIN, approvalPost(7L)),
                Arguments.of(UserRole.STUDENT, approvalPost(7L)),
                Arguments.of(UserRole.LECTURER, Post.builder().id(42L).postType(PostType.SOCIAL_POST).build()));
    }

    private static Post approvalPost(Long reviewerId) {
        Session session = new Session();
        session.setStatus(SessionStatus.RESOLVED);
        session.setProposer(User.builder().id(5L).role(UserRole.STUDENT).build());
        if (reviewerId != null) session.setReviewer(User.builder().id(reviewerId).role(UserRole.LECTURER).build());
        return Post.builder().id(42L).postType(PostType.QUESTION_APPROVED_NOTIFICATION).session(session).build();
    }

    @Test
    void getUserPostsRejectsBlockedViewerBeforeReadingPosts() {
        setCurrentUser(7L);
        when(blockRepository.isBlockedBetween(7L, 8L)).thenReturn(true);

        AppException error = assertThrows(AppException.class, () -> service.getUserPosts(8L, null, 10));

        assertEquals(ResponseCode.USER_IS_BLOCKED, error.getResponseCode());
        verifyNoInteractions(postRepository, friendshipRepository, reactRepository);
    }

    @Test
    void getMyPostsLoadsReactionTypesAndProfilesInBatches() {
        long userId = 7L;
        Post firstPost = post(42L, userId);
        Post secondPost = post(41L, userId);
        setCurrentUser(userId);

        when(postRepository.findByPosterIdAndIdLessThanAndDeletedAtIsNullOrderByIdDesc(
                eq(userId), eq(Long.MAX_VALUE), any(Pageable.class)))
                .thenReturn(List.of(firstPost, secondPost));
        when(reactRepository.findUserReactsByTargetIds(
                userId, InteractionTargetType.POST, List.of(42L, 41L)))
                .thenReturn(List.of(react(42L, ReactionType.LOVE)));
        when(userProfileRepository.findAllById(any())).thenReturn(List.of(profile(userId)));

        CursorResponse<PostResponseDto> response = service.getMyPosts(null, 10);

        assertEquals(2, response.items().size());
        assertEquals(ReactionType.LOVE, response.items().get(0).getMyReaction());
        assertTrue(response.items().get(0).isReactedByMe());
        assertNull(response.items().get(1).getMyReaction());
        assertFalse(response.items().get(1).isReactedByMe());
        verify(reactRepository).findUserReactsByTargetIds(
                userId, InteractionTargetType.POST, List.of(42L, 41L));
        verify(userProfileRepository).findAllById(any());
    }

    private static Stream<Arguments> reactionCases() {
        return Stream.of(
                Arguments.of((ReactionType) null),
                Arguments.of(ReactionType.LIKE),
                Arguments.of(ReactionType.LOVE),
                Arguments.of(ReactionType.WOW));
    }

    private void setCurrentUser(long userId) {
        setCurrentUser(userId, UserRole.STUDENT);
    }

    private void setCurrentUser(long userId, UserRole role) {
        JwtPayload payload = JwtPayload.builder()
                .userId(userId)
                .role(role.name())
                .build();
        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken("student", null, List.of());
        authentication.setDetails(payload);
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }

    private Post post(long postId, long authorId) {
        User author = User.builder()
                .id(authorId)
                .email("student@example.com")
                .role(UserRole.STUDENT)
                .build();
        return Post.builder()
                .id(postId)
                .poster(author)
                .postType(PostType.SOCIAL_POST)
                .visibility(PostVisibility.PUBLIC)
                .reactCount(5)
                .commentCount(2)
                .build();
    }

    private React react(long postId, ReactionType reactionType) {
        React react = new React();
        react.setTargetId(postId);
        react.setTargetType(InteractionTargetType.POST);
        react.setReactionType(reactionType);
        return react;
    }

    private UserProfile profile(long userId) {
        return UserProfile.builder()
                .userId(userId)
                .fullName("Student")
                .build();
    }
}

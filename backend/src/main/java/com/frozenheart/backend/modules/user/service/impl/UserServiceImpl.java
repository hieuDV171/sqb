package com.frozenheart.backend.modules.user.service.impl;

import com.frozenheart.backend.core.security.CurrentActor;
import com.frozenheart.backend.core.entity.socialinteraction.Friendship;
import com.frozenheart.backend.core.entity.socialinteraction.FriendshipStatus;
import com.frozenheart.backend.modules.user.dto.Relationship;
import com.frozenheart.backend.persistence.socialgraph.follow.FollowRepository;
import com.frozenheart.backend.persistence.socialgraph.friendship.FriendshipRepository;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import com.frozenheart.backend.core.constant.ResponseCode;
import com.frozenheart.backend.core.constant.Time;
import com.frozenheart.backend.core.dto.event.EntitySearchSyncEvent;
import com.frozenheart.backend.core.dto.event.MediaCleanupEvent;
import com.frozenheart.backend.core.dto.jwt.JwtPayload;
import com.frozenheart.backend.core.entity.user.Gender;
import com.frozenheart.backend.core.entity.user.UserGamification;
import com.frozenheart.backend.persistence.gamification.UserGamificationRepository;
import com.frozenheart.backend.core.entity.user.UserProfile;
import com.frozenheart.backend.core.exception.AppException;
import com.frozenheart.backend.modules.media.service.MediaService;
import com.frozenheart.backend.modules.user.dto.ProfileResponse;
import com.frozenheart.backend.modules.user.dto.UpdateProfileRequest;
import com.frozenheart.backend.persistence.user.UserProfileRepository;
import com.frozenheart.backend.persistence.user.UserRepository;
import com.frozenheart.backend.modules.user.service.UserService;

import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserProfileRepository userProfileRepository;
    private final UserGamificationRepository userGamificationRepository;
    private final FollowRepository followRepository;
    private final FriendshipRepository friendshipRepository;
    private final UserRepository userRepository;
    private final MediaService mediaService;

    private final ApplicationEventPublisher eventPublisher;

    @Override
    @Transactional(readOnly = true)
    public ProfileResponse getMyProfile() {
        JwtPayload jwtPayload = CurrentActor.getCurrentUserPayload();
        Long userId = jwtPayload.getUserId();

        UserProfile userProfile = userProfileRepository.findByUserIdWithUser(userId)
                .orElseThrow(() -> new AppException(ResponseCode.USER_NOT_FOUND));

        if (!userProfile.getUser().isActive()) {
            throw new AppException(ResponseCode.ACCOUNT_NOT_ACTIVE);
        }

        return buildMyProfileResponse(userProfile);
    }

    @Override
    @Transactional(readOnly = true)
    public ProfileResponse getUserProfile(Long userId) {
        Long currentUserId = CurrentActor.getCurrentUserPayload().getUserId();

        if (Objects.equals(currentUserId, userId)) {
            return getMyProfile();
        }

        UserProfile userProfile = userProfileRepository.findByUserIdWithUser(userId)
                .orElseThrow(() -> new AppException(ResponseCode.USER_NOT_FOUND));

        if (!userProfile.getUser().isActive()) {
            throw new AppException(ResponseCode.ACCOUNT_NOT_ACTIVE);
        }

        Friendship friendship = friendshipRepository.findFriendshipsBetween(currentUserId, userId)
                .orElse(Friendship.builder()
                        .status(FriendshipStatus.NONE)
                        .build());

        Relationship relationships = Relationship.builder()
                // userId có đang được currentUserId theo dõi không
                .isFollowed(followRepository.existsByFollowerIdAndFollowedUserId(currentUserId, userId))

                // userId có đang theo dõi currentUserId không
                .isFollowing(followRepository.existsByFollowerIdAndFollowedUserId(userId, currentUserId))
                .isFriend(friendship.getStatus().equals(FriendshipStatus.ACCEPTED))
                .friendRequestStatus(friendship.getStatus())
                .build();

        return ProfileResponse.builder()
                .userId(userProfile.getUser().getId())
                .fullName(userProfile.getFullName())
                .avatarUrl(userProfile.getAvatarUrl())
                .coverUrl(userProfile.getCoverUrl())
                .frameUrl(userProfile.getAvatarFrameUrl())
                .gender(userProfile.getGender() == Gender.PREFER_NOT_TO_SAY ? null : userProfile.getGender())
                .bio(userProfile.getBio())
                .schoolFaculty(userProfile.getSchoolFaculty())
                .major(userProfile.getMajor())
                .className(userProfile.getClassName())
                .studentLecturerCode(userProfile.getStudentLecturerCode())
                .role(userProfile.getUser().getRole())
                .timezone(Time.canonicalTimezoneId(userProfile.getTimezone()))
                .totalProposedQuestions(userProfile.getTotalProposedQuestion())
                .gamificationPoints(getPublicPoints(userProfile.getUser().getId()))
                .badgesCount(userProfile.getBadgesCount())
                .friendsCount(userProfile.getFriendsCount())
                .followersCount(userProfile.getFollowersCount())
                .followingCount(userProfile.getFollowingCount())
                .relationships(relationships)
                .build();
    }

    @Override
    @Transactional
    public ProfileResponse updateMyProfile(UpdateProfileRequest request) {
        Long userId = CurrentActor.getCurrentUserPayload().getUserId();

        UserProfile userProfile = userProfileRepository.findByUserIdWithUser(userId)
                .orElseThrow(() -> new AppException(ResponseCode.USER_NOT_FOUND));

        if (!userProfile.getUser().isActive()) {
            throw new AppException(ResponseCode.ACCOUNT_NOT_ACTIVE);
        }

        if (request.fullName() == null && request.avatarUrl() == null && request.coverUrl() == null
                && request.bio() == null && request.timezone() == null
                && request.gender() == null && request.dateOfBirth() == null) {
            throw new AppException(ResponseCode.MISSING_REQUIRED_PARAMETER,
                    "Vui lòng cung cấp ít nhất một thông tin cần cập nhật");
        }

        List<String> mediaToConfirm = new ArrayList<>();
        List<String> mediaToDelete = new ArrayList<>();

        if (request.fullName() != null && !request.fullName().isBlank()) {
            userProfile.setFullName(request.fullName().trim());
        }
        if (request.avatarUrl() != null) {
            String oldAvatar = userProfile.getAvatarUrl();
            if (oldAvatar != null && !oldAvatar.isBlank() && !oldAvatar.equals(request.avatarUrl())) {
                mediaToDelete.add(oldAvatar);
            }
            userProfile.setAvatarUrl(request.avatarUrl());
            if (!request.avatarUrl().isBlank()) {
                mediaToConfirm.add(request.avatarUrl());
            }
        }
        if (request.coverUrl() != null) {
            String oldCover = userProfile.getCoverUrl();
            if (oldCover != null && !oldCover.isBlank() && !oldCover.equals(request.coverUrl())) {
                mediaToDelete.add(oldCover);
            }
            userProfile.setCoverUrl(request.coverUrl());
            if (!request.coverUrl().isBlank()) {
                mediaToConfirm.add(request.coverUrl());
            }
        }
        if (!mediaToConfirm.isEmpty()) {
            mediaService.confirmMediaPermanent(mediaToConfirm);
        }
        if (!mediaToDelete.isEmpty()) {
            eventPublisher.publishEvent(MediaCleanupEvent.of(mediaToDelete));
        }
        if (request.gender() != null) {
            userProfile.setGender(request.gender());
        }
        if (request.dateOfBirth() != null) {
            userProfile.setDateOfBirth(request.dateOfBirth());
        }
        if (request.bio() != null) {
            userProfile.setBio(request.bio().trim());
        }
        if (request.timezone() != null && !request.timezone().isBlank()) {
            try {
                userProfile.setTimezone(Time.parseTimezoneId(request.timezone()));
            } catch (Exception e) {
                throw new AppException(ResponseCode.INVALID_PARAMETER_VALUE, "Múi giờ không hợp lệ");
            }
        } else {
            userProfile.setTimezone(Time.canonicalTimezoneId(userProfile.getTimezone()));
        }
        userProfile.getUser().setUpdatedAt(Instant.now());

        userRepository.save(userProfile.getUser());
        userProfileRepository.save(userProfile);
        eventPublisher.publishEvent(EntitySearchSyncEvent.upsert(EntitySearchSyncEvent.EntityType.USER, userId));

        return buildMyProfileResponse(userProfile);
    }

    private ProfileResponse buildMyProfileResponse(UserProfile userProfile) {

        boolean profileCompleted = userProfile.isProfileCompleted();

        return ProfileResponse.builder()
                .userId(userProfile.getUser().getId())
                .email(userProfile.getUser().getEmail())
                .fullName(userProfile.getFullName())
                .avatarUrl(userProfile.getAvatarUrl())
                .coverUrl(userProfile.getCoverUrl())
                .frameUrl(userProfile.getAvatarFrameUrl())
                .gender(userProfile.getGender())
                .dateOfBirth(userProfile.getDateOfBirth())
                .bio(userProfile.getBio())
                .schoolFaculty(userProfile.getSchoolFaculty())
                .major(userProfile.getMajor())
                .className(userProfile.getClassName())
                .studentLecturerCode(userProfile.getStudentLecturerCode())
                .role(userProfile.getUser().getRole())
                .timezone(Time.canonicalTimezoneId(userProfile.getTimezone()))
                .profileCompleted(profileCompleted)
                .verified(userProfile.getUser().isVerified())
                .hiddenChatPinConfigured(userProfile.getHiddenChatPin() != null && !userProfile.getHiddenChatPin().isBlank())
                .totalProposedQuestions(userProfile.getTotalProposedQuestion())
                .gamificationPoints(getPublicPoints(userProfile.getUser().getId()))
                .badgesCount(userProfile.getBadgesCount())
                .friendsCount(userProfile.getFriendsCount())
                .followersCount(userProfile.getFollowersCount())
                .followingCount(userProfile.getFollowingCount())
                .createdAt(userProfile.getUser().getCreatedAt())
                .relationships(null)
                .build();
    }

    private double getPublicPoints(Long userId) {
        if (userId == null) {
            return 0.0;
        }
        return userGamificationRepository.findById(userId)
                .map(UserGamification::getPublicPoints)
                .orElse(0.0);
    }

}

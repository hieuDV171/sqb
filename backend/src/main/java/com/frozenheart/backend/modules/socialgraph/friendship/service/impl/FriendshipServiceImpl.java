package com.frozenheart.backend.modules.socialgraph.friendship.service.impl;

import com.frozenheart.backend.core.security.CurrentActor;
import com.frozenheart.backend.modules.notification.service.SocialNotificationService;

import com.frozenheart.backend.core.constant.ResponseCode;
import com.frozenheart.backend.core.dto.pagination.CursorPaginationDto;
import com.frozenheart.backend.core.dto.pagination.TimestampCursor;
import com.frozenheart.backend.core.entity.badge.BadgeTriggerEvent;
import com.frozenheart.backend.core.entity.socialinteraction.Friendship;
import com.frozenheart.backend.core.entity.socialinteraction.FriendshipId;
import com.frozenheart.backend.core.entity.socialinteraction.FriendshipStatus;
import com.frozenheart.backend.core.entity.user.User;
import com.frozenheart.backend.core.entity.user.UserProfile;
import com.frozenheart.backend.core.exception.AppException;
import com.frozenheart.backend.modules.badge.service.BadgeService;
import com.frozenheart.backend.modules.socialgraph.follow.service.FollowService;
import com.frozenheart.backend.modules.socialgraph.friendship.dto.*;
import com.frozenheart.backend.persistence.socialgraph.friendship.FriendshipRepository;
import com.frozenheart.backend.modules.socialgraph.friendship.service.FriendshipService;
import com.frozenheart.backend.core.dto.social.AuthorDto;
import com.frozenheart.backend.persistence.socialgraph.block.BlockRepository;
import com.frozenheart.backend.persistence.user.UserProfileRepository;
import com.frozenheart.backend.persistence.user.UserRepository;
import com.frozenheart.backend.modules.user.service.CounterMetricsService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class FriendshipServiceImpl implements FriendshipService {

        private final FriendshipRepository friendshipRepository;
        private final UserRepository userRepository;
        private final UserProfileRepository userProfileRepository;
        private final BlockRepository blockRepository;
        private final CounterMetricsService counterMetricsService;
        private final FollowService followService;
        private final BadgeService badgeService;
        private final SocialNotificationService notifications;

        @Override
        @Transactional
        public FriendshipResponseDto sendFriendRequest(SendFriendRequestDto request) {
                Long requesterId = CurrentActor.getCurrentUserPayload().getUserId();
                Long addresseeId = request.getAddresseeId();

                if (Objects.equals(requesterId, addresseeId)) {
                        throw new AppException(ResponseCode.CANNOT_INTERACT_WITH_SELF,
                                        "Không thể gửi lời mời kết bạn cho chính mình");
                }

                User requester = userRepository.findById(requesterId)
                                .orElseThrow(() -> new AppException(ResponseCode.USER_NOT_FOUND));
                User addressee = userRepository.findById(addresseeId)
                                .orElseThrow(() -> new AppException(ResponseCode.USER_NOT_FOUND));

                if (requester.getRole() != addressee.getRole()) {
                        throw new AppException(ResponseCode.ACTION_NOT_ALLOWED,
                                        "Chỉ hai tài khoản cùng vai trò mới có thể kết bạn");
                }

                friendshipRepository.lockPair(requesterId, addresseeId);
                if (blockRepository.isBlockedBetween(requesterId, addresseeId)) {
                        throw new AppException(ResponseCode.USER_IS_BLOCKED,
                                        "Không thể tương tác do mối quan hệ bị chặn");
                }

                Optional<Friendship> existingOpt = friendshipRepository.findFriendshipsBetweenForUpdate(requesterId,
                                addresseeId);

                if (existingOpt.isPresent()) {
                        Friendship existing = existingOpt.get();
                        if (existing.getStatus() == FriendshipStatus.ACCEPTED) {
                                throw new AppException(ResponseCode.ALREADY_FRIENDS, "Hai người đã là bạn bè của nhau");
                        }
                        if (existing.getStatus() == FriendshipStatus.PENDING) {
                                if (Objects.equals(existing.getSender().getId(), requesterId)) {
                                        throw new AppException(ResponseCode.FRIEND_REQUEST_PENDING,
                                                        "Bạn đã gửi lời mời kết bạn cho người này rồi");
                                } else {
                                        // Người kia đã gửi lời mời cho mình trước đó -> Tự động chấp nhận
                                        Friendship saved = acceptPendingRequest(existing);

                                        // Tự động follow addressee (nếu chưa follow)
                                        followService.followUser(addresseeId);

                                        return mapToResponseDto(saved);
                                }
                        }
                }

                Instant now = Instant.now();
                FriendshipId friendshipId = new FriendshipId(requesterId, addresseeId);
                Friendship newFriendship = Friendship.builder()
                                .id(friendshipId)
                                .sender(requester)
                                .receiver(addressee)
                                .status(FriendshipStatus.PENDING)
                                .createdAt(now)
                                .build();

                Friendship saved = friendshipRepository.save(newFriendship);
                notifications.requested(saved);

                // Tự động follow addressee khi gửi lời mời kết bạn (nếu chưa follow)
                followService.followUser(addresseeId);

                return mapToResponseDto(saved);
        }

        @Override
        @Transactional
        public FriendshipResponseDto acceptFriendRequest(AcceptFriendRequestDto request) {
                Long currentUserId = CurrentActor.getCurrentUserPayload().getUserId();
                Long requesterId = request.getRequesterId();

                if (blockRepository.isBlockedBetween(currentUserId, requesterId)) {
                        throw new AppException(ResponseCode.USER_IS_BLOCKED,
                                        "Không thể tương tác do mối quan hệ bị chặn");
                }

                Friendship friendship = friendshipRepository.findFriendshipsBetweenForUpdate(requesterId, currentUserId)
                                .orElseThrow(() -> new AppException(ResponseCode.RESOURCE_NOT_FOUND,
                                                "Không tìm thấy lời mời kết bạn"));

                if (friendship.getStatus() != FriendshipStatus.PENDING
                                || !Objects.equals(friendship.getReceiver().getId(), currentUserId)) {
                        throw new AppException(ResponseCode.ACTION_NOT_ALLOWED,
                                        "Bạn không có quyền chấp nhận lời mời kết bạn này");
                }

                if (friendship.getSender().getRole() != friendship.getReceiver().getRole()) {
                        throw new AppException(ResponseCode.ACTION_NOT_ALLOWED,
                                        "Chỉ người dùng đồng cấp (cùng vai trò) mới có thể chấp nhận kết bạn");
                }

                Friendship saved = acceptPendingRequest(friendship);

                // Tự động follow requester khi chấp nhận lời mời kết bạn (nếu chưa follow)
                followService.followUser(requesterId);

                return mapToResponseDto(saved);
        }

        private Friendship acceptPendingRequest(Friendship friendship) {
                friendship.setStatus(FriendshipStatus.ACCEPTED);
                friendship.setAcceptedAt(Instant.now());
                Friendship saved = friendshipRepository.save(friendship);
                notifications.accepted(saved);

                User receiver = saved.getReceiver();
                User sender = saved.getSender();
                counterMetricsService.incrementFriendsCount(receiver.getId(), 1);
                counterMetricsService.incrementFriendsCount(sender.getId(), 1);
                badgeService.checkAndGrantBadges(receiver, BadgeTriggerEvent.ACCEPTED_FRIENDS, null);
                badgeService.checkAndGrantBadges(sender, BadgeTriggerEvent.ACCEPTED_FRIENDS, null);
                return saved;
        }

        @Override
        @Transactional
        public void declineFriendRequest(DeclineFriendRequestDto request) {
                Long currentUserId = CurrentActor.getCurrentUserPayload().getUserId();
                Long requesterId = request.getRequesterId();

                Friendship friendship = friendshipRepository.findFriendshipsBetweenForUpdate(requesterId, currentUserId)
                                .orElseThrow(() -> new AppException(ResponseCode.RESOURCE_NOT_FOUND,
                                                "Không tìm thấy lời mời kết bạn"));

                if (friendship.getStatus() != FriendshipStatus.PENDING
                                || !Objects.equals(friendship.getReceiver().getId(), currentUserId)) {
                        throw new AppException(ResponseCode.ACTION_NOT_ALLOWED,
                                        "Bạn không có quyền từ chối lời mời kết bạn này");
                }

                // Xóa hẳn bản ghi PENDING khỏi DB (không giảm friendsCount vì chưa bao giờ là
                // ACCEPTED)
                notifications.withdraw(friendship);
                friendshipRepository.delete(friendship);
        }

        @Override
        @Transactional
        public void cancelSentRequest(Long receiverId) {
                Long senderId = CurrentActor.getCurrentUserPayload().getUserId();
                Friendship friendship = friendshipRepository.findFriendshipsBetweenForUpdate(senderId, receiverId)
                                .filter(row -> Objects.equals(row.getId().getSenderId(), senderId))
                                .orElseThrow(() -> new AppException(ResponseCode.RESOURCE_NOT_FOUND,
                                                "Không tìm thấy lời mời đã gửi"));

                if (friendship.getStatus() == FriendshipStatus.ACCEPTED) {
                        throw new AppException(ResponseCode.ALREADY_FRIENDS, "Lời mời đã được chấp nhận");
                }
                if (friendship.getStatus() != FriendshipStatus.PENDING) {
                        throw new AppException(ResponseCode.RESOURCE_NOT_FOUND, "Lời mời không còn chờ phản hồi");
                }
                notifications.withdraw(friendship);
                friendshipRepository.delete(friendship);
        }

        @Override
        @Transactional
        public void unfriend(Long friendId) {
                Long currentUserId = CurrentActor.getCurrentUserPayload().getUserId();

                Friendship friendship = friendshipRepository.findFriendshipsBetweenForUpdate(currentUserId, friendId)
                                .orElseThrow(() -> new AppException(ResponseCode.RESOURCE_NOT_FOUND,
                                                "Hai người chưa là bạn bè của nhau"));

                if (friendship.getStatus() != FriendshipStatus.ACCEPTED) {
                        throw new AppException(ResponseCode.RESOURCE_NOT_FOUND, "Hai người chưa là bạn bè của nhau");
                }

                // Giảm friendsCount cho cả 2 người vì đang là ACCEPTED
                counterMetricsService.incrementFriendsCount(currentUserId, -1);
                counterMetricsService.incrementFriendsCount(friendId, -1);

                notifications.relationshipChanged(currentUserId, friendId);
                friendshipRepository.delete(friendship);
        }

        @Override
        @Transactional(readOnly = true)
        public FriendListResponseDto getMyFriends(Long after, String cursor, Integer limit) {
                Long currentUserId = CurrentActor.getCurrentUserPayload().getUserId();
                int pageSize = (limit != null && limit > 0) ? Math.min(limit, 50) : 20;
                Pageable pageable = PageRequest.of(0, pageSize + 1);

                TimestampCursor position = TimestampCursor.parse(cursor, after);

                List<Friendship> friendsList = friendshipRepository.findAcceptedFriendsCursor(currentUserId, position.timestamp(), position.id(), position.firstPage(), position.timestamp() == null,
                                pageable);

                boolean hasNext = false;
                Long legacyAfter = null;
                String nextCursor = null;

                if (friendsList.size() > pageSize) {
                        hasNext = true;
                        friendsList = friendsList.subList(0, pageSize);
                        var last = friendsList.getLast();
                        Instant timestamp = last.getAcceptedAt();
                        nextCursor = TimestampCursor.encode(timestamp, Objects.equals(last.getId().getSenderId(), currentUserId) ? last.getId().getReceiverId() : last.getId().getSenderId());
                        legacyAfter = timestamp == null ? null : timestamp.toEpochMilli();
                }

                List<Long> friendUserIds = friendsList.stream()
                                .map(f -> Objects.equals(f.getSender().getId(), currentUserId) ? f.getReceiver().getId()
                                                : f.getSender().getId())
                                .distinct()
                                .collect(Collectors.toList());

                Map<Long, UserProfile> profileMap = friendUserIds.isEmpty() ? Map.of()
                                : userProfileRepository.findAllById(friendUserIds).stream()
                                                .collect(Collectors.toMap(UserProfile::getUserId, p -> p));

                List<FriendDto> items = friendsList.stream()
                                .map(f -> {
                                        Long friendUserId = Objects.equals(f.getSender().getId(), currentUserId)
                                                        ? f.getReceiver().getId()
                                                        : f.getSender().getId();
                                        UserProfile profile = profileMap.get(friendUserId);
                                        return FriendDto.builder()
                                                        .userId(friendUserId)
                                                        .fullName(profile != null ? profile.getFullName() : "")
                                                        .avatarUrl(profile != null ? profile.getAvatarUrl() : null)
                                                        .frameUrl(profile != null ? profile.getAvatarFrameUrl() : null)
                                                        .friendsSince(f.getAcceptedAt())
                                                        .mutualFriendsCount(0)
                                                        .build();
                                })
                                .collect(Collectors.toList());

                int totalFriends = friendshipRepository.countTotalFriends(currentUserId);

                CursorPaginationDto pagination = CursorPaginationDto.builder()
                                .after(legacyAfter)
                                .hasNext(hasNext)
                                .build();

                return FriendListResponseDto.builder()
                                .items(items)
                                .pagination(pagination)
                                .nextCursor(nextCursor)
                                .totalFriends(totalFriends)
                                .build();
        }

        @Override
        @Transactional(readOnly = true)
        public FriendRequestReceivedListResponseDto getReceivedFriendRequests(Long after, String cursor, Integer limit) {
                Long currentUserId = CurrentActor.getCurrentUserPayload().getUserId();
                int pageSize = (limit != null && limit > 0) ? Math.min(limit, 50) : 20;
                Pageable pageable = PageRequest.of(0, pageSize + 1);

                TimestampCursor position = TimestampCursor.parse(cursor, after);

                List<Friendship> requestsList = friendshipRepository.findReceivedRequests(currentUserId, position.timestamp(), position.id(), position.firstPage(), position.timestamp() == null,
                                pageable);

                boolean hasNext = false;
                Long legacyAfter = null;
                String nextCursor = null;

                if (requestsList.size() > pageSize) {
                        hasNext = true;
                        requestsList = requestsList.subList(0, pageSize);
                        var last = requestsList.getLast();
                        Instant timestamp = last.getCreatedAt();
                        nextCursor = TimestampCursor.encode(timestamp, last.getId().getSenderId());
                        legacyAfter = timestamp == null ? null : timestamp.toEpochMilli();
                }

                List<Long> requesterIds = requestsList.stream()
                                .map(f -> f.getSender().getId())
                                .distinct()
                                .collect(Collectors.toList());

                Map<Long, UserProfile> profileMap = requesterIds.isEmpty() ? Map.of()
                                : userProfileRepository.findAllById(requesterIds).stream()
                                                .collect(Collectors.toMap(UserProfile::getUserId, p -> p));

                List<FriendRequestReceivedDto> items = requestsList.stream()
                                .map(f -> {
                                        User requester = f.getSender();
                                        AuthorDto authorDto = AuthorDto.fromUser(requester, profileMap.get(requester.getId()));

                                        return FriendRequestReceivedDto.builder()
                                                        .requester(authorDto)
                                                        .status(f.getStatus())
                                                        .createdAt(f.getCreatedAt())
                                                        .mutualFriendsCount(0)
                                                        .build();
                                })
                                .collect(Collectors.toList());

                int totalPending = friendshipRepository.countByReceiverIdAndStatus(currentUserId,
                                FriendshipStatus.PENDING);

                CursorPaginationDto pagination = CursorPaginationDto.builder()
                                .after(legacyAfter)
                                .hasNext(hasNext)
                                .build();

                return FriendRequestReceivedListResponseDto.builder()
                                .items(items)
                                .pagination(pagination)
                                .nextCursor(nextCursor)
                                .totalPending(totalPending)
                                .build();
        }

        @Override
        @Transactional(readOnly = true)
        public FriendRequestSentListResponseDto getSentFriendRequests(Long after, String cursor, Integer limit) {
                Long currentUserId = CurrentActor.getCurrentUserPayload().getUserId();
                int pageSize = (limit != null && limit > 0) ? Math.min(limit, 50) : 20;
                Pageable pageable = PageRequest.of(0, pageSize + 1);

                TimestampCursor position = TimestampCursor.parse(cursor, after);

                List<Friendship> requestsList = friendshipRepository.findSentRequests(currentUserId, position.timestamp(), position.id(), position.firstPage(), position.timestamp() == null, pageable);

                boolean hasNext = false;
                Long legacyAfter = null;
                String nextCursor = null;

                if (requestsList.size() > pageSize) {
                        hasNext = true;
                        requestsList = requestsList.subList(0, pageSize);
                        var last = requestsList.getLast();
                        Instant timestamp = last.getCreatedAt();
                        nextCursor = TimestampCursor.encode(timestamp, last.getId().getReceiverId());
                        legacyAfter = timestamp == null ? null : timestamp.toEpochMilli();
                }

                List<Long> receiverIds = requestsList.stream()
                                .map(f -> f.getReceiver().getId())
                                .distinct()
                                .collect(Collectors.toList());

                Map<Long, UserProfile> profileMap = receiverIds.isEmpty() ? Map.of()
                                : userProfileRepository.findAllById(receiverIds).stream()
                                                .collect(Collectors.toMap(UserProfile::getUserId, p -> p));

                List<FriendRequestSentDto> items = requestsList.stream()
                                .map(f -> {
                                        User receiver = f.getReceiver();
                                        AuthorDto authorDto = AuthorDto.fromUser(receiver, profileMap.get(receiver.getId()));

                                        return FriendRequestSentDto.builder()
                                                        .receiver(authorDto)
                                                        .status(f.getStatus())
                                                        .createdAt(f.getCreatedAt())
                                                        .mutualFriendsCount(0)
                                                        .build();
                                })
                                .collect(Collectors.toList());

                int totalSent = friendshipRepository.countBySenderIdAndStatus(currentUserId, FriendshipStatus.PENDING);

                CursorPaginationDto pagination = CursorPaginationDto.builder()
                                .after(legacyAfter)
                                .hasNext(hasNext)
                                .build();

                return FriendRequestSentListResponseDto.builder()
                                .items(items)
                                .pagination(pagination)
                                .nextCursor(nextCursor)
                                .totalSent(totalSent)
                                .build();
        }

        private FriendshipResponseDto mapToResponseDto(Friendship friendship) {
                return FriendshipResponseDto.builder()
                                .requesterId(friendship.getSender().getId())
                                .addresseeId(friendship.getReceiver().getId())
                                .status(friendship.getStatus())
                                .createdAt(friendship.getCreatedAt())
                                .acceptedAt(friendship.getAcceptedAt())
                                .build();
        }
}

package com.frozenheart.backend.modules.conversation.service.impl;

import com.frozenheart.backend.core.security.CurrentActor;
import com.frozenheart.backend.core.constant.ResponseCode;
import com.frozenheart.backend.core.dto.jwt.JwtPayload;
import com.frozenheart.backend.core.dto.pagination.CursorPaginationDto;
import com.frozenheart.backend.core.dto.pagination.TimestampCursor;
import com.frozenheart.backend.core.entity.conversation.*;
import com.frozenheart.backend.core.entity.user.User;
import com.frozenheart.backend.core.entity.user.UserProfile;
import com.frozenheart.backend.core.exception.AppException;
import com.frozenheart.backend.core.dto.event.MediaCleanupEvent;
import com.frozenheart.backend.modules.conversation.dto.*;
import com.frozenheart.backend.modules.conversation.dto.ws.WsGroupDetailsChangedDto;
import com.frozenheart.backend.modules.conversation.dto.ws.WsGroupMemberRemovedDto;
import com.frozenheart.backend.modules.conversation.dto.ws.WsGroupMembersAddedDto;
import com.frozenheart.backend.modules.conversation.dto.ws.WsGroupRolesChangedDto;
import com.frozenheart.backend.persistence.conversation.ConversationRepository;
import com.frozenheart.backend.persistence.conversation.GroupInvitationRepository;
import com.frozenheart.backend.persistence.conversation.MessageRepository;
import com.frozenheart.backend.persistence.conversation.UserParticipantRepository;
import com.frozenheart.backend.modules.conversation.service.ConversationService;
import com.frozenheart.backend.modules.conversation.service.GroupActivityWriter;
import com.frozenheart.backend.modules.conversation.service.GroupInvitationService;
import com.frozenheart.backend.modules.conversation.service.HiddenChatAccess;
import com.frozenheart.backend.modules.media.service.MediaService;
import com.frozenheart.backend.persistence.socialgraph.block.BlockRepository;
import com.frozenheart.backend.persistence.user.UserProfileRepository;
import com.frozenheart.backend.persistence.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ConversationServiceImpl implements ConversationService {

        private final ConversationRepository conversationRepository;
        private final UserParticipantRepository userParticipantRepository;
        private final MessageRepository messageRepository;
        private final UserRepository userRepository;
        private final UserProfileRepository userProfileRepository;
        private final BlockRepository blockRepository;
        private final PasswordEncoder passwordEncoder;
        private final MediaService mediaService;
        private final ApplicationEventPublisher eventPublisher;
        private final HiddenChatAccess hiddenChatAccess;
        private final GroupInvitationRepository groupInvitationRepository;
        private final GroupInvitationService groupInvitationService;
        private final GroupActivityWriter groupActivityWriter;

        @Override
        @Transactional(readOnly = true)
        public ConversationListResponseDto getConversations(Long after, String cursor, Integer limit) {
                final boolean isHidden = false; // Tăng tính dễ đọc
                return fetchConversationsInternal(after, cursor, limit, isHidden);
        }

        @Override
        @Transactional(readOnly = true)
        public ConversationListResponseDto getHiddenConversations(Long after, String cursor, Integer limit) {
                hiddenChatAccess.requireUnlocked(CurrentActor.getCurrentUserPayload());
                final boolean isHidden = true;
                return fetchConversationsInternal(after, cursor, limit, isHidden);
        }

        private ConversationListResponseDto fetchConversationsInternal(Long after, String cursor, Integer limit, boolean isHidden) {
                Long currentUserId = CurrentActor.getCurrentUserPayload().getUserId();
                int pageSize = (limit != null && limit > 0) ? Math.min(limit, 50) : 20;
                Pageable pageable = PageRequest.of(0, pageSize + 1);

                TimestampCursor position = TimestampCursor.parse(cursor, after);
                List<Conversation> conversations = conversationRepository.findUserConversationsCursor(
                                currentUserId, isHidden, position.timestamp(), position.id(),
                                position.firstPage(), position.timestamp() == null, pageable);

                boolean hasNext = conversations.size() > pageSize;
                String nextCursor = null;
                Long legacyAfter = null;
                if (hasNext) {
                        conversations = conversations.subList(0, pageSize);
                        Conversation last = conversations.getLast();
                        Instant lastMessageAt = last.getLastMessageAt();
                        nextCursor = TimestampCursor.encode(lastMessageAt, last.getId());
                        legacyAfter = lastMessageAt == null ? null : lastMessageAt.toEpochMilli();
                }

                if (conversations.isEmpty()) {
                        return ConversationListResponseDto.builder()
                                        .items(Collections.emptyList())
                                        .pagination(CursorPaginationDto.builder().after(null).hasNext(false).build())
                                        .totalConversations(0)
                                        .build();
                }

                List<Long> convIds = conversations.stream().map(Conversation::getId).toList();

                // Batch fetch participants to avoid N+1
                List<UserParticipant> allParticipants = userParticipantRepository
                                .findActiveParticipantsForConversations(convIds);
                Map<Long, List<UserParticipant>> participantsByConvId = allParticipants.stream()
                                .collect(Collectors.groupingBy(p -> p.getConversation().getId()));

                Set<Long> userIds = allParticipants.stream().map(p -> p.getUser().getId()).collect(Collectors.toSet());
                Map<Long, UserProfile> profileMap = userProfileRepository.findAllById(userIds).stream()
                                .collect(Collectors.toMap(UserProfile::getUserId, p -> p));
                Map<Long, Integer> unreadByConversation = messageRepository.countUnreadMessages(convIds, currentUserId).stream()
                                .collect(Collectors.toMap(MessageRepository.UnreadCount::getConversationId,
                                                row -> row.getUnreadCount().intValue()));

                List<ConversationDto> items = conversations.stream().map(c -> {
                        List<UserParticipant> participants = participantsByConvId.getOrDefault(c.getId(),
                                        Collections.emptyList());

                        UserParticipant myParticipant = participants.stream()
                                        .filter(p -> Objects.equals(p.getUser().getId(), currentUserId))
                                        .findFirst()
                                        .orElse(null);

                        String displayName = c.getName();
                        String displayAvatarUrl = c.getAvatarUrl();
                        int memberCount = participants.size();

                        if (c.getType() == ConversationType.DIRECT) {
                                UserParticipant otherParticipant = participants.stream()
                                                .filter(p -> !Objects.equals(p.getUser().getId(), currentUserId))
                                                .findFirst()
                                                .orElse(null);

                                if (otherParticipant != null) {
                                        UserProfile otherProfile = profileMap.get(otherParticipant.getUser().getId());
                                        displayName = (otherProfile != null && otherProfile.getFullName() != null)
                                                        ? otherProfile.getFullName()
                                                        : otherParticipant.getUser().getEmail();
                                        displayAvatarUrl = (otherProfile != null) ? otherProfile.getAvatarUrl() : null;
                                }
                                memberCount = 2;
                        }

                        LastMessageDto lastMessageDto = null;
                        if (c.getLastMessage() != null) {
                                Message lastMsg = c.getLastMessage();
                                String content = lastMsg.getDeletedAt() != null
                                                ? "Tin nhắn đã bị thu hồi"
                                                : lastMsg.getContent();

                                lastMessageDto = LastMessageDto.builder()
                                                .messageId(lastMsg.getId())
                                                .content(content)
                                                .messageType(lastMsg.getMessageType())
                                                .revoked(lastMsg.getDeletedAt() != null)
                                                .createdAt(lastMsg.getCreatedAt())
                                                .build();
                        }

                        return ConversationDto.builder()
                                        .conversationId(c.getId())
                                        .type(c.getType())
                                        .displayName(displayName)
                                        .displayAvatarUrl(displayAvatarUrl)
                                        .memberCount(memberCount)
                                        .lastMessage(lastMessageDto)
                                        .unreadCount(unreadByConversation.getOrDefault(c.getId(), 0))
                                        .hiddenAt(myParticipant != null ? myParticipant.getHiddenAt() : null)
                                        .isMuted(myParticipant != null && myParticipant.isMuted())
                                        .updatedAt(c.getUpdatedAt() != null ? c.getUpdatedAt() : c.getCreadtedAt())
                                        .build();
                }).collect(Collectors.toList());

                int totalConversations = conversationRepository.countUserConversations(currentUserId, isHidden);

                CursorPaginationDto pagination = CursorPaginationDto.builder()
                                .after(legacyAfter)
                                .hasNext(hasNext)
                                .build();

                return ConversationListResponseDto.builder()
                                .items(items)
                                .pagination(pagination)
                                .nextCursor(nextCursor)
                                .totalConversations(totalConversations)
                                .build();
        }

        @Override
        @Transactional
        public ConversationDetailDto createDirectConversation(CreateDirectConversationDto request) {
                Long currentUserId = CurrentActor.getCurrentUserPayload().getUserId();
                Long targetUserId = request.getTargetUserId();

                if (Objects.equals(currentUserId, targetUserId)) {
                        throw new AppException(ResponseCode.CANNOT_INTERACT_WITH_SELF,
                                        "Không thể tạo cuộc hội thoại với chính mình");
                }

                if (blockRepository.isBlockedBetween(currentUserId, targetUserId)) {
                        throw new AppException(ResponseCode.USER_IS_BLOCKED,
                                        "Không thể tạo cuộc hội thoại do mối quan hệ bị chặn");
                }

                User currentUser = userRepository.findById(currentUserId)
                                .orElseThrow(() -> new AppException(ResponseCode.USER_NOT_FOUND));
                User targetUser = userRepository.findById(targetUserId)
                                .orElseThrow(() -> new AppException(ResponseCode.USER_NOT_FOUND));

                Optional<Conversation> existingOpt = conversationRepository.findDirectConversationBetween(currentUserId,
                                targetUserId);
                if (existingOpt.isPresent()) {
                        Conversation existing = existingOpt.get();
                        userParticipantRepository.findByUserIdAndConversationId(currentUserId, existing.getId())
                                        .ifPresent(hiddenChatAccess::requireIfHidden);
                        return mapToDetailDto(existing);
                }

                Instant now = Instant.now();
                Conversation conversation = Conversation.builder()
                                .type(ConversationType.DIRECT)
                                .creater(currentUser)
                                .creadtedAt(now)
                                .updatedAt(now)
                                .build();

                Conversation savedConv = conversationRepository.save(conversation);

                UserParticipant p1 = UserParticipant.builder()
                                .id(new UserParticipantId(currentUserId, savedConv.getId()))
                                .user(currentUser)
                                .conversation(savedConv)
                                .role(ConversationRole.VILLAGER)
                                .joinedAt(now)
                                .build();

                UserParticipant p2 = UserParticipant.builder()
                                .id(new UserParticipantId(targetUserId, savedConv.getId()))
                                .user(targetUser)
                                .conversation(savedConv)
                                .role(ConversationRole.VILLAGER)
                                .joinedAt(now)
                                .build();

                userParticipantRepository.saveAll(List.of(p1, p2));

                return mapToDetailDto(savedConv);
        }

        @Override
        @Transactional
        public ConversationDetailDto createGroupConversation(CreateGroupConversationDto request) {
                Long currentUserId = CurrentActor.getCurrentUserPayload().getUserId();
                User currentUser = userRepository.findById(currentUserId)
                                .orElseThrow(() -> new AppException(ResponseCode.USER_NOT_FOUND));

                List<Long> memberIds = request.getMemberIds().stream()
                                .filter(id -> !Objects.equals(id, currentUserId))
                                .distinct()
                                .toList();

                if (memberIds.size() < 2 || memberIds.size() >= GroupInvitationService.GROUP_CAPACITY) {
                        throw new AppException(ResponseCode.CONSTRAINTS_UNSATISFIED,
                                        "Hãy chọn từ 2 đến 199 người để thêm hoặc mời vào nhóm");
                }

                List<User> targetMembers = userRepository.findAllById(memberIds);
                if (targetMembers.size() != memberIds.size()) {
                        throw new AppException(ResponseCode.USER_NOT_FOUND,
                                        "Có thành viên không tồn tại trong hệ thống");
                }

                Set<Long> blockedUserIds = blockRepository.findBlockedUserIdsAmong(currentUserId, memberIds);
                if (!blockedUserIds.isEmpty()) {
                        throw new AppException(ResponseCode.USER_IS_BLOCKED,
                                        "Không thể tạo nhóm với người dùng bị chặn");
                }

                var connections = groupInvitationService.connections(currentUserId, memberIds);
                if (targetMembers.stream().anyMatch(member -> !member.isActive() || connections.hasNoConnectionTo(member.getId()))) {
                        throw new AppException(ResponseCode.ACTION_NOT_ALLOWED,
                                        "Chỉ có thể chọn bạn bè, người theo dõi hoặc người bạn đang theo dõi");
                }

                if (request.getAvatarUrl() != null && !request.getAvatarUrl().isBlank()) {
                        mediaService.confirmMediaPermanent(List.of(request.getAvatarUrl()));
                }

                Instant now = Instant.now();
                Conversation conversation = Conversation.builder()
                                .type(ConversationType.GROUP)
                                .name(request.getName())
                                .avatarUrl(request.getAvatarUrl())
                                .creater(currentUser)
                                .creadtedAt(now)
                                .updatedAt(now)
                                .build();

                Conversation savedConv = conversationRepository.save(conversation);

                List<UserParticipant> participants = new ArrayList<>();
                participants.add(UserParticipant.builder()
                                .id(new UserParticipantId(currentUserId, savedConv.getId()))
                                .user(currentUser)
                                .conversation(savedConv)
                                .role(ConversationRole.CHIEF)
                                .joinedAt(now)
                                .build());

                List<GroupInvitation> invitations = new ArrayList<>();
                for (User member : targetMembers) {
                        if (!connections.friends().contains(member.getId())) {
                                invitations.add(new GroupInvitation(savedConv, currentUser, member,
                                                now.plus(GroupInvitationService.INVITATION_LIFETIME)));
                                continue;
                        }
                        participants.add(UserParticipant.builder()
                                        .id(new UserParticipantId(member.getId(), savedConv.getId()))
                                        .user(member)
                                        .conversation(savedConv)
                                        .role(ConversationRole.VILLAGER)
                                        .joinedAt(now)
                                        .build());
                }

                userParticipantRepository.saveAll(participants);
                groupInvitationRepository.saveAll(invitations);
                if (participants.size() > 1) {
                        List<Long> addedIds = memberIds.stream().filter(connections.friends()::contains).toList();
                        groupActivityWriter.membersAdded(savedConv, currentUserId, addedIds);
                        eventPublisher.publishEvent(new WsGroupMembersAddedDto(savedConv.getId()));
                }

                ConversationDetailDto result = mapToDetailDto(savedConv);
                result.setInvitedMemberCount(invitations.size());
                return result;
        }

        @Override
        @Transactional
        public void hideConversation(Long conversationId) {
                Long currentUserId = CurrentActor.getCurrentUserPayload().getUserId();
                UserParticipant participant = userParticipantRepository
                                .findByUserIdAndConversationId(currentUserId, conversationId)
                                .orElseThrow(() -> new AppException(ResponseCode.CONVERSATION_NOT_FOUND,
                                                "Cuộc hội thoại không tồn tại hoặc bạn không tham gia cuộc hội thoại này"));

                participant.setMuted(true);
                participant.setHiddenAt(Instant.now());
                userParticipantRepository.save(participant);
        }

        @Override
        @Transactional
        public void unhideConversation(Long conversationId) {
                Long currentUserId = CurrentActor.getCurrentUserPayload().getUserId();
                UserParticipant participant = userParticipantRepository
                                .findByUserIdAndConversationId(currentUserId, conversationId)
                                .orElseThrow(() -> new AppException(ResponseCode.CONVERSATION_NOT_FOUND,
                                                "Cuộc hội thoại không tồn tại hoặc bạn không tham gia cuộc hội thoại này"));

                hiddenChatAccess.requireIfHidden(participant);
                participant.setMuted(false);
                participant.setHiddenAt(null);
                userParticipantRepository.save(participant);
        }

        @Override
        @Transactional
        public void setHiddenChatPin(SetHiddenChatPinDto request) {
                JwtPayload session = CurrentActor.getCurrentUserPayload();
                hiddenChatAccess.requireActiveSession(session);
                UserProfile profile = userProfileRepository.findByUserIdForPinUpdate(session.getUserId())
                                .orElseThrow(() -> new AppException(ResponseCode.USER_NOT_FOUND));

                if (profile.getHiddenChatPin() != null && !profile.getHiddenChatPin().isBlank()) {
                        hiddenChatAccess.countPinAttempt(session);
                        if (request.getOldPin() == null
                                        || !passwordEncoder.matches(request.getOldPin(), profile.getHiddenChatPin())) {
                                throw new AppException(ResponseCode.INVALID_PIN, "Mã PIN cũ không chính xác");
                        }
                }

                profile.setHiddenChatPin(passwordEncoder.encode(request.getPin()));
                userProfileRepository.save(profile);
                hiddenChatAccess.clearPinAttempts(session);
                hiddenChatAccess.lock(session);
        }

        @Override
        @Transactional(readOnly = true)
        public HiddenChatUnlockDto unlockHiddenChat(UnlockHiddenChatDto request) {
                JwtPayload session = CurrentActor.getCurrentUserPayload();
                hiddenChatAccess.requireActiveSession(session);
                Long currentUserId = session.getUserId();
                UserProfile profile = userProfileRepository.findByUserId(currentUserId)
                                .orElseThrow(() -> new AppException(ResponseCode.USER_NOT_FOUND));

                if (profile.getHiddenChatPin() == null || profile.getHiddenChatPin().isBlank()) {
                        throw new AppException(ResponseCode.PIN_NOT_SET, "Chưa thiết lập mã PIN cho kho ẩn trò chuyện");
                }

                hiddenChatAccess.countPinAttempt(session);
                if (!passwordEncoder.matches(request.getPin(), profile.getHiddenChatPin())) {
                        throw new AppException(ResponseCode.INVALID_PIN, "Mã PIN không chính xác");
                }
                return new HiddenChatUnlockDto(hiddenChatAccess.unlock(session));
        }

        @Override
        public void lockHiddenChat() {
                hiddenChatAccess.lock(CurrentActor.getCurrentUserPayload());
        }

        // --- Group Management (5.5.3) ---

        @Override
        @Transactional
        public ConversationDetailDto updateGroupInfo(Long conversationId, UpdateGroupInfoDto request) {
                Long currentUserId = CurrentActor.getCurrentUserPayload().getUserId();

                Conversation conversation = conversationRepository.findForMembershipUpdate(conversationId)
                                .orElseThrow(
                                                () -> new AppException(ResponseCode.CONVERSATION_NOT_FOUND,
                                                                "Không tìm thấy cuộc hội thoại"));

                if (conversation.getType() != ConversationType.GROUP) {
                        throw new AppException(ResponseCode.ACTION_NOT_ALLOWED,
                                        "Chỉ có thể cập nhật thông tin cho nhóm chat");
                }

                UserParticipant participant = userParticipantRepository
                                .findByUserIdAndConversationId(currentUserId, conversationId)
                                .orElseThrow(
                                                () -> new AppException(ResponseCode.ACTION_NOT_ALLOWED,
                                                                "Bạn không tham gia nhóm chat này"));

                if (participant.getLeftAt() != null || (participant.getRole() != ConversationRole.CHIEF
                                && participant.getRole() != ConversationRole.VILLAGE_ELDER)) {
                        throw new AppException(ResponseCode.ACTION_NOT_ALLOWED,
                                        "Chỉ Tù trưởng hoặc Già làng mới có quyền cập nhật thông tin nhóm");
                }

                hiddenChatAccess.requireIfHidden(participant);
                boolean nameChanged = request.getName() != null && !request.getName().isBlank()
                                && !Objects.equals(conversation.getName(), request.getName());
                if (nameChanged) {
                        conversation.setName(request.getName());
                }

                if (request.getAvatarUrl() != null && !request.getAvatarUrl().isBlank()) {
                        String oldAvatar = conversation.getAvatarUrl();
                        mediaService.confirmMediaPermanent(List.of(request.getAvatarUrl()));
                        conversation.setAvatarUrl(request.getAvatarUrl());
                        if (oldAvatar != null && !oldAvatar.isBlank() && !oldAvatar.equals(request.getAvatarUrl())) {
                                eventPublisher.publishEvent(MediaCleanupEvent.of(oldAvatar));
                        }
                }

                conversation.setUpdatedAt(Instant.now());
                Conversation saved = conversationRepository.save(conversation);
                if (nameChanged) {
                        groupActivityWriter.renamed(saved, currentUserId);
                        eventPublisher.publishEvent(new WsGroupDetailsChangedDto(conversationId));
                }

                return mapToDetailDto(saved);
        }

        @Override
        @Transactional(readOnly = true)
        public List<ConversationMemberDto> getGroupMembers(Long conversationId) {
                Long currentUserId = CurrentActor.getCurrentUserPayload().getUserId();

                UserParticipant participant = userParticipantRepository
                                .findByUserIdAndConversationId(currentUserId, conversationId)
                                .orElseThrow(() -> new AppException(ResponseCode.ACTION_NOT_ALLOWED,
                                                "Bạn không tham gia cuộc hội thoại này"));
                hiddenChatAccess.requireIfHidden(participant);
                if (participant.getLeftAt() != null) {
                        throw new AppException(Boolean.TRUE.equals(participant.getRemovedFromGroup())
                                        ? ResponseCode.GROUP_MEMBER_REMOVED : ResponseCode.GROUP_MEMBER_INACTIVE);
                }

                return loadActiveMembers(conversationId);
        }

        private List<ConversationMemberDto> loadActiveMembers(Long conversationId) {
                List<UserParticipant> participants = userParticipantRepository
                                .findByConversationIdAndLeftAtIsNull(conversationId);
                Set<Long> userIds = participants.stream().map(p -> p.getUser().getId()).collect(Collectors.toSet());
                Map<Long, UserProfile> profileMap = userProfileRepository.findAllById(userIds).stream()
                                .collect(Collectors.toMap(UserProfile::getUserId, p -> p));

                return participants.stream().map(p -> {
                        UserProfile profile = profileMap.get(p.getUser().getId());
                        return ConversationMemberDto.builder()
                                        .userId(p.getUser().getId())
                                        .fullName(profile != null ? profile.getFullName() : p.getUser().getEmail())
                                        .avatarUrl(profile != null ? profile.getAvatarUrl() : null)
                                        .frameUrl(profile != null ? profile.getAvatarFrameUrl() : null)
                                        .role(p.getRole())
                                        .createdAt(p.getJoinedAt())
                                        .build();
                }).collect(Collectors.toList());
        }

        @Override
        @Transactional
        public AddGroupMembersResponseDto addGroupMembers(Long conversationId, AddGroupMembersRequestDto request) {
                Long currentUserId = CurrentActor.getCurrentUserPayload().getUserId();

                Conversation conversation = conversationRepository.findForMembershipUpdate(conversationId)
                                .orElseThrow(
                                                () -> new AppException(ResponseCode.CONVERSATION_NOT_FOUND,
                                                                "Không tìm thấy cuộc hội thoại"));

                if (conversation.getType() != ConversationType.GROUP) {
                        throw new AppException(ResponseCode.ACTION_NOT_ALLOWED,
                                        "Chỉ có thể thêm thành viên vào nhóm chat");
                }

                UserParticipant caller = userParticipantRepository
                                .findByUserIdAndConversationId(currentUserId, conversationId)
                                .filter(member -> member.getLeftAt() == null)
                                .orElseThrow(() -> new AppException(ResponseCode.ACTION_NOT_ALLOWED, "Bạn không tham gia nhóm chat này"));
                hiddenChatAccess.requireIfHidden(caller);

                List<UserParticipant> currentActiveParticipants = userParticipantRepository
                                .findByConversationIdAndLeftAtIsNull(conversationId);
                Set<Long> currentMemberIds = currentActiveParticipants.stream().map(p -> p.getUser().getId())
                                .collect(Collectors.toSet());

                List<Long> targetUserIds = request.getUserIds().stream()
                                .filter(id -> !Objects.equals(id, currentUserId))
                                .distinct()
                                .toList();
                if (targetUserIds.isEmpty()) {
                        return AddGroupMembersResponseDto.builder().addedMembers(List.of()).failedMembers(List.of()).build();
                }

                Map<Long, User> userMap = userRepository.findAllById(targetUserIds).stream()
                                .collect(Collectors.toMap(User::getId, u -> u));

                Map<Long, UserProfile> profileMap = userProfileRepository.findAllById(targetUserIds).stream()
                                .collect(Collectors.toMap(UserProfile::getUserId, p -> p));

                Set<Long> blockedIds = blockRepository.findBlockedUserIdsAmong(currentUserId, targetUserIds);

                List<UserParticipant> existingParticipants = userParticipantRepository
                                .findByConversationIdAndUserIdIn(conversationId, targetUserIds);
                Map<Long, UserParticipant> existingMap = existingParticipants.stream()
                                .collect(Collectors.toMap(p -> p.getUser().getId(), p -> p));

                List<ConversationMemberDto> addedMembers = new ArrayList<>();
                List<FailedMemberDto> failedMembers = new ArrayList<>();
                List<UserParticipant> membersToSave = new ArrayList<>();
                List<GroupInvitation> invitations = new ArrayList<>();

                Instant now = Instant.now();
                var connections = groupInvitationService.connections(currentUserId, targetUserIds);
                groupInvitationRepository.deleteExpiredForGroup(conversationId, now);
                Set<Long> pendingIds = groupInvitationRepository.findPendingInviteeIds(conversationId, now);

                for (Long targetUserId : targetUserIds) {
                        User targetUser = userMap.get(targetUserId);
                        UserProfile targetProfile = profileMap.get(targetUserId);

                        String fullName = targetProfile != null ? targetProfile.getFullName()
                                        : (targetUser != null ? targetUser.getEmail() : "");
                        String avatarUrl = targetProfile != null ? targetProfile.getAvatarUrl() : null;
                        String frameUrl = targetProfile != null ? targetProfile.getAvatarFrameUrl() : null;

                        if (targetUser == null || !targetUser.isActive()) {
                                failedMembers.add(
                                                new FailedMemberDto(targetUserId, fullName, avatarUrl, frameUrl,
                                                                "Tài khoản không khả dụng"));
                                continue;
                        }

                        if (currentMemberIds.contains(targetUserId)) {
                                failedMembers.add(
                                                new FailedMemberDto(targetUserId, fullName, avatarUrl, frameUrl,
                                                                "Đã là thành viên của nhóm"));
                                continue;
                        }

                        if (blockedIds.contains(targetUserId)) {
                                failedMembers.add(new FailedMemberDto(targetUserId, fullName, avatarUrl, frameUrl,
                                                "Không thể thêm người dùng bị chặn"));
                                continue;
                        }

                        if (connections.hasNoConnectionTo(targetUserId)) {
                                failedMembers.add(new FailedMemberDto(targetUserId, fullName, avatarUrl, frameUrl,
                                                "Chỉ có thể chọn bạn bè, người theo dõi hoặc người bạn đang theo dõi"));
                                continue;
                        }

                        if (pendingIds.contains(targetUserId)) {
                                failedMembers.add(new FailedMemberDto(targetUserId, fullName, avatarUrl, frameUrl,
                                                "Người này đã có lời mời đang chờ"));
                                continue;
                        }

                        if (currentMemberIds.size() + pendingIds.size() + addedMembers.size() + invitations.size()
                                        >= GroupInvitationService.GROUP_CAPACITY) {
                                failedMembers.add(new FailedMemberDto(targetUserId, fullName, avatarUrl, frameUrl,
                                                "Nhóm đã hết chỗ, tính cả lời mời đang chờ"));
                                continue;
                        }

                        if (!connections.friends().contains(targetUserId)) {
                                invitations.add(new GroupInvitation(conversation, caller.getUser(), targetUser,
                                                now.plus(GroupInvitationService.INVITATION_LIFETIME)));
                                continue;
                        }

                        UserParticipant participant = existingMap.get(targetUserId);
                        if (participant != null) {
                                participant.setLeftAt(null);
                                participant.setRemovedFromGroup(null);
                                participant.setJoinedAt(now);
                                participant.setRole(ConversationRole.VILLAGER);
                        } else {
                                participant = UserParticipant.builder()
                                                .id(new UserParticipantId(targetUserId, conversationId))
                                                .user(targetUser)
                                                .conversation(conversation)
                                                .role(ConversationRole.VILLAGER)
                                                .joinedAt(now)
                                                .build();
                        }

                        membersToSave.add(participant);

                        addedMembers.add(ConversationMemberDto.builder()
                                        .userId(targetUserId)
                                        .fullName(fullName)
                                        .avatarUrl(avatarUrl)
                                        .frameUrl(frameUrl)
                                        .role(ConversationRole.VILLAGER)
                                        .createdAt(now)
                                        .build());
                }

                userParticipantRepository.saveAll(membersToSave);
                groupInvitationRepository.saveAll(invitations);
                if (!membersToSave.isEmpty()) {
                        groupActivityWriter.membersAdded(conversation, currentUserId,
                                        addedMembers.stream().map(ConversationMemberDto::getUserId).toList());
                        eventPublisher.publishEvent(new WsGroupMembersAddedDto(conversationId));
                }
                return AddGroupMembersResponseDto.builder()
                                .addedMembers(addedMembers)
                                .failedMembers(failedMembers)
                                .invitedMemberCount(invitations.size())
                                .build();
        }

        @Override
        @Transactional
        public void removeGroupMember(Long conversationId, Long targetUserId) {
                Long currentUserId = CurrentActor.getCurrentUserPayload().getUserId();

                if (Objects.equals(currentUserId, targetUserId)) {
                        throw new AppException(ResponseCode.ACTION_NOT_ALLOWED,
                                        "Để rời nhóm vui lòng sử dụng chức năng rời nhóm");
                }

                Conversation conversation = conversationRepository.findForMembershipUpdate(conversationId)
                                .filter(group -> group.getType() == ConversationType.GROUP)
                                .orElseThrow(
                                                () -> new AppException(ResponseCode.CONVERSATION_NOT_FOUND,
                                                                "Không tìm thấy cuộc hội thoại"));

                UserParticipant callerParticipant = userParticipantRepository
                                .findByUserIdAndConversationId(currentUserId, conversationId)
                                .orElseThrow(
                                                () -> new AppException(ResponseCode.ACTION_NOT_ALLOWED,
                                                                "Bạn không tham gia nhóm chat này"));

                if (callerParticipant.getLeftAt() != null) {
                        throw new AppException(ResponseCode.ACTION_NOT_ALLOWED, "Bạn không còn trong nhóm chat này");
                }

                hiddenChatAccess.requireIfHidden(callerParticipant);
                UserParticipant targetParticipant = userParticipantRepository
                                .findByUserIdAndConversationId(targetUserId, conversationId)
                                .orElseThrow(
                                                () -> new AppException(ResponseCode.RESOURCE_NOT_FOUND,
                                                                "Thành viên không tồn tại trong nhóm"));

                if (targetParticipant.getLeftAt() != null) {
                        throw new AppException(ResponseCode.RESOURCE_NOT_FOUND, "Thành viên đã rời khỏi nhóm");
                }

                // Tù trưởng (CHIEF) có thể xóa Già làng (VILLAGE_ELDER) và Dân làng
                // (VILLAGER).
                // Già làng (VILLAGE_ELDER) chỉ có thể xóa Dân làng (VILLAGER).
                boolean canRemove = (callerParticipant.getRole() == ConversationRole.CHIEF
                                && targetParticipant.getRole() != ConversationRole.CHIEF)
                                || (callerParticipant.getRole() == ConversationRole.VILLAGE_ELDER
                                                && targetParticipant.getRole() == ConversationRole.VILLAGER);

                if (!canRemove) {
                        throw new AppException(ResponseCode.ACTION_NOT_ALLOWED,
                                        "Bạn không có quyền xóa thành viên này khỏi nhóm");
                }

                targetParticipant.setLeftAt(Instant.now());
                targetParticipant.setRemovedFromGroup(true);
                userParticipantRepository.save(targetParticipant);
                groupInvitationRepository.deleteForInviter(conversationId, targetUserId);
                groupActivityWriter.memberRemoved(conversation, currentUserId, targetUserId);
                eventPublisher.publishEvent(new WsGroupMemberRemovedDto(conversationId, targetUserId));
        }

        @Override
        @Transactional
        public void updateMemberRole(Long conversationId, Long targetUserId, UpdateMemberRoleRequestDto request) {
                Long currentUserId = CurrentActor.getCurrentUserPayload().getUserId();

                if (Objects.equals(currentUserId, targetUserId)) {
                        throw new AppException(ResponseCode.ACTION_NOT_ALLOWED,
                                        "Không thể tự thay đổi vai trò của chính mình");
                }

                Conversation conversation = conversationRepository.findForMembershipUpdate(conversationId)
                                .filter(group -> group.getType() == ConversationType.GROUP)
                                .orElseThrow(() -> new AppException(ResponseCode.CONVERSATION_NOT_FOUND));

                UserParticipant callerParticipant = userParticipantRepository
                                .findByUserIdAndConversationId(currentUserId, conversationId)
                                .orElseThrow(
                                                () -> new AppException(ResponseCode.ACTION_NOT_ALLOWED,
                                                                "Bạn không tham gia nhóm chat này"));

                if (callerParticipant.getLeftAt() != null || callerParticipant.getRole() != ConversationRole.CHIEF) {
                        throw new AppException(ResponseCode.ACTION_NOT_ALLOWED,
                                        "Chỉ Tù trưởng mới có quyền thay đổi vai trò thành viên");
                }

                hiddenChatAccess.requireIfHidden(callerParticipant);
                UserParticipant targetParticipant = userParticipantRepository
                                .findByUserIdAndConversationId(targetUserId, conversationId)
                                .orElseThrow(
                                                () -> new AppException(ResponseCode.RESOURCE_NOT_FOUND,
                                                                "Thành viên không tồn tại trong nhóm"));

                if (targetParticipant.getLeftAt() != null) {
                        throw new AppException(ResponseCode.RESOURCE_NOT_FOUND, "Thành viên đã rời khỏi nhóm");
                }

                ConversationRole newRole = request.getRole();
                if (newRole == targetParticipant.getRole()) {
                        return;
                }

                if (newRole == ConversationRole.CHIEF) {
                        callerParticipant.setRole(ConversationRole.VILLAGE_ELDER);
                        userParticipantRepository.save(callerParticipant);
                }

                targetParticipant.setRole(newRole);
                userParticipantRepository.save(targetParticipant);
                groupActivityWriter.roleChanged(conversation, currentUserId, targetUserId, newRole);
                eventPublisher.publishEvent(new WsGroupRolesChangedDto(conversationId));
        }

        @Override
        @Transactional
        public LeaveGroupResponseDto leaveGroup(Long conversationId, LeaveGroupRequestDto request) {
                Long currentUserId = CurrentActor.getCurrentUserPayload().getUserId();
                Conversation conversation = conversationRepository.findForMembershipUpdate(conversationId)
                                .filter(group -> group.getType() == ConversationType.GROUP)
                                .orElseThrow(() -> new AppException(ResponseCode.CONVERSATION_NOT_FOUND));

                UserParticipant callerParticipant = userParticipantRepository
                                .findByUserIdAndConversationId(currentUserId, conversationId)
                                .orElseThrow(
                                                () -> new AppException(ResponseCode.ACTION_NOT_ALLOWED,
                                                                "Bạn không tham gia nhóm chat này"));

                if (callerParticipant.getLeftAt() != null) {
                        throw new AppException(ResponseCode.ACTION_NOT_ALLOWED, "Bạn đã rời khỏi nhóm chat này rồi");
                }
                hiddenChatAccess.requireIfHidden(callerParticipant);

                List<UserParticipant> otherActiveParticipants = userParticipantRepository
                                .findByConversationIdAndLeftAtIsNull(conversationId)
                                .stream()
                                .filter(p -> !Objects.equals(p.getUser().getId(), currentUserId))
                                .toList();

                ConversationMemberDto newChiefDto = null;

                if (callerParticipant.getRole() == ConversationRole.CHIEF && !otherActiveParticipants.isEmpty()) {
                        UserParticipant nextChief;
                        Long specifiedNewChiefId = request != null ? request.getNewChiefId() : null;

                        if (specifiedNewChiefId != null) {
                                nextChief = otherActiveParticipants.stream()
                                                .filter(p -> Objects.equals(p.getUser().getId(), specifiedNewChiefId))
                                                .findFirst()
                                                .orElseThrow(() -> new AppException(ResponseCode.RESOURCE_NOT_FOUND,
                                                                "Thành viên chỉ định làm Tù trưởng mới không hợp lệ"));
                        } else {
                                // Ưu tiên chọn Già làng (VILLAGE_ELDER) tham gia sớm nhất, nếu không có thì
                                // chọn Dân làng (VILLAGER) tham gia sớm nhất
                                List<UserParticipant> elders = otherActiveParticipants.stream()
                                                .filter(p -> p.getRole() == ConversationRole.VILLAGE_ELDER)
                                                .toList();
                                if (!elders.isEmpty()) {
                                        nextChief = elders.stream()
                                                        .min(Comparator.comparing(UserParticipant::getJoinedAt))
                                                        .orElse(elders.getFirst());
                                } else {
                                        nextChief = otherActiveParticipants.stream()
                                                        .min(Comparator.comparing(UserParticipant::getJoinedAt))
                                                        .orElse(otherActiveParticipants.getFirst());
                                }
                        }

                        nextChief.setRole(ConversationRole.CHIEF);
                        userParticipantRepository.save(nextChief);

                        UserProfile nextChiefProfile = userProfileRepository.findByUserId(nextChief.getUser().getId())
                                        .orElse(null);
                        newChiefDto = ConversationMemberDto.builder()
                                        .userId(nextChief.getUser().getId())
                                        .fullName(nextChiefProfile != null ? nextChiefProfile.getFullName()
                                                        : nextChief.getUser().getEmail())
                                        .avatarUrl(nextChiefProfile != null ? nextChiefProfile.getAvatarUrl() : null)
                                        .frameUrl(nextChiefProfile != null ? nextChiefProfile.getAvatarFrameUrl()
                                                        : null)
                                        .role(ConversationRole.CHIEF)
                                        .createdAt(nextChief.getJoinedAt())
                                        .build();
                }

                callerParticipant.setLeftAt(Instant.now());
                callerParticipant.setRemovedFromGroup(null);
                userParticipantRepository.save(callerParticipant);
                groupInvitationRepository.deleteForInviter(conversationId, currentUserId);
                groupActivityWriter.memberLeft(conversation, currentUserId,
                                newChiefDto == null ? null : newChiefDto.getUserId());
                eventPublisher.publishEvent(new WsGroupDetailsChangedDto(conversationId, currentUserId));
                if (newChiefDto != null) {
                        eventPublisher.publishEvent(new WsGroupRolesChangedDto(conversationId));
                }

                return LeaveGroupResponseDto.builder()
                                .conversationId(conversationId)
                                .newChief(newChiefDto)
                                .build();
        }

        private ConversationDetailDto mapToDetailDto(Conversation conversation) {
                List<ConversationMemberDto> members = loadActiveMembers(conversation.getId());
                return ConversationDetailDto.builder()
                                .conversationId(conversation.getId())
                                .type(conversation.getType())
                                .name(conversation.getName())
                                .avatarUrl(conversation.getAvatarUrl())
                                .members(members)
                                .createdAt(conversation.getCreadtedAt())
                                .build();
        }
}

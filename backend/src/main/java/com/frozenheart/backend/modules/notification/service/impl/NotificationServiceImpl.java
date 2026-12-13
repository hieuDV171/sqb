package com.frozenheart.backend.modules.notification.service.impl;

import com.frozenheart.backend.core.constant.ResponseCode;
import com.frozenheart.backend.core.constant.Time;
import com.frozenheart.backend.core.dto.jwt.JwtPayload;
import com.frozenheart.backend.core.dto.pagination.CursorPaginationDto;
import com.frozenheart.backend.core.dto.user.UserSummaryDto;
import com.frozenheart.backend.core.entity.notification.Notification;
import com.frozenheart.backend.core.entity.notification.NotificationType;
import com.frozenheart.backend.core.entity.user.*;
import com.frozenheart.backend.core.exception.AppException;
import com.frozenheart.backend.modules.notification.dto.*;
import com.frozenheart.backend.modules.session.repository.QuestionRepository;
import com.frozenheart.backend.modules.notification.repository.NotificationRepository;
import com.frozenheart.backend.modules.notification.service.NotificationService;
import com.frozenheart.backend.modules.user.repository.UserProfileRepository;
import com.frozenheart.backend.modules.user.repository.UserPushSettingRepository;
import com.frozenheart.backend.modules.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.frozenheart.backend.modules.notification.repository.NotificationInbox;
import com.frozenheart.backend.modules.notification.service.NotificationWriter;
import com.frozenheart.backend.modules.notification.service.SocialNotifications;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationServiceImpl implements NotificationService {

        @org.springframework.beans.factory.annotation.Value("${sqb.social.push-enabled:true}")
        private boolean socialTrial;

        private final NotificationRepository notificationRepository;
        private final NotificationInbox inbox;
        private final QuestionRepository questions;
        private final NotificationWriter writer;

        private final UserProfileRepository userProfileRepository;
        private final UserPushSettingRepository userPushSettingRepository;
        private final UserRepository userRepository;

        private static final Set<NotificationType> DETAILS = EnumSet.of(
                NotificationType.GAME5_SEMESTER_RECAP, NotificationType.MODERATION_NOTICE,
                NotificationType.REPORT_REVIEWED, NotificationType.QUESTION_ERROR_PENALTY);

        @Override
        @Transactional(readOnly = true)
        public NotificationDto getDetail(Long notificationId) {
                long viewer = JwtPayload.getCurrentUserPayload().getUserId();
                var n = notificationRepository.findByIdAndReceiver_Id(notificationId, viewer)
                        .filter(row -> DETAILS.contains(row.getType()))
                        .orElseThrow(() -> new AppException(ResponseCode.RESOURCE_NOT_FOUND));
                return NotificationDto.builder()
                        .notificationId(n.getId()).type(n.getType()).title(n.getTitle()).body(n.getBody())
                        .createdAt(n.getCreadtedAt()).readAt(n.getReadAt())
                        .metadata(n.getType() == NotificationType.GAME5_SEMESTER_RECAP ? n.getMetadata() : null)
                        .build();
        }

        private static String displayName(UserProfile profile) {
                return profile == null || profile.getFullName() == null || profile.getFullName().isBlank()
                        ? "Người dùng SQB" : profile.getFullName();
        }

        @Override
        @Transactional(readOnly = true, isolation = org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
        public NotificationListResponseDto getMyNotifications(Long after, Integer limit) {
                Long currentUserId = JwtPayload.getCurrentUserPayload().getUserId();

                int pageSize = (limit != null && limit > 0) ? Math.min(limit, 50) : 20;
                long cursor = after != null && after > 0 ? after : Long.MAX_VALUE;
                var page = inbox.page(currentUserId, cursor, pageSize + 1);
                boolean hasNext = page.size() > pageSize;
                var groups = page.subList(0, Math.min(pageSize, page.size()));
                Long nextCursor = hasNext ? groups.getLast().id() : null;
                List<Long> ids = groups.stream().map(NotificationInbox.Item::id).toList();
                Map<Long, Notification> rows = ids.isEmpty() ? Map.of()
                        : notificationRepository.findPage(currentUserId, ids).stream()
                        .collect(Collectors.toMap(Notification::getId, row -> row));
                // Earlier penalties stored the reporter as actor and an obsolete /questions/{id} URL.
                List<Long> penaltyIds = rows.values().stream()
                        .filter(n -> n.getType() == NotificationType.QUESTION_ERROR_PENALTY)
                        .map(Notification::getTargetId).filter(Objects::nonNull).distinct().toList();
                Map<Long, Long> sessions = penaltyIds.isEmpty() ? Map.of()
                        : questions.findSearchPracticeTargets(penaltyIds).stream().collect(Collectors.toMap(
                                QuestionRepository.SearchPracticeTarget::getQuestionId,
                                QuestionRepository.SearchPracticeTarget::getSessionId));
                Set<Long> actorUserIds = rows.values().stream()
                                .filter(n -> n.getType() != NotificationType.QUESTION_ERROR_PENALTY)
                                .map(Notification::getActor)
                                .filter(Objects::nonNull)
                                .map(User::getId)
                                .collect(Collectors.toSet());

                groups.stream().map(NotificationInbox.Item::secondActor).filter(Objects::nonNull).forEach(actorUserIds::add);
                Map<Long, UserProfile> profileMap = actorUserIds.isEmpty() ? Map.of()
                                : userProfileRepository.findAllById(actorUserIds).stream()
                                                .collect(Collectors.toMap(UserProfile::getUserId, p -> p));

                List<NotificationDto> items = groups.stream().filter(group -> rows.containsKey(group.id())).map(group -> {
                        Notification n = rows.get(group.id());
                        var metadata = n.getMetadata();
                        boolean social = metadata != null && metadata.getBucket() != null;
                        boolean penalty = n.getType() == NotificationType.QUESTION_ERROR_PENALTY;
                        User actor = penalty ? null : n.getActor();
                        UserSummaryDto actorSummary = null;
                        if (actor != null) {
                                UserProfile profile = profileMap.get(actor.getId());
                                actorSummary = UserSummaryDto.builder()
                                                .userId(actor.getId())
                                                .fullName(displayName(profile))
                                                .avatarUrl(profile != null ? profile.getAvatarUrl() : null)
                                                .frameUrl(profile != null ? profile.getAvatarFrameUrl() : null)
                                                .build();
                        }

                        String url = n.getTargetUrl();
                        if (DETAILS.contains(n.getType())) {
                                url = "/notifications?detail=" + n.getId();
                                if (penalty && n.getTargetId() != null && sessions.containsKey(n.getTargetId())) {
                                        url = "/sessions/" + sessions.get(n.getTargetId())
                                                + "/practice?questionId=" + n.getTargetId();
                                }
                        }
                        NotificationTargetDto target = NotificationTargetDto.builder()
                                        .type(n.getTargetType())
                                        .targetId(n.getTargetId())
                                        .url(url)
                                        .build();

                        String title = n.getTitle();
                        if (social && actorSummary != null) {
                                metadata = com.frozenheart.backend.core.entity.notification.NotificationMetadata.builder()
                                        .source(metadata.getSource()).parentCommentId(metadata.getParentCommentId())
                                        .actorCount(group.actors()).eventCount(group.events()).build();
                                String second = group.secondActor() == null ? "" : displayName(profileMap.get(group.secondActor()));
                                title = SocialNotifications.title(n, group.actors(), actorSummary.getFullName(), second);
                        }
                        return NotificationDto.builder()
                                        .notificationId(n.getId())
                                        .type(n.getType())
                                        .title(title)
                                        .body(n.getBody())
                                        .iconUrl(penalty ? null : n.getIconUrl())
                                        .readAt(n.getReadAt())
                                        .createdAt(n.getCreadtedAt())
                                        .target(target)
                                        .actor(actorSummary)
                                        .metadata(penalty ? null : metadata)
                                        .build();
                }).collect(Collectors.toList());

                int unreadCount = inbox.unread(currentUserId);

                CursorPaginationDto pagination = CursorPaginationDto.builder()
                                .after(nextCursor)
                                .hasNext(hasNext)
                                .build();

                return NotificationListResponseDto.builder()
                                .items(items)
                                .pagination(pagination)
                                .unreadCount(unreadCount)
                                .build();
        }

        @Override
        @Transactional
        public ReadNotificationResponseDto markNotificationAsRead(Long notificationId) {
                Long currentUserId = JwtPayload.getCurrentUserPayload().getUserId();

                inbox.lockReader(currentUserId);
                var notification = inbox.readState(notificationId)
                                .orElseThrow(() -> new AppException(ResponseCode.RESOURCE_NOT_FOUND,
                                                "Thông báo không tồn tại"));

                if (notification.receiverId() != currentUserId) {
                        throw new AppException(ResponseCode.ACCESS_DENIED, "Bạn không có quyền truy cập thông báo này");
                }

                Instant readAt = notification.readAt();
                if (readAt == null) {
                        readAt = Instant.now();
                        if (inbox.readThrough(currentUserId, notificationId, notification.bucket(), readAt) == 0) {
                                throw new AppException(ResponseCode.RESOURCE_NOT_FOUND, "Thông báo không còn khả dụng");
                        }
                        writer.changed(List.of(currentUserId));
                }

                int unreadCount = inbox.unread(currentUserId);

                return ReadNotificationResponseDto.builder()
                                .notificationId(notificationId)
                                .isRead(true)
                                .readAt(readAt)
                                .unreadCount(unreadCount)
                                .build();
        }

        @Override
        @Transactional
        public void markAllNotificationsAsRead() {
                Long currentUserId = JwtPayload.getCurrentUserPayload().getUserId();
                inbox.lockReader(currentUserId);
                notificationRepository.markAllAsRead(currentUserId, Instant.now());
                writer.changed(List.of(currentUserId));
        }

        @Override
        @Transactional(readOnly = true)
        public PushSettingsResponseDto getPushSettings() {
                Long currentUserId = JwtPayload.getCurrentUserPayload().getUserId();

                UserPushSetting setting = userPushSettingRepository.findById(currentUserId).orElse(null);
                return mapToPushSettingsResponseDto(setting != null ? setting.getPreferences() : null);
        }

        @Override
        @Transactional
        public PushSettingsResponseDto updatePushSettings(UpdatePushSettingsRequestDto request) {
                Long currentUserId = JwtPayload.getCurrentUserPayload().getUserId();
                User currentUser = userRepository.findById(currentUserId)
                                .orElseThrow(() -> new AppException(ResponseCode.USER_NOT_FOUND));

                UserPushSetting setting = userPushSettingRepository.findById(currentUserId)
                                .orElseGet(() -> UserPushSetting.builder()
                                                .userId(currentUserId)
                                                .user(currentUser)
                                                .build());

                Map<PushNotificationType, CategorySetting> categories = new EnumMap<>(PushNotificationType.class);
                if (request.getCategories() != null) {
                        for (Map.Entry<PushNotificationType, PushCategorySettingDto> entry : request.getCategories().entrySet()) {
                                PushNotificationType type = entry.getKey();
                                PushCategorySettingDto dto = entry.getValue();
                                if (type != null && dto != null) {
                                        categories.put(type,
                                                        new CategorySetting(dto.isEnabled(), type.getDescription()));
                                }
                        }
                }

                QuietHour quietHour = null;
                if (request.getQuietHours() != null) {
                        QuietHoursDto qhDto = request.getQuietHours();
                        LocalTime startTime = (qhDto.getStartTime() != null && !qhDto.getStartTime().isBlank())
                                        ? LocalTime.parse(qhDto.getStartTime(), Time.TIME_FORMATTER_HH_MM)
                                        : LocalTime.of(22, 0);
                        LocalTime endTime = (qhDto.getEndTime() != null && !qhDto.getEndTime().isBlank())
                                        ? LocalTime.parse(qhDto.getEndTime(), Time.TIME_FORMATTER_HH_MM)
                                        : LocalTime.of(7, 0);

                        quietHour = QuietHour.builder()
                                        .enabled(qhDto.isEnabled())
                                        .startTime(startTime)
                                        .endTime(endTime)
                                        .build();
                }

                PushPreferences existing = setting.getPreferences() != null
                                ? setting.getPreferences() : PushPreferences.createDefault();
                PushPreferences preferences = PushPreferences.builder()
                                .pushEnabled(request.isPushEnabled())
                                .replies(Objects.requireNonNullElse(request.getReplies(), existing.isReplies()))
                                .invitations(Objects.requireNonNullElse(request.getInvitations(), existing.isInvitations()))
                                .comments(Objects.requireNonNullElse(request.getComments(), existing.isComments()))
                                .acceptances(Objects.requireNonNullElse(request.getAcceptances(), existing.isAcceptances()))
                                .categories(categories)
                                .quietHour(quietHour)
                                .soundEnabled(request.isSoundEnabled())
                                .vibrationEnabled(request.isVibrationEnabled())
                                .build();

                setting.setPreferences(preferences);
                setting.setUpdatedAt(Instant.now());
                userPushSettingRepository.save(setting);

                return mapToPushSettingsResponseDto(preferences);
        }

        private PushSettingsResponseDto mapToPushSettingsResponseDto(PushPreferences prefs) {
                if (prefs == null) {
                        prefs = PushPreferences.createDefault();
                }

                Map<PushNotificationType, PushCategorySettingDto> categories = new EnumMap<>(PushNotificationType.class);
                if (prefs.getCategories() != null) {
                        for (Map.Entry<PushNotificationType, CategorySetting> entry : prefs.getCategories()
                                        .entrySet()) {
                                CategorySetting cs = entry.getValue();
                                categories.put(entry.getKey(),
                                                new PushCategorySettingDto(cs.isEnabled(), cs.getDescription()));
                        }
                }

                QuietHoursDto quietHoursDto;
                if (prefs.getQuietHour() != null) {
                        QuietHour qh = prefs.getQuietHour();
                        String startTime = qh.getStartTime() != null
                                        ? qh.getStartTime().format(Time.TIME_FORMATTER_HH_MM)
                                        : "22:00";
                        String endTime = qh.getEndTime() != null ? qh.getEndTime().format(Time.TIME_FORMATTER_HH_MM)
                                        : "07:00";
                        quietHoursDto = QuietHoursDto.builder()
                                        .enabled(qh.isEnabled())
                                        .startTime(startTime)
                                        .endTime(endTime)
                                        .build();
                } else {
                        quietHoursDto = QuietHoursDto.builder()
                                        .enabled(false)
                                        .startTime("22:00")
                                        .endTime("07:00")
                                        .build();
                }

                return PushSettingsResponseDto.builder()
                                .pushEnabled(prefs.isPushEnabled())
                                .socialTrial(socialTrial)
                                .invitations(prefs.isInvitations())
                                .comments(prefs.isComments())
                                .acceptances(prefs.isAcceptances())
                                .replies(prefs.isReplies())
                                .categories(categories)
                                .quietHours(quietHoursDto)
                                .soundEnabled(prefs.isSoundEnabled())
                                .vibrationEnabled(prefs.isVibrationEnabled())
                                .build();
        }
}

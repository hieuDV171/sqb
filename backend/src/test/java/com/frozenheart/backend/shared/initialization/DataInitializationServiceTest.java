package com.frozenheart.backend.shared.initialization;

import com.frozenheart.backend.bootstrap.DataInitializer;
import com.frozenheart.backend.core.entity.user.User;
import com.frozenheart.backend.persistence.badge.BadgeRepository;
import com.frozenheart.backend.persistence.gamification.UserGamificationRepository;
import com.frozenheart.backend.persistence.user.UserProfileRepository;
import com.frozenheart.backend.persistence.user.UserPushSettingRepository;
import com.frozenheart.backend.persistence.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DataInitializationServiceTest {
    @Mock UserRepository users;
    @Mock UserProfileRepository profiles;
    @Mock UserGamificationRepository scores;
    @Mock UserPushSettingRepository settings;
    @Mock PasswordEncoder encoder;
    @Mock BadgeRepository badges;
    @InjectMocks DataInitializationService service;

    @Test
    void initializesTheAdminWithRelatedRecordsAndBadgesOnlyOnce() {
        String email = "test@example.invalid";
        ReflectionTestUtils.setField(service, "adminEmail", email);
        ReflectionTestUtils.setField(service, "adminPassword", "test");
        when(encoder.encode("test")).thenReturn("encoded");
        when(users.existsByEmail(email)).thenReturn(false, true);
        when(users.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(badges.count()).thenReturn(0L, 1L);
        var runner = new DataInitializer(service);
        runner.run();
        runner.run();
        verify(users).save(argThat(u -> email.equals(u.getEmail()) && "encoded".equals(u.getPasswordHash())));
        verify(profiles).save(any());
        verify(scores).save(any());
        verify(settings).save(any());
        verify(badges).saveAll(any());
    }
}

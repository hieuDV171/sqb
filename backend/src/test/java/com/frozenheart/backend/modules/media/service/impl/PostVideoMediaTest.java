package com.frozenheart.backend.modules.media.service.impl;

import com.frozenheart.backend.infrastructure.storage.R2MultipartClient;
import com.frozenheart.backend.core.config.property.R2Properties;
import com.frozenheart.backend.core.constant.ResponseCode;
import com.frozenheart.backend.core.dto.jwt.JwtPayload;
import com.frozenheart.backend.core.entity.media.MediaItem;
import com.frozenheart.backend.core.entity.media.MediaPurpose;
import com.frozenheart.backend.core.entity.media.MediaType;
import com.frozenheart.backend.core.exception.AppException;
import com.frozenheart.backend.modules.media.dto.PresignMediaRequest;
import com.frozenheart.backend.modules.media.dto.PresignMediaRequest.PresignFileItem;
import com.frozenheart.backend.modules.media.service.R2StorageQuota;
import io.minio.MinioClient;
import io.minio.StatObjectArgs;
import io.minio.StatObjectResponse;
import jakarta.validation.Validation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PostVideoMediaTest {
    private static final long MAX_BYTES = 104_857_600L;
    private static final String PUBLIC_URL = "https://media.example.test";

    @Mock MinioClient storage;
    @Mock R2MultipartClient signer;
    @Mock RedisTemplate<String, String> redis;
    @Mock ZSetOperations<String, String> pending;
    @Mock ValueOperations<String, String> values;
    @Mock R2StorageQuota quota;

    private MediaServiceImpl service;

    @BeforeEach
    void setUp() {
        var properties = new R2Properties();
        properties.setBucketName("sqb-media");
        properties.setPublicUrl(PUBLIC_URL);
        service = new MediaServiceImpl(storage, properties, redis, quota, signer);
    }

    @AfterEach
    void clearAuthentication() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void issuesPresignedUrlForPostVideoAtExactly100MiB() throws Exception {
        var auth = new UsernamePasswordAuthenticationToken("test", null, List.of());
        auth.setDetails(JwtPayload.builder().userId(7L).role("STUDENT").build());
        SecurityContextHolder.getContext().setAuthentication(auth);
        when(redis.opsForZSet()).thenReturn(pending);
        when(redis.opsForValue()).thenReturn(values);
        when(signer.presignPut(eq("sqb-media"), argThat(key -> key.startsWith("posts/videos/")),
                eq(MAX_BYTES), anyInt(), eq("video/mp4"))).thenReturn("https://upload.example.test");

        var request = presign("clip.mp4", MAX_BYTES, "video/mp4", MediaPurpose.POST);
        try (var validators = Validation.buildDefaultValidatorFactory()) {
            assertTrue(validators.getValidator().validate(request).isEmpty());
        }
        var item = service.generatePresignedUrls(request).presignedUrls().getFirst();

        assertTrue(item.objectKey().startsWith("posts/videos/"));
        assertEquals(PUBLIC_URL + "/" + item.objectKey(), item.publicUrl());
        verify(quota).reservePresigned(eq("sqb-media"),
                eq(List.of(new R2StorageQuota.SizedUpload(item.objectKey(), MAX_BYTES))), any(Instant.class));
    }

    @Test
    void rejectsLargerVideosAndKeepsLimitsForOtherUploads() {
        var oversizedVideo = presign("clip.mp4", MAX_BYTES + 1, "video/mp4", MediaPurpose.POST);
        try (var validators = Validation.buildDefaultValidatorFactory()) {
            assertEquals(1, validators.getValidator().validate(oversizedVideo).size());
        }
        var postImage = presign("photo.webp", 5 * 1024 * 1024L + 1, "image/webp", MediaPurpose.POST);
        var chatVideo = presign("clip.mp4", 5 * 1024 * 1024L + 1, "video/mp4", MediaPurpose.CHAT);
        for (var request : List.of(oversizedVideo, postImage, chatVideo)) {
            assertInvalid(() -> service.generatePresignedUrls(request));
        }
        verifyNoInteractions(quota, signer, redis);
    }

    @Test
    void rejectsTwoVideosAndCannotDisguiseANewPostVideoAsAnImage() {
        var video = video("a", null, MediaType.VIDEO);
        var other = video("b", null, MediaType.VIDEO);
        assertInvalid(() -> service.validatePostVideos(List.of(video, other), null));
        assertInvalid(() -> service.validatePostVideos(List.of(video, other), List.of(video)));
        assertInvalid(() -> service.validatePostVideos(List.of(video, video), List.of(video)));
        assertInvalid(() -> service.validatePostVideos(List.of(video("a", null, MediaType.IMAGE)), null));
        verifyNoInteractions(storage);
    }

    @Test
    void verifiesStoredSizeEvenIfRequestUnderstatesIt() throws Exception {
        var object = mock(StatObjectResponse.class);
        when(object.size()).thenReturn(MAX_BYTES, MAX_BYTES + 1);
        when(object.contentType()).thenReturn("video/mp4");
        when(storage.statObject(any(StatObjectArgs.class))).thenReturn(object);

        service.validatePostVideos(List.of(video("a", MAX_BYTES, MediaType.VIDEO)), null);
        assertInvalid(() -> service.validatePostVideos(List.of(video("b", 1L, MediaType.VIDEO)), null));
    }

    @Test
    void existingPostsMayKeepOrRemoveVideosWithoutUploadingAgain() {
        var first = MediaItem.of(PUBLIC_URL + "/posts/legacy-a.mp4", MediaType.VIDEO);
        var second = MediaItem.of(PUBLIC_URL + "/posts/legacy-b.mp4", MediaType.VIDEO);
        var original = List.of(first, second);

        service.validatePostVideos(original, original);
        service.validatePostVideos(List.of(second), original);
        verifyNoInteractions(storage);
    }

    private static PresignMediaRequest presign(String name, long size, String type, MediaPurpose purpose) {
        return new PresignMediaRequest(List.of(new PresignFileItem(name, size, type, purpose)));
    }

    private static MediaItem video(String basename, Long size, MediaType type) {
        String key = "posts/videos/" + basename + ".mp4";
        return new MediaItem(key, PUBLIC_URL + "/" + key, type, null, null, size, null, null, null);
    }

    private static void assertInvalid(org.junit.jupiter.api.function.Executable operation) {
        assertEquals(ResponseCode.INVALID_PARAMETER_VALUE, assertThrows(AppException.class, operation).getResponseCode());
    }
}

package com.frozenheart.backend.modules.device.service.impl;

import com.frozenheart.backend.core.security.CurrentActor;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.frozenheart.backend.core.constant.ResponseCode;
import com.frozenheart.backend.core.dto.jwt.JwtPayload;
import com.frozenheart.backend.core.entity.user.UserDevice;
import com.frozenheart.backend.core.exception.AppException;
import com.frozenheart.backend.modules.device.dto.DeviceListResponse;
import com.frozenheart.backend.modules.device.dto.DeviceResponse;
import com.frozenheart.backend.persistence.device.UserDeviceRepository;
import com.frozenheart.backend.modules.device.service.DeviceService;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class DeviceServiceImpl implements DeviceService {

    private final UserDeviceRepository userDeviceRepository;
    private final RedisTemplate<String, String> redisTemplate;

    @Transactional(readOnly = true)
    public DeviceListResponse getMyDevices() {
        JwtPayload payload = CurrentActor.getCurrentUserPayload();
        Long currentUserId = payload.getUserId();
        String currentDeviceId = payload.getDeviceId();

        List<UserDevice> devices = userDeviceRepository.findByUserIdOrderByLastActiveAtDesc(currentUserId);

        List<DeviceResponse> deviceResponses = devices.stream()
                .map(d -> {
                    String deviceId = d.getDeviceId();
                    return new DeviceResponse(
                            d.getId(),
                            deviceId,
                            d.getDeviceName(),
                            d.getPlatform(),
                            d.getOsVersion(),
                            d.getAppVersion(),
                            d.getLastActiveAt(),
                            d.isActive(),
                            deviceId != null && deviceId.equals(currentDeviceId));
                })
                .toList();

        return new DeviceListResponse(deviceResponses);
    }

    @Override
    @Transactional
    public void revokeDevice(String targetDeviceId) {

        JwtPayload payload = CurrentActor.getCurrentUserPayload();
        ensureRemoteDevice(payload, targetDeviceId);
        Long currentUserId = payload.getUserId();
        String currentEmail = payload.getUsername();

        UserDevice device = userDeviceRepository.findByUserIdAndDeviceId(currentUserId, targetDeviceId)
                .orElseThrow(() -> new AppException(ResponseCode.DEVICE_NOT_FOUND));

        device.setActive(false);
        device.setFid(null);
        userDeviceRepository.save(device);

        String redisKey = "rt:" + currentEmail + ":" + targetDeviceId;
        redisTemplate.delete(redisKey);
    }

    @Override
    @Transactional
    public void deleteDevice(String targetDeviceId) {
        JwtPayload payload = CurrentActor.getCurrentUserPayload();
        ensureRemoteDevice(payload, targetDeviceId);
        Long currentUserId = payload.getUserId();
        String currentEmail = payload.getUsername();

        UserDevice device = userDeviceRepository.findByUserIdAndDeviceId(currentUserId, targetDeviceId)
                .orElseThrow(() -> new AppException(ResponseCode.DEVICE_NOT_FOUND));

        if (device.isActive()) {
            String redisKey = "rt:" + currentEmail + ":" + targetDeviceId;
            redisTemplate.delete(redisKey);
        }

        userDeviceRepository.delete(device);
    }

    private void ensureRemoteDevice(JwtPayload payload, String targetDeviceId) {
        if (Objects.equals(payload.getDeviceId(), targetDeviceId)) {
            throw new AppException(ResponseCode.ACTION_NOT_ALLOWED,
                    "Hãy dùng Đăng xuất trong menu tài khoản cho thiết bị hiện tại");
        }
    }

    @Override
    @Transactional
    public void unregisterFid(String fid) {
        if (fid == null || fid.isBlank()) {
            return;
        }
        JwtPayload payload = CurrentActor.getCurrentUserPayload();

        userDeviceRepository.clearMatchingFid(payload.getUserId(), payload.getDeviceId(), fid);
    }

    @Override
    @Transactional
    public void syncFid(String fid) {
        if (fid == null || fid.isBlank()) {
            return;
        }

        JwtPayload payload = CurrentActor.getCurrentUserPayload();
        Long currentUserId = payload.getUserId();
        String currentDeviceId = payload.getDeviceId();

        userDeviceRepository.lockFidForTransaction(fid);
        if (userDeviceRepository.isFidBoundToAnotherDevice(fid, currentUserId, currentDeviceId)) {
            throw new AppException(ResponseCode.FID_ALREADY_BOUND);
        }
        if (userDeviceRepository.syncActiveDeviceFid(currentUserId, currentDeviceId, fid, Instant.now()) == 0) {
            throw new AppException(ResponseCode.DEVICE_NOT_FOUND);
        }
    }

}

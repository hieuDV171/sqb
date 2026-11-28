export const DevicePlatform = {
    WEB: "WEB",
    IOS: "IOS",
    ANDROID: "ANDROID",
    DESKTOP: "DESKTOP",
} as const;

export type DevicePlatform = (typeof DevicePlatform)[keyof typeof DevicePlatform];

export type UserRole = "STUDENT" | "LECTURER" | "ADMIN";
export type AuthTokenType = "ACCESS" | "ONBOARDING";
export type AccountState = "EMAIL_VERIFICATION_REQUIRED" | "PASSWORD_CHANGE_REQUIRED" | "ACTIVE";

export interface UserInfo {
    id: number;
    username: string;
    avatarUrl?: string;
    coverUrl?: string;
    frameUrl?: string;
    verified: boolean;
    profileCompleted: boolean;
    role?: UserRole;
}

export interface LoginRequest {
    email: string;
    password: string;
    deviceId: string;
    platform: DevicePlatform;
    deviceName?: string;
    osVersion?: string;
    appVersion?: string;
    fid?: string;
}

export interface AuthResponse {
    userId: number;
    username: string;
    role: UserRole;
    accessToken: string;
    refreshToken: string | null;
    avatarUrl?: string;
    coverUrl?: string;
    frameUrl?: string;
    verified: boolean;
    profileCompleted: boolean;
    tokenType: AuthTokenType;
    accountState: AccountState;
}

export interface ChangePasswordRequest {
    oldPassword: string;
    newPassword: string;
}

export interface RefreshTokenResponse {
    accessToken: string;
    refreshToken: string | null;
}

export interface AccountDeletionResponse {
  scheduledFor: string | null;
  canCancel: boolean;
}

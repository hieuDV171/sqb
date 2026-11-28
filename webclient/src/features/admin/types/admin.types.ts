import type { UserRole } from '@/features/auth/types/auth.types';
import type { Gender } from '@/features/profile/types/profile.types';

// ==========================================
// ADMIN USER MANAGEMENT & IMPORT DTOS
// ==========================================

export interface SingleUserImportDto {
    email: string;
    fullName: string;
    password?: string;
    studentLecturerCode?: string;
    schoolFaculty?: string;
    major?: string;
    className?: string;
    gender?: Gender;
    dateOfBirth?: string; // Format: "YYYY-MM-DD"
    role?: UserRole;
    timezone?: string;
}

export interface BulkImportRequest {
    users: SingleUserImportDto[];
}

export interface IssuedAccountCredential {
    userId: number;
    email: string;
    fullName: string | null;
    studentLecturerCode: string | null;
    temporaryPassword: string;
}

export interface BulkImportResult {
    totalSuccess: number;
    totalFailed: number;
    errors: string[];
    credentials: IssuedAccountCredential[];
}

export interface AdminResetPasswordRequest {
    email: string;
    newPassword?: string | null;
}

export interface ExcelImportClassResult {
    courseClassId: number;
    classCode: string;
    subjectCode: string;
    subjectName: string;
    semesterName: string;
    totalRowsInFile: number;
    newUsersCreated: number;
    existingUsersFound: number;
    newEnrollments: number;
    alreadyEnrolledCount: number;
    credentials: IssuedAccountCredential[];
}

export interface LecturerSummary {
    id: number;
    fullName: string;
    email: string;
    studentLecturerCode?: string;
    schoolFaculty?: string;
}

export interface CreateSemesterRequest {
    name: string;
    startDate?: string;
}

export interface SemesterResponse {
    semesterId: number;
    name: string;
    startDate?: string | null;
    active: boolean;
    isFinalize: boolean;
    createdAt?: string;
}

export interface AdminSubjectResponse {
    subjectId: number;
    code: string;
    name: string;
}


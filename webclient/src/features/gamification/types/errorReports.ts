import type { QuestionOption } from '@/features/session/types/session.types';

export const reportStatuses = {
  PENDING: 'Chờ thẩm định',
  CONFIRMED: 'Đã xác nhận',
  REJECTED: 'Đã từ chối',
};
export type ReportStatus = keyof typeof reportStatuses;
export interface ReportFilters { status: ReportStatus; page: number; q: string; classId?: number }
export interface ReportPage<T> { items: T[]; hasMore: boolean }
export interface ReportCounts { pending: number; confirmed: number; rejected: number }

interface QuestionSummary {
  questionId: number;
  subjectName: string;
  content: string;
}
export interface ReportGroup extends QuestionSummary {
  classCode: string;
  reportCount: number;
  lastActivity?: string;
  confirmedError: boolean;
}
export interface ReportSubmission extends QuestionSummary {
  sessionId: number;
  description: string;
  submittedAt?: string;
  reviewed: boolean;
}
export interface ErrorReport {
  staffRequest?: boolean;
  reportKey: string;
  description: string;
  createdAt?: string;
  updatedAt?: string;
  status: ReportStatus;
  reviewedAt?: string;
  reviewNote?: string;
}
export interface ReportDetail extends QuestionSummary {
  classCode: string;
  options?: QuestionOption[];
  imageUrls?: string[];
  explanation?: string;
  confirmedError: boolean;
  reports: ErrorReport[];
}
export interface ReportDecision { reportKey: string; confirmed: boolean; notes?: string }

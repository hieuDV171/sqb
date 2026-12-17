import type { QuestionOption, SessionStatus } from '@/features/session/types/session.types';
import type { QuestionDifficulty } from '@/lib/questionDifficulty';
import type { CursorPagination } from "@/types/response.types";

// ==========================================
// 16.1 GET /api/v1/lecturer/sessions/reviewable
// ==========================================

export interface PendingSessionAuthorDto {
  userId?: number;
  fullName: string;
  avatarUrl?: string;
  frameUrl?: string;
}

export interface ReviewableSessionItemDto {
  sessionId: number;
  topic?: string;
  subjectId?: number;
  subjectCode?: string;
  courseClassId?: number;
  classCode?: string;
  semesterId?: number;
  semesterName?: string;
  title: string;
  content: string;
  author: PendingSessionAuthorDto;
  status: string; // PENDING, REVIEWING, RESOLVED
  createdAt: string;
}

export interface ReviewableSessionsResponse {
  items: ReviewableSessionItemDto[];
  pagination: CursorPagination;
}

export interface GetReviewableSessionsParams {
  after?: number;
  before?: number;
  q?: string;
  limit?: number;
  course_class_id?: number;
}

// ==========================================
// 16.2 GET /api/v1/lecturer/sessions/{sessionId}
// ==========================================

export type DuplicateDetectionTier =
  | 'RULE_BASED'
  | 'TRIGRAM'
  | 'P_HASH'
  | 'TEXT_EMBEDDING'
  | 'IMAGE_EMBEDDING';

export interface DuplicateWarning {
  questionId?: number | null;
  questionIndex?: number | null;
  scope?: 'SAME_SESSION' | 'QUESTION_BANK' | null;
  kind?: 'EXACT' | 'ANSWER_CONFLICT' | 'SIMILAR' | null;
  similarQuestionId: number;
  similarityScore?: number | null;
  hammingDistance?: number | null;
  tier: DuplicateDetectionTier;
  matchedSnippet?: string;
  matchedSnipet?: string;
  mediaUrl?: string;
}

export type BankAction = 'WITHDRAW' | 'REQUEST_REVIEW';

export interface DuplicateMatch {
  bankAction?: BankAction | null;
  reviewRequested?: boolean;
  withdrawn?: boolean;
  questionId: number;
  content: string;
  imageUrls: string[];
  options: QuestionOption[];
  explanation?: string | null;
}

export interface QuestionEditLogDto {
  editLogId: number;
  actorType: 'SYSTEM' | 'LECTURER' | 'ADMIN' | string;
  actorName: string;
  status: string;
  beforeState?: unknown;
  afterState?: unknown;
  hallucinationAudit?: unknown;
  createdAt: string;
}

export interface AiRefinement {
  editLogId: number;
  suggestedQuestion: { content?: string; options?: QuestionOption[]; explanation?: string; refusalReason?: string };
  aiMetadata?: { model?: string };
  hallucinationAudit?: {
    isHallucinated: boolean;
    confidenceScore: number;
    violations: { type: string; nodeStatement: string; detail: string; severity: string }[];
  };
}

export interface AiRefinementPreview {
  suggestedQuestion: AiRefinement['suggestedQuestion'];
  model?: string;
}

export type AiRefinementEvent =
  | { type: 'proposal'; data: AiRefinementPreview }
  | { type: 'complete'; data: AiRefinement }
  | { type: 'error'; data: { message: string } };

export interface SessionQuestionReviewDto {
  topicId?: number | null;
  topicName?: string | null;
  canRetryDuplicateCheck?: boolean;
  duplicateCheckStatus?: 'PENDING' | 'RETRY' | 'COMPLETE' | 'NEEDS_REVIEW' | null;
  qualityWarning?: string | null;
  questionId: number;
  content: string;
  imageUrls?: string[];
  options: QuestionOption[];
  correctAnswer: string;
  explanation?: string;
  difficulty?: QuestionDifficulty | null;
  status: 'PENDING' | 'APPROVED' | 'REJECTED' | 'EDITING' | string;
  rejectionCode?: RejectionReasonCode | null;
  rejectionReason?: string | null;
  editLog?: QuestionEditLogDto | null;
}

export interface SessionDetailReviewResponse {
  subjectId?: number;
  qualityWarning?: string | null;
  sessionStatus: SessionStatus;
  items: SessionQuestionReviewDto[];
  duplicateWarnings: DuplicateWarning[];
}

// ==========================================
// 16.3 POST /api/v1/lecturer/sessions/approve
// ==========================================

export interface ApproveQuestionsRequest {
  questionIds: number[];
}

export interface ApproveQuestionsResponse {
  pointsEarned: number;
}

// ==========================================
// 16.4 POST /api/v1/lecturer/sessions/reject
// ==========================================

export interface RejectQuestionsRequest {
  questionIds: number[];
  rejectionCode?: RejectionReasonCode;
  reason?: string;
}

export type RejectionReasonCode =
  | 'DUPLICATE'
  | 'INCORRECT_ANSWER'
  | 'AMBIGUOUS_OR_INCOMPLETE'
  | 'OUT_OF_SCOPE'
  | 'LOW_QUALITY'
  | 'OTHER'
  | 'UNSPECIFIED'
  | 'ERROR_REPORT_CONFIRMED'
  | 'AUTO_REJECTED_ON_COMPLETION';

// ==========================================
// 16.5 PUT /api/v1/lecturer/questions/{questionId}
// ==========================================

export interface EditQuestionRequest {
  topicId?: number | null;
  clearTopic?: boolean;
  content?: string;
  options?: QuestionOption[];
  explanation?: string;
  difficulty?: QuestionDifficulty;
  autoApprove?: boolean;
}

export interface EditQuestionResponse {
  questionId: number;
  status: string;
  reviewedBy: number;
  reviewedAt: string;
}

import type { ReactionType } from '@/features/feed/services/reactService';
import type { QuestionDifficulty } from '@/lib/questionDifficulty';

export interface CursorPaginationDto {
  after?: number | null;
  hasNext: boolean;
}

export type SessionStatus = 'PENDING' | 'REVIEWING' | 'RESOLVED';

export type QuestionSource = 'HOMO_SAPIENS' | 'LLM';

export type QuestionReviewStatus = 'PENDING' | 'APPROVED' | 'REJECTED' | 'EDITING';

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

export interface QuestionOption {
  key: string;
  text: string;
  isCorrect: boolean;
  mediaUrl?: string;
  mediaId?: number;
}

export interface QuestionProposeDto {
  topicId?: number | null;
  content: string;
  mediaUrls?: string[];
  options: QuestionOption[];
  explanation?: string;
  difficulty?: QuestionDifficulty;
  llmGenerated: boolean;
  confidence?: number; // 0.00 - 4.00
}

export interface ProposeSessionRequest {
  title: string;
  content?: string;
  sourceUrl?: string;
  courseClassId: number;
  questions: QuestionProposeDto[];
}

export interface ProposeSessionResponse {
  sessionId: number;
  sessionCode: string;
  subjectId: number;
  courseClassId: number;
  semesterName: string;
  questionCount: number;
  status: SessionStatus;
  createdAt: string;
}

export interface SubjectResponse {
  subjectId: number;
  code: string;
  name: string;
}

export interface CourseClassOptionResponse {
  courseClassId: number;
  classCode: string;
  subjectId: number;
  subjectCode: string;
  subjectName: string;
  semesterId: number;
  semesterName: string;
  activeSemester: boolean;
  canPropose: boolean;
}

export interface SubmissionSessionSummaryDto {
  sessionId: number;
  sessionCode: string;
  title: string;
  content: string;
  subjectId: number;
  subjectName: string;
  subjectCode: string;
  courseClassId: number;
  classCode: string;
  semesterId: number;
  semesterName: string;
  questionCounts: number;
  approvedQuestionCount?: number | null;
  createdAt: string;
  reactCount: number;
  myReaction?: ReactionType | null;
  commentCount: number;
  status: SessionStatus;
}

export interface SubmissionsResponse {
  contents: SubmissionSessionSummaryDto[];
  pagination: CursorPaginationDto;
}

export interface MySubmissionQuestionDto {
  topicId?: number | null;
  topicName?: string | null;
  questionId: number;
  content: string;
  imageUrls: string[];
  options: QuestionOption[];
  explanation?: string;
  difficulty?: QuestionDifficulty | null;
  source?: QuestionSource | null;
  confidenceScore?: number;
  status: QuestionReviewStatus;
  rejectionCode?: RejectionReasonCode | null;
  rejectionReason?: string | null;
  commentCount: number;
  reactCount: number;
  ratingCount: number;
}

export interface MySubmissionDetailResponse {
  sessionId: number;
  sessionCode: string;
  title: string;
  content: string;
  subjectId: number;
  subjectName: string;
  subjectCode: string;
  courseClassId: number;
  classCode: string;
  semesterId: number;
  semesterName: string;
  commentCount: number;
  reactCount: number;
  reviewedByLecturer?: string | null;
  reviewedAt?: string | null;
  createdAt: string;
  status: SessionStatus;
  questions: MySubmissionQuestionDto[];
}

export interface QuestionUpdateDto {
  topicId?: number | null;
  clearTopic?: boolean;
  questionId?: number;
  content: string;
  mediaUrls?: string[];
  options: QuestionOption[];
  explanation?: string;
  difficulty?: QuestionDifficulty;
  source?: QuestionSource;
  confidence?: number;
}

export interface UpdateSubmissionSessionRequest {
  title?: string;
  content?: string;
  sourceUrl?: string;
  courseClassId?: number;
  questions?: QuestionUpdateDto[];
}

export interface GetMySubmissionsParams {
  after?: number;
  limit?: number;
  subject_id?: number;
  status?: SessionStatus;
  q?: string;
}

// Game 2 Gamification types
export interface Game2PredictionRequest {
  sessionId: number;
  predictedLlmCount?: number | null;
  predictedHumanCount?: number | null;
}

export type GameType =
  | 'GAME_1_PARTICIPANTS'
  | 'GAME_2_APPROVED_QUESTIONS'
  | 'GAME_3_AUTHOR_CONFIDENCE'
  | 'GAME_4_SUBJECT_BANK_SIZE'
  | 'GAME_5_REPORT_ERROR'
  | 'GAME_6_LLM_IDENTIFICATION';

export type PredictionTargetType =
  | 'COURSE_CLASS'
  | 'SESSION'
  | 'SUBJECT'
  | 'GAME6_SESSION';

export type PredictionStatus = 'PENDING' | 'RESOLVED';

export interface GamePredictionResponse {
  predictionId: number;
  gameType: GameType;
  targetType: PredictionTargetType;
  targetId: number;
  predictionData: unknown;
  actualData: unknown;
  status: PredictionStatus;
  isCorrect: boolean;
  createdAt: string;
  resolvedAt: string | null;
}

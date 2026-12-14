import type { QuestionOption, CursorPaginationDto, SubmissionSessionSummaryDto } from '@/features/session/types/session.types';
import type { ReactionType } from '@/features/feed/services/reactService';

export type QuestionSource = 'HOMO_SAPIENS' | 'LLM';

export interface MyInteractionDto {
  answered: boolean;
  rated: boolean;
  myReaction?: ReactionType | null;
  myRating?: number | null;
  ratingComment?: string | null;
  reported?: boolean;
  canReport?: boolean;
  reportDescription?: string;
}

export interface HiddenFieldsDto {
  correctAnswer?: string;
  explanation?: string;
  selectedOptions?: Array<{ key: string; text: string }>;
  wasCorrect?: boolean | null;
  questionUpdatedSinceAnswer?: boolean;
}

export interface PracticeQuestionDto {
  confirmedError?: boolean;
  questionId: number;
  questionCode?: string;
  content: string;
  imageUrls?: string[];
  options: QuestionOption[];
  source: QuestionSource;
  createdAt: string;
  updatedAt?: string;
  myInteraction: MyInteractionDto;
  hiddenFields?: HiddenFieldsDto | null;
  reactCount: number;
  commentCount: number;
  ratingCount: number;
}

export interface SessionQuestionsResponse {
  sessionId: number;
  sessionCode?: string;
  title: string;
  content?: string;
  subjectId?: number;
  subjectName?: string;
  subjectCode?: string;
  createdAt: string;
  totalQuestions: number;
  reactCount?: number;
  myReaction?: ReactionType | null;
  questions: PracticeQuestionDto[];
}

export interface AnswerQuestionRequest {
  selectedOptions: string[];
  questionUpdatedAt?: string;
}

export interface AnswerQuestionResponse {
  isCorrect: boolean;
  correctAnswer: string;
  explanation?: string;
}

export interface RatingSummaryDto {
  avgRating: number;
  totalRatings: number;
  distribution: Record<string, number>;
}

export interface QuestionStatisticsResponse {
  totalAnswer: number;
  correctRate: number; // 0.0 to 1.0 (or percentage)
  optionDistribution: Record<string, number>;
  ratingSummary: RatingSummaryDto;
}

export interface RateQuestionRequest {
  rating: number; // 0 to 4
  comment?: string;
}

export interface RateQuestionResponse {
  newAvgRating: number;
  newRatingCount: number;
}

export interface RatingItemDto {
  userId: number;
  reviewerName?: string | null;
  rating: number;
  comment?: string;
  createdAt: string;
}

export interface QuestionRatingsResponse {
  items: RatingItemDto[];
  pagination: CursorPaginationDto;
}

export interface PracticeCatalogParams {
  after?: number;
  limit?: number;
  subject_id?: number;
  q?: string;
}

export type PracticeSetDto = Pick<SubmissionSessionSummaryDto,
  'sessionId' | 'sessionCode' | 'title' | 'content' | 'subjectName' | 'subjectCode'
  | 'questionCounts' | 'createdAt' | 'reactCount' | 'myReaction' | 'commentCount'>;

export interface PracticeCatalogResponse {
  contents: PracticeSetDto[];
  pagination: CursorPaginationDto;
}

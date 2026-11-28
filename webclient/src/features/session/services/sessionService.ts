import { axiosClient } from '@/api/axiosClient';
import type { GlobalResponse } from '@/types/response.types';
import type {
  ProposeSessionRequest,
  ProposeSessionResponse,
  SubjectResponse,
  CourseClassOptionResponse,
  SubmissionsResponse,
  MySubmissionDetailResponse,
  UpdateSubmissionSessionRequest,
  GetMySubmissionsParams,
  Game2PredictionRequest,
  GamePredictionResponse,
} from '../types/session.types';

export const sessionService = {
  /**
   * 15.1 Đề xuất phiên nộp câu hỏi mới
   * POST /api/v1/sessions/propose
   */
  proposeSession: async (
    data: ProposeSessionRequest
  ): Promise<GlobalResponse<ProposeSessionResponse>> => {
    return (await axiosClient.post<GlobalResponse<ProposeSessionResponse>>(
      '/sessions/propose',
      data
    )) as never;
  },

  /**
   * 14b.1 Lấy danh mục tất cả môn học trong hệ thống
   * GET /api/v1/subjects
   */
  getAllSubjects: async (signal?: AbortSignal): Promise<GlobalResponse<SubjectResponse[]>> => {
    return (await axiosClient.get<GlobalResponse<SubjectResponse[]>>('/subjects', { signal })) as never;
  },

  /**
   * Lấy danh sách lớp học phần hiện tại và lịch sử của sinh viên.
   * GET /api/v1/sessions/my-enrolled-course-classes
   */
  getMyEnrolledCourseClasses: async (signal?: AbortSignal): Promise<GlobalResponse<CourseClassOptionResponse[]>> => {
    return (await axiosClient.get<GlobalResponse<CourseClassOptionResponse[]>>(
      '/sessions/my-enrolled-course-classes', { signal }
    )) as never;
  },

  /** Danh sách môn học duy nhất, suy ra từ các lớp học phần để dùng cho bộ lọc. */
  getMyEnrolledSubjects: async (signal?: AbortSignal): Promise<GlobalResponse<SubjectResponse[]>> => {
    const response = await sessionService.getMyEnrolledCourseClasses(signal);
    const subjects = Array.from(
      new Map(
        (response.data || []).map((courseClass) => [
          courseClass.subjectId,
          {
            subjectId: courseClass.subjectId,
            code: courseClass.subjectCode,
            name: courseClass.subjectName,
          },
        ])
      ).values()
    );
    return { ...response, data: subjects } as GlobalResponse<SubjectResponse[]>;
  },

  /**
   * 15.3 Lấy danh sách các phiên nộp câu hỏi của tôi
   * GET /api/v1/sessions/my-submissions
   * Query params: after, limit, subject_id, status, q
   */
  getMySubmissions: async (
    params?: GetMySubmissionsParams
  ): Promise<GlobalResponse<SubmissionsResponse>> => {
    return (await axiosClient.get<GlobalResponse<SubmissionsResponse>>(
      '/sessions/my-submissions',
      {
        params: {
          after: params?.after,
          limit: params?.limit || 10,
          subject_id: params?.subject_id,
          status: params?.status,
          q: params?.q,
        },
      }
    )) as never;
  },

  /**
   * 15.4 Lấy chi tiết phiên nộp câu hỏi của tôi
   * GET /api/v1/sessions/my-submissions/{sessionId}
   */
  getMySubmissionDetail: async (
    sessionId: number
  ): Promise<GlobalResponse<MySubmissionDetailResponse>> => {
    return (await axiosClient.get<GlobalResponse<MySubmissionDetailResponse>>(
      `/sessions/my-submissions/${sessionId}`
    )) as never;
  },

  /**
   * 15.5 Cập nhật phiên nộp câu hỏi (khi ở trạng thái PENDING)
   * PUT /api/v1/sessions/my-submissions/{sessionId}
   */
  updateSubmission: async (
    sessionId: number,
    data: UpdateSubmissionSessionRequest
  ): Promise<GlobalResponse<void>> => {
    return (await axiosClient.put<GlobalResponse<void>>(
      `/sessions/my-submissions/${sessionId}`,
      data
    )) as never;
  },

  /**
   * 15.6 Xóa phiên nộp câu hỏi (khi ở trạng thái PENDING)
   * DELETE /api/v1/sessions/my-submissions/{sessionId}
   */
  deleteSubmission: async (
    sessionId: number
  ): Promise<GlobalResponse<void>> => {
    return (await axiosClient.delete<GlobalResponse<void>>(
      `/sessions/my-submissions/${sessionId}`
    )) as never;
  },

  /**
   * Đặt cược Game 2: Dự đoán số câu hỏi do LLM / Tự biên soạn được duyệt
   * POST /api/v1/games/prediction/approved-questions
   */
  predictGame2: async (
    data: Game2PredictionRequest
  ): Promise<GlobalResponse<GamePredictionResponse>> => {
    return (await axiosClient.post<GlobalResponse<GamePredictionResponse>>(
      '/games/prediction/approved-questions',
      data
    )) as never;
  },
};

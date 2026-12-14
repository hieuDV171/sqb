import { axiosClient } from '@/api/axiosClient';
import type { GlobalResponse } from '@/types/response.types';
import type {
  ReportCounts, ReportDecision, ReportDetail, ReportFilters, ReportGroup, ReportPage, ReportSubmission,
} from '../types/errorReports';

const path = '/games/error-reports';
async function get<T>(suffix: string, signal: AbortSignal, params?: object) {
  return (await axiosClient.get<unknown, GlobalResponse<T>>(path + suffix, { signal, params })).data;
}

export const errorReports = {
  counts: (signal: AbortSignal) => get<ReportCounts>('/counts', signal),
  mine: (page: number, signal: AbortSignal) => get<ReportPage<ReportSubmission>>('/mine', signal, { page }),
  groups: (filters: ReportFilters, signal: AbortSignal) => get<ReportPage<ReportGroup>>('', signal, filters),
  detail: (id: number, signal: AbortSignal) => get<ReportDetail>('/' + id, signal),
  review: (id: number, data: ReportDecision) => axiosClient.post(path + '/' + id + '/review', data),
};

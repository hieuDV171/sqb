import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useAuthStore } from '@/features/auth/stores/useAuthStore';
import { toast } from '@/stores/useToastStore';
import { errorReports } from '../services/errorReports';
import type { ReportDecision, ReportFilters } from '../types/errorReports';

function useScope() {
  const user = useAuthStore(state => state.user);
  return ['errorReports', user?.id, user?.role] as const;
}

export function useReportCounts() {
  const scope = useScope();
  return useQuery({
    queryKey: [...scope, 'counts'],
    refetchOnMount: 'always',
    queryFn: ({ signal }) => errorReports.counts(signal),
    enabled: scope[2] === 'LECTURER' || scope[2] === 'ADMIN',
  });
}

export function useMyReports(page: number) {
  return useQuery({
    refetchOnMount: 'always',
    queryKey: [...useScope(), 'mine', page],
    queryFn: ({ signal }) => errorReports.mine(page, signal),
  });
}

export function useReportGroups(filters: ReportFilters) {
  return useQuery({
    refetchOnMount: 'always',
    queryKey: [...useScope(), 'groups', filters],
    queryFn: ({ signal }) => errorReports.groups(filters, signal),
  });
}

export function useReportDetail(id: number) {
  return useQuery({
    refetchOnMount: 'always',
    queryKey: [...useScope(), 'detail', id],
    queryFn: ({ signal }) => errorReports.detail(id, signal),
    refetchOnWindowFocus: false,
    retry: false,
  });
}

export function useReportReview(id: number) {
  const client = useQueryClient();
  const scope = useScope();
  return useMutation({
    mutationFn: (data: ReportDecision) => errorReports.review(id, data),
    onSuccess: async (_, decision) => {
      if (useAuthStore.getState().user?.id !== scope[1]) return;
      toast.success(decision.confirmed ? 'Đã xác nhận báo lỗi.' : 'Đã từ chối báo lỗi.');
      const roots = [scope, ['practiceSession'], ['search'], ['gamification'], ['exams'], ['review-duplicate-matches']];
      await Promise.all(roots.map(queryKey => client.invalidateQueries({ queryKey })));
    },
  });
}

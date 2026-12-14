import { Link } from 'react-router-dom';
import { ArrowRight, RefreshCw } from 'lucide-react';
import { Button } from '@/components/ui/button';
import { EmptyState } from '@/components/ui/empty-state';
import { ErrorState } from '@/components/ui/error-state';
import { Skeleton } from '@/components/ui/skeleton';
import { useAuthStore } from '@/features/auth/stores/useAuthStore';
import { useCourseClasses } from '@/features/course-class/hooks/useCourseClasses';
import { ReportPages } from '@/features/gamification/components/ErrorReportSummary';
import { useReportGroups } from '@/features/gamification/hooks/useErrorReports';
import { reportStatuses, type ReportFilters } from '@/features/gamification/types/errorReports';
import { PendingSessionFilterBar } from './PendingSessionFilterBar';

interface Props {
  filters: ReportFilters;
  update: (name: 'q' | 'classId' | 'status' | 'page', value?: string) => void;
  detailLink: (id: number) => string;
}

export function ErrorReportQueue({ filters, update, detailLink }: Props) {
  const admin = useAuthStore(state => state.user?.role === 'ADMIN');
  const classes = useCourseClasses(admin);
  const query = useReportGroups(filters);
  return (
    <>
      <header className="flex flex-wrap items-center justify-between gap-3">
        <div className="space-y-1">
          <h1 className="text-2xl font-bold tracking-tight">Báo lỗi câu hỏi</h1>
          <p className="text-sm text-muted-foreground">
            {admin ? 'Tất cả lớp học phần' : 'Các lớp bạn phụ trách'} · Các báo lỗi được nhóm theo câu hỏi.
          </p>
        </div>
        <Button variant="outline" disabled={query.isFetching} onClick={() => void query.refetch()}>
          <RefreshCw aria-hidden /> Làm mới
        </Button>
      </header>
      <PendingSessionFilterBar search={filters.q} onSearchChange={q => update('q', q)}
        selectedClassId={filters.classId} onClassChange={id => update('classId', id?.toString())}
        courseClasses={classes.data ?? []} isLoadingClasses={classes.isPending} />
      {classes.isError && <ErrorState title="Không tải được lớp học phần" onRetry={() => void classes.refetch()} />}
      <div role="group" aria-label="Trạng thái báo lỗi" className="flex flex-wrap gap-1">
        {Object.entries(reportStatuses).map(([status, label]) => (
          <Button key={status} className="min-h-11" aria-pressed={filters.status === status}
            variant={filters.status === status ? 'secondary' : 'ghost'} onClick={() => update('status', status)}>
            {label}
          </Button>
        ))}
      </div>
      {query.isPending ? <Skeleton className="h-36 rounded-2xl" /> : query.isError ? (
        <ErrorState title="Không tải được báo lỗi" onRetry={() => void query.refetch()} />
      ) : (
        <>
          {!query.data.items.length && <EmptyState title="Không có báo lỗi phù hợp" description="Thử đổi bộ lọc hoặc trạng thái." />}
          {query.data.items.map(item => (
            <Link key={item.questionId} to={detailLink(item.questionId)}
              className="block space-y-3 rounded-2xl border border-border bg-card p-4 hover:border-academic focus-visible:ring-2 focus-visible:ring-ring sm:p-5">
              <div className="flex flex-wrap items-center justify-between gap-2 text-sm">
                <span className="font-semibold text-academic">{item.subjectName} · {item.classCode}</span>
                <span className="rounded-lg bg-surface-subtle px-2 py-1 font-medium">{item.reportCount} báo lỗi</span>
              </div>
              <p className="line-clamp-3 wrap-break-word font-medium leading-relaxed">{item.content}</p>
              <div className="flex flex-wrap items-center justify-between gap-2 text-sm">
                <span className="text-muted-foreground">
                  {item.lastActivity && new Date(item.lastActivity).toLocaleString('vi-VN')}
                  {item.confirmedError && ' · Đã thu hồi khỏi ngân hàng'}
                </span>
                <span className="flex items-center gap-1 font-semibold text-primary">
                  {filters.status === 'PENDING' ? 'Xem và thẩm định' : 'Xem chi tiết'} <ArrowRight className="size-4" aria-hidden />
                </span>
              </div>
            </Link>
          ))}
          <ReportPages page={filters.page} hasMore={query.data.hasMore} change={n => update('page', n.toString())} />
        </>
      )}
    </>
  );
}

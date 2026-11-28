import type { ReactElement } from 'react';
import { ClipboardCheck, RefreshCw } from 'lucide-react';
import { Button } from '@/components/ui/button';
import { CursorPagination, type PageCursor } from '@/components/ui/cursor-pagination';
import { EmptyState } from '@/components/ui/empty-state';
import { ErrorState } from '@/components/ui/error-state';
import { Skeleton } from '@/components/ui/skeleton';
import { useAuthStore } from '@/features/auth/stores/useAuthStore';
import { useCourseClasses } from '@/features/course-class/hooks/useCourseClasses';
import { useReviewableSessions } from '../hooks/useReviewableSessions';
import { PendingSessionCard } from './PendingSessionCard';
import { PendingSessionFilterBar } from './PendingSessionFilterBar';

interface PendingReviewsProps {
  search: string;
  selectedClassId?: number;
  cursor: PageCursor;
  onSearchChange: (value: string) => void;
  onClassChange: (id: number | undefined) => void;
  onPageChange: (cursor: PageCursor) => void;
  renderReviewLink: (sessionId: number) => ReactElement;
}

export function PendingReviews({
  search, selectedClassId, cursor, onSearchChange, onClassChange, onPageChange, renderReviewLink,
}: PendingReviewsProps) {
  const isAdmin = useAuthStore((state) => state.user?.role === 'ADMIN');
  const classes = useCourseClasses(isAdmin);
  const sessions = useReviewableSessions({ course_class_id: selectedClassId, q: search.trim(), ...cursor });
  const visible = sessions.data?.items ?? [];

  return (
    <>
      <header className="flex flex-wrap items-end justify-between gap-4 border-b border-border pb-5">
        <div className="space-y-2">
          <p className="flex items-center gap-2 text-sm font-semibold text-academic">
            <ClipboardCheck aria-hidden="true" className="size-4" /> Không gian giảng viên
          </p>
          <h1 className="text-2xl font-bold tracking-tight sm:text-3xl">Phiên cần duyệt</h1>
          <p className="text-sm text-muted-foreground">Xét duyệt câu hỏi sinh viên đề xuất theo lớp học phần.</p>
        </div>
        <Button variant="outline" className="min-h-11" onClick={() => void sessions.refetch()} disabled={sessions.isFetching}>
          <RefreshCw aria-hidden="true" /> Làm mới
        </Button>
      </header>

      <PendingSessionFilterBar
        search={search}
        onSearchChange={onSearchChange}
        selectedClassId={selectedClassId}
        onClassChange={onClassChange}
        courseClasses={classes.data ?? []}
        isLoadingClasses={classes.isPending}
      />
      {classes.isError && (
        <p className="flex flex-wrap items-center gap-2 text-sm text-destructive" role="status">
          Không tải được bộ lọc lớp học phần.
          <Button variant="ghost" className="min-h-11" onClick={() => void classes.refetch()}>Thử lại</Button>
        </p>
      )}

      {sessions.isPending ? (
        <div role="status" aria-label="Đang tải phiên cần duyệt" className="space-y-3">
          {[1, 2, 3].map((key) => <Skeleton key={key} className="h-36 rounded-2xl" />)}
        </div>
      ) : !sessions.data ? (
        <ErrorState title="Không thể tải phiên cần duyệt" onRetry={() => void sessions.refetch()} />
      ) : (
        <section aria-label="Danh sách phiên cần duyệt" className="space-y-3">
          {sessions.isRefetchError && (
            <p role="status" className="text-sm text-destructive">Không tải được danh sách mới nhất. Dùng nút Làm mới để thử lại.</p>
          )}
          {visible.length === 0 ? (
            <EmptyState
              title={search.trim() ? 'Không tìm thấy phiên phù hợp' : 'Chưa có phiên cần duyệt'}
              description="Thử đổi từ khóa hoặc chọn lớp học phần khác."
            />
          ) : (
            visible.map((session) => (
              <PendingSessionCard key={session.sessionId} session={session} reviewLink={renderReviewLink(session.sessionId)} />
            ))
          )}
        </section>
      )}
      <CursorPagination pagination={sessions.data?.pagination} cursor={cursor}
        busy={sessions.isFetching} onChange={onPageChange} />
    </>
  );
}

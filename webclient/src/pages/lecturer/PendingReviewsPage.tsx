import { Link, useSearchParams } from 'react-router-dom';
import type { PageCursor } from '@/components/ui/cursor-pagination';
import { useReportCounts } from '@/features/gamification/hooks/useErrorReports';
import { ErrorReportQueue } from '@/features/lecturer/components/ErrorReportQueue';
import { ErrorReportDetail } from '@/features/lecturer/components/ErrorReportDetail';
import { PendingReviews } from '@/features/lecturer/components/PendingReviews';

export function PendingReviewsPage() {
  const [params, setParams] = useSearchParams();
  const counts = useReportCounts();
  const errors = params.get('tab') === 'errors';
  const questionId = Number(params.get('questionId'));
  const back = new URLSearchParams(params);
  back.delete('questionId');
  const classId = Number(params.get('classId'));
  const selectedClassId = Number.isSafeInteger(classId) && classId > 0 ? classId : undefined;
  const search = params.get('q') ?? '';
  const readCursor = (key: 'after' | 'before') => {
    const value = Number(params.get(key));
    return Number.isSafeInteger(value) && value > 0 ? value : undefined;
  };
  const before = readCursor('before');
  const cursor: PageCursor = before === undefined ? { after: readCursor('after') } : { before };
  const queueSearch = params.toString();

  function changePage(page: PageCursor) {
    const next = new URLSearchParams(params);
    next.delete('before');
    next.delete('after');
    if (page.before !== undefined) next.set('before', String(page.before));
    if (page.after !== undefined) next.set('after', String(page.after));
    setParams(next);
  }

  function updateFilter(key: 'q' | 'classId' | 'status' | 'page', value?: string) {
    const next = new URLSearchParams(params);
    next.delete('before');
    next.delete('after');
    next.delete('page');
    if (value) next.set(key, value);
    else next.delete(key);
    setParams(next, { replace: true });
  }

  if (errors && Number.isSafeInteger(questionId) && questionId > 0) {
    return <ErrorReportDetail key={questionId} id={questionId} backTo={'?' + back.toString()} />;
  }

  const page = Number(params.get('page'));
  const status = params.get('status');
  return (
    <div className="mx-auto max-w-5xl space-y-5 pb-10">
      <nav aria-label="Hàng đợi kiểm duyệt" className="flex flex-wrap gap-1 border-b border-border text-sm font-medium">
        <Link to="/lecturer/sessions" aria-current={!errors ? 'page' : undefined}
          className="px-3 py-3 text-muted-foreground hover:text-foreground aria-current:border-b-2 aria-current:border-academic aria-current:text-academic">
          Phiên cần duyệt
        </Link>
        <Link to="?tab=errors" aria-current={errors ? 'page' : undefined}
          className="px-3 py-3 text-muted-foreground hover:text-foreground aria-current:border-b-2 aria-current:border-academic aria-current:text-academic">
          Báo lỗi câu hỏi
          {!!counts.data?.pending && <span className="ml-1 rounded-full bg-academic-soft px-2 py-0.5 text-xs text-academic" aria-label={counts.data.pending + ' báo lỗi chờ thẩm định'}>{counts.data.pending}</span>}
        </Link>
      </nav>
      {errors ? (
        <ErrorReportQueue filters={{
          q: search, classId: selectedClassId,
          page: Number.isSafeInteger(page) && page > 0 ? page : 0,
          status: status === 'CONFIRMED' || status === 'REJECTED' ? status : 'PENDING',
        }}
          update={updateFilter}
          detailLink={(id) => '?' + queueSearch + '&questionId=' + id}
        />
      ) : (
        <PendingReviews
          search={search}
          selectedClassId={selectedClassId}
          cursor={cursor}
          onSearchChange={(value) => updateFilter('q', value)}
          onClassChange={(id) => updateFilter('classId', id?.toString())}
          onPageChange={changePage}
          renderReviewLink={(id) => <Link to={`/lecturer/sessions/${id}/review`} state={{ queueSearch }} />}
        />
      )}
    </div>
  );
}

import { Link, useSearchParams } from 'react-router-dom';
import type { PageCursor } from '@/components/ui/cursor-pagination';
import { PendingReviews } from '@/features/lecturer/components/PendingReviews';

export function PendingReviewsPage() {
  const [params, setParams] = useSearchParams();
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

  function updateFilter(key: 'q' | 'classId', value?: string) {
    const next = new URLSearchParams(params);
    next.delete('before');
    next.delete('after');
    if (value) next.set(key, value);
    else next.delete(key);
    setParams(next, { replace: true });
  }

  return (
    <div className="mx-auto max-w-5xl space-y-5 pb-10">
      <PendingReviews
        search={search}
        selectedClassId={selectedClassId}
        cursor={cursor}
        onSearchChange={(value) => updateFilter('q', value)}
        onClassChange={(id) => updateFilter('classId', id?.toString())}
        onPageChange={changePage}
        renderReviewLink={(id) => <Link to={`/lecturer/sessions/${id}/review`} state={{ queueSearch }} />}
      />
    </div>
  );
}

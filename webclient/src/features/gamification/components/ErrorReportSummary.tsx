import { useState } from 'react';
import { ArrowRight, ClipboardCheck } from 'lucide-react';
import { Link } from 'react-router-dom';
import { Button } from '@/components/ui/button';
import { ErrorState } from '@/components/ui/error-state';
import { Skeleton } from '@/components/ui/skeleton';
import { useMyReports, useReportCounts } from '../hooks/useErrorReports';

export function ErrorReportSummary() {
  const counts = useReportCounts();
  return (
    <section className="space-y-5 rounded-2xl border border-border bg-card p-4 sm:p-6">
      <h2 className="flex items-center gap-2 text-xl font-bold"><ClipboardCheck className="text-academic" aria-hidden /> Thẩm định báo lỗi</h2>
      {counts.isPending ? <Skeleton className="h-24" /> : counts.isError ? (
        <ErrorState title="Không tải được thống kê báo lỗi" onRetry={() => void counts.refetch()} />
      ) : (
        <dl className="grid gap-3 sm:grid-cols-3">
          {[
            ['Chờ thẩm định', counts.data.pending],
            ['Đã xác nhận', counts.data.confirmed],
            ['Đã từ chối', counts.data.rejected],
          ].map(([label, value]) => (
            <div key={label} className="flex items-center justify-between rounded-xl bg-surface-subtle p-4">
              <dt className="text-sm">{label}</dt>
              <dd className="text-xl font-semibold text-academic tabular-nums">{value}</dd>
            </div>
          ))}
        </dl>
      )}
      <Button nativeButton={false} render={<Link to="/lecturer/sessions?tab=errors" />}>
        Mở hàng đợi báo lỗi <ArrowRight aria-hidden />
      </Button>
    </section>
  );
}

export function ReportPages({ page, hasMore, change }: { page: number; hasMore: boolean; change: (n: number) => void }) {
  if (!page && !hasMore) return null;
  return (
    <nav aria-label="Trang báo lỗi" className="flex items-center justify-between gap-2 text-sm">
      <Button variant="outline" disabled={!page} onClick={() => change(page - 1)}>Trước</Button>
      Trang {page + 1}
      <Button variant="outline" disabled={!hasMore} onClick={() => change(page + 1)}>Sau</Button>
    </nav>
  );
}

export function MyErrorReports() {
  const [page, setPage] = useState(0);
  const history = useMyReports(page);
  return (
    <section className="space-y-3 rounded-2xl border border-border bg-card p-4 sm:p-6">
      <h3 className="text-lg font-semibold">Báo lỗi của bạn</h3>
      {history.isPending ? <Skeleton className="h-24" /> : history.isError ? (
        <ErrorState title="Không tải được lịch sử báo lỗi" onRetry={() => void history.refetch()} />
      ) : (
        <>
          {!history.data.items.length && <p className="text-sm text-muted-foreground">Bạn chưa gửi báo lỗi nào.</p>}
          {history.data.items.map(item => (
            <Link key={item.questionId} className="block space-y-2 rounded-xl border border-border p-4 hover:bg-surface-subtle"
              to={'/sessions/' + item.sessionId + '/practice?questionId=' + item.questionId}>
              <div className="flex flex-wrap items-center justify-between gap-2 text-sm">
                <span className="font-medium text-academic">{item.subjectName}</span>
                <span className="text-muted-foreground">{item.reviewed ? 'Đã thẩm định' : 'Đã gửi'}
                  {item.submittedAt && ' · ' + new Date(item.submittedAt).toLocaleDateString('vi-VN')}</span>
              </div>
              <p className="line-clamp-2 wrap-break-word font-medium">{item.content}</p>
              <p className="wrap-break-word text-sm text-muted-foreground">{item.description}</p>
            </Link>
          ))}
          <ReportPages page={page} hasMore={history.data.hasMore} change={setPage} />
        </>
      )}
    </section>
  );
}

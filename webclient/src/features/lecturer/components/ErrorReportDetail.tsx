import { useId, useState, type SubmitEvent } from 'react';
import { Link } from 'react-router-dom';
import { ArrowLeft, Check, RefreshCw, X } from 'lucide-react';
import { ActionError } from '@/components/ui/action-error';
import { Button } from '@/components/ui/button';
import { ErrorState } from '@/components/ui/error-state';
import { Form, ValidatedField } from '@/components/ui/form';
import { Skeleton } from '@/components/ui/skeleton';
import { getActionErrorMessage } from '@/lib/errorMessage';
import { useReportDetail, useReportReview } from '@/features/gamification/hooks/useErrorReports';
import { reportStatuses, type ErrorReport, type ReportDetail } from '@/features/gamification/types/errorReports';

function OriginalQuestion({ data }: { data: ReportDetail }) {
  return (
    <article className="min-w-0 space-y-4 rounded-2xl border border-border bg-card p-4 sm:p-5">
      <div className="text-sm font-semibold text-academic">{data.subjectName} · {data.classCode}</div>
      {data.confirmedError && (
        <p className="rounded-xl bg-warning-soft p-3 text-sm">Đã thu hồi khỏi ngân hàng. Bạn vẫn có thể xét các báo lỗi đã gửi.</p>
      )}
      <h2 className="whitespace-pre-wrap wrap-break-word font-semibold leading-relaxed">{data.content}</h2>
      {data.imageUrls?.map((url, i) => <img src={url} key={url} alt={'Ảnh đề bài ' + (i + 1)} className="max-w-full rounded-xl" />)}
      <ul className="space-y-2">
        {data.options?.map(option => (
          <li key={option.key} className="space-y-2 rounded-xl border border-border p-3 text-sm">
            <p className="whitespace-pre-wrap wrap-break-word"><strong>{option.key}. </strong>{option.text}</p>
            {option.mediaUrl && <img src={option.mediaUrl} alt={'Ảnh đáp án ' + option.key} className="max-w-full rounded-lg" />}
            {option.isCorrect && <span className="flex items-center gap-1 text-xs font-semibold text-academic"><Check aria-hidden className="size-4" /> Đáp án gốc</span>}
          </li>
        ))}
      </ul>
      {data.explanation && (
        <div className="space-y-1 rounded-xl bg-surface-subtle p-3 text-sm">
          <h3 className="font-semibold">Lời giải gốc</h3>
          <p className="whitespace-pre-wrap wrap-break-word leading-relaxed">{data.explanation}</p>
        </div>
      )}
    </article>
  );
}

type Selection = { key: string; confirmed: boolean };

function DecisionForm({ item, withdrawn, review, confirm, select }: {
  item: ErrorReport;
  withdrawn: boolean;
  review: ReturnType<typeof useReportReview>;
  confirm?: boolean;
  select: (selection?: Selection) => void;
}) {
  const field = useId();
  const [notes, setNotes] = useState('');
  function submit(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault();
    if (confirm == null || review.isPending) return;
    review.mutate({ reportKey: item.reportKey, confirmed: confirm, notes: notes.trim() || undefined });
  }
  return (
    <Form className="space-y-3 text-sm" onSubmit={submit}>
      <div className="flex flex-wrap gap-2">
        <Button type="button" aria-pressed={confirm === true} variant={confirm ? 'default' : 'outline'}
          disabled={review.isPending} onClick={() => select({ key: item.reportKey, confirmed: true })}><Check aria-hidden /> Xác nhận lỗi</Button>
        <Button type="button" aria-pressed={confirm === false} variant={confirm === false ? 'secondary' : 'outline'}
          disabled={review.isPending} onClick={() => select({ key: item.reportKey, confirmed: false })}><X aria-hidden /> Từ chối</Button>
      </div>
      {confirm !== undefined && (
        <>
          <p className="leading-relaxed text-muted-foreground">
            {confirm && item.staffRequest
              ? withdrawn ? 'Câu hỏi đã được thu hồi. Xác nhận này không thay đổi điểm trò chơi.'
                : 'Câu hỏi sẽ bị loại khỏi nguồn tạo đề mới. Giảng viên và tác giả đều giữ nguyên điểm trò chơi.'
              : confirm ? withdrawn
              ? 'Người báo nhận 0,5 điểm bí mật. Tác giả không bị trừ thêm điểm.'
              : 'Câu hỏi sẽ bị loại khỏi ngân hàng và có cảnh báo khi luyện tập. Người báo nhận 0,5 điểm bí mật. Tác giả bị trừ 1 điểm ở lần xác nhận đầu tiên.'
              : 'Đóng báo lỗi này và giữ nguyên câu hỏi. Người báo không thể gửi lại.'}
          </p>
          <label className="block font-medium" htmlFor={field}>Ghi chú thẩm định (tùy chọn)</label>
          <ValidatedField>
            <textarea id={field} value={notes} onChange={e => setNotes(e.target.value)} maxLength={500} rows={3}
              className="block w-full rounded-xl border border-input bg-background p-3 focus-visible:ring-2 focus-visible:ring-ring" />
          </ValidatedField>
          <div className="flex flex-wrap gap-2">
            <Button type="submit" disabled={review.isPending}>
              {review.isPending ? 'Đang lưu…' : confirm ? 'Lưu xác nhận' : 'Lưu từ chối'}
            </Button>
            <Button type="button" variant="ghost" disabled={review.isPending} onClick={() => select()}>Hủy</Button>
          </div>
        </>
      )}
      {confirm !== undefined && review.isError && <ActionError message={getActionErrorMessage(review.error, 'Không lưu được kết luận. Hãy tải lại báo lỗi.')} />}
    </Form>
  );
}

function scrollToTitle(title: HTMLHeadingElement | null) {
  if (title && title.getBoundingClientRect().top < 72) title.scrollIntoView({ block: 'start' });
}

export function ErrorReportDetail({ id, backTo }: { id: number; backTo: string }) {
  const query = useReportDetail(id);
  const review = useReportReview(id);
  const [active, setActive] = useState<Selection>();
  const data = query.data;
  function select(selection?: Selection) {
    review.reset();
    setActive(selection);
  }
  return (
    <div className="mx-auto max-w-6xl space-y-5 pb-10">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <Button variant="ghost" nativeButton={false} render={<Link to={backTo} />}><ArrowLeft aria-hidden /> Hàng đợi báo lỗi</Button>
        <Button variant="outline" disabled={query.isFetching || review.isPending} onClick={() => void query.refetch()}>
          <RefreshCw aria-hidden /> Tải lại
        </Button>
      </div>
      <h1 ref={scrollToTitle} className="scroll-mt-24 text-2xl font-bold tracking-tight">Thẩm định báo lỗi</h1>
      {query.isPending ? <Skeleton className="h-72 rounded-2xl" /> : query.isError || !data ? (
        <ErrorState title="Không tải được báo lỗi" message="Hãy kiểm tra lại quyền phụ trách lớp hoặc thử tải lại."
          onRetry={() => void query.refetch()} />
      ) : (
        <div className="grid items-start gap-4 lg:grid-cols-2">
          <OriginalQuestion data={data} />
          <section className="min-w-0 space-y-3">
            <h2 className="font-semibold">{data.reports.length} báo lỗi · {data.reports.filter(r => r.status === 'PENDING').length} chờ thẩm định</h2>
            {data.reports.map(item => {
              const time = item.updatedAt ?? item.createdAt;
              return (
                <article key={item.reportKey} className="space-y-3 rounded-2xl border border-border bg-card p-4 sm:p-5">
                  <div className="flex flex-wrap items-center justify-between gap-2 text-sm">
                    <span className="font-semibold text-academic">{reportStatuses[item.status]}</span>
                    <span className="text-muted-foreground">{time && new Date(time).toLocaleString('vi-VN')}</span>
                  </div>
                  {item.staffRequest && <p className="text-sm font-semibold text-academic">Giảng viên đề nghị xem xét đáp án</p>}
                  <p className="whitespace-pre-wrap wrap-break-word leading-relaxed">{item.description}</p>
                  {item.status !== 'PENDING' ? (
                    <div className="space-y-1 border-t border-border pt-3 text-sm text-muted-foreground">
                      {item.reviewedAt && <p>Thẩm định lúc {new Date(item.reviewedAt).toLocaleString('vi-VN')}</p>}
                      {item.reviewNote && <p className="whitespace-pre-wrap wrap-break-word">{item.reviewNote}</p>}
                    </div>
                  ) : (
                    <DecisionForm review={review} item={item} withdrawn={data.confirmedError}
                      confirm={active?.key === item.reportKey ? active.confirmed : undefined} select={select} />
                  )}
                </article>
              );
            })}
          </section>
        </div>
      )}
    </div>
  );
}

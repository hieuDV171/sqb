import { useId, useState, type SubmitEvent } from 'react';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { CheckCircle2, FileSearch, Undo2 } from 'lucide-react';
import { Button } from '@/components/ui/button';
import { ActionError } from '@/components/ui/action-error';
import { Form, ValidatedField } from '@/components/ui/form';
import { getActionErrorMessage } from '@/lib/errorMessage';
import { reviewService } from '../services/reviewService';
import type { BankAction, DuplicateMatch } from '../types/review.types';

interface Props {
  sessionId: number;
  questionId: number;
  match: DuplicateMatch;
  sourceOptions: DuplicateMatch['options'];
  disabled: boolean;
}

function answers(options: DuplicateMatch['options']) {
  return options.filter(option => option.isCorrect)
    .map(option => [option.key, option.text].filter(Boolean).join('. ')).join(', ') || 'Chưa xác định';
}

export function BankConflictAction({ sessionId, questionId, match, sourceOptions, disabled }: Props) {
  const field = useId();
  const [expanded, setExpanded] = useState(false);
  const [reason, setReason] = useState('');
  const queryClient = useQueryClient();
  const action = match.bankAction;
  const withdraw = action === 'WITHDRAW';
  const mutation = useMutation({
    mutationFn: async (choice: BankAction) => {
      await reviewService.resolveBankConflict(sessionId, questionId, match.questionId, choice, reason.trim());
      return choice;
    },
    onSuccess: () => {
      // Preserve the receipt until the dialog is closed. Reload on the next open.
      void queryClient.invalidateQueries({ queryKey: ['review-duplicate-matches'], refetchType: 'none' });
      for (const key of ['errorReports', 'practiceSession', 'search', 'exams', 'my-submission-detail']) {
        void queryClient.invalidateQueries({ queryKey: [key] });
      }
    },
  });

  function submit(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault();
    event.stopPropagation();
    if (action && !disabled && !mutation.isPending && reason.trim()) mutation.mutate(action);
  }

  if (match.withdrawn) {
    return <p role="status" className="text-sm font-semibold text-warning">Câu #{match.questionId} đã được thu hồi khỏi nguồn tạo đề mới.</p>;
  }

  if (mutation.isSuccess || match.reviewRequested) {
    return (
      <p role="status" className="flex items-start gap-2 rounded-xl bg-success-soft p-3 text-sm font-semibold text-success">
        <CheckCircle2 aria-hidden className="size-5 shrink-0" />
        {mutation.data === 'WITHDRAW'
          ? `Đã thu hồi câu #${match.questionId}. Bạn vẫn cần quyết định câu đang duyệt.`
          : `Đã gửi yêu cầu xem xét câu #${match.questionId}. Câu hỏi vẫn được giữ trong ngân hàng cho đến khi có kết luận.`}
      </p>
    );
  }

  return (
    <div className="space-y-3 border-t border-border pt-3 text-sm">
      <div className="grid gap-2 sm:grid-cols-2">
        <div className="rounded-xl bg-card p-3">
          <p className="text-xs text-muted-foreground">Câu đang duyệt · #{questionId}</p>
          <p className="mt-1 wrap-break-word font-semibold">{answers(sourceOptions)}</p>
        </div>
        <div className="rounded-xl bg-warning-soft p-3">
          <p className="text-xs text-warning">Ngân hàng · #{match.questionId}</p>
          <p className="mt-1 wrap-break-word font-semibold">{answers(match.options)}</p>
        </div>
      </div>
      {action && !expanded && (
        <div className="space-y-2">
          <p className="text-muted-foreground">{withdraw
            ? 'Bạn có quyền thu hồi câu trong ngân hàng nếu đáp án đã lưu bị sai.'
            : 'Câu này thuộc lớp khác. Giảng viên phụ trách hoặc quản trị viên sẽ xem xét yêu cầu.'}</p>
          <Button type="button" className="min-h-11" variant={withdraw ? 'destructive' : 'default'}
            disabled={disabled} onClick={() => setExpanded(true)}>
            {withdraw ? <Undo2 aria-hidden /> : <FileSearch aria-hidden />}
            {withdraw ? 'Thu hồi câu trong ngân hàng' : 'Đề nghị xem xét lại'}
          </Button>
        </div>
      )}
      {action && expanded && (
        <Form onSubmit={submit} className="space-y-2">
          <p className="leading-relaxed">{withdraw
            ? `Câu #${match.questionId} sẽ bị loại khỏi nguồn tạo đề mới. Tác giả có thể xem lý do. Các đề đã tạo và điểm trò chơi được giữ nguyên.`
            : `Gửi lý do cho người phụ trách câu #${match.questionId}. Thao tác này không thu hồi câu hoặc thay đổi điểm trò chơi.`}</p>
          <label htmlFor={field} className="block font-semibold">{withdraw ? 'Lý do thu hồi' : 'Lý do đề nghị xem xét'}</label>
          <ValidatedField>
            <textarea id={field} autoFocus required maxLength={500} rows={3} value={reason}
              disabled={mutation.isPending} placeholder="Giải thích điểm chưa đúng trong đáp án đã lưu…"
              onChange={e => setReason(e.target.value)}
              className="block w-full rounded-xl border border-input bg-background p-3 focus-visible:ring-2 focus-visible:ring-ring" />
          </ValidatedField>
          {mutation.isError && <ActionError message={getActionErrorMessage(mutation.error, 'Chưa lưu được yêu cầu. Hãy thử lại.')} />}
          <div className="flex flex-wrap items-center gap-2">
            <Button type="submit" variant={withdraw ? 'destructive' : 'default'} className="min-h-11"
              disabled={disabled || mutation.isPending || !reason.trim()}>
              {mutation.isPending ? 'Đang lưu…' : withdraw ? 'Xác nhận thu hồi' : 'Gửi yêu cầu'}
            </Button>
            <Button type="button" variant="outline" className="min-h-11" disabled={mutation.isPending}
              onClick={() => { mutation.reset(); setExpanded(false); }}>Hủy</Button>
            <span className="ms-auto text-xs tabular-nums text-muted-foreground">{reason.length}/500</span>
          </div>
        </Form>
      )}
    </div>
  );
}

import { Dialog } from '@base-ui/react/dialog';
import { X } from 'lucide-react';
import { Button } from '@/components/ui/button';
import { ErrorState } from '@/components/ui/error-state';
import { Skeleton } from '@/components/ui/skeleton';
import { useNotificationDetail } from '../hooks/useNotification';

export function NotificationDetailDialog({ id, onClose }: { id: string; onClose: () => void }) {
  const { data, isLoading, isError, refetch } = useNotificationDetail(id);
  const questions = data?.metadata?.confirmedQuestions ?? [];

  return (
    <Dialog.Root open onOpenChange={open => { if (!open) onClose(); }}>
      <Dialog.Portal>
        <Dialog.Backdrop className="fixed inset-0 z-70 bg-black/55" />
        <Dialog.Popup className="fixed top-1/2 left-1/2 z-71 flex max-h-[calc(100dvh-2rem)] w-[calc(100%-2rem)] max-w-lg -translate-x-1/2 -translate-y-1/2 flex-col overflow-hidden rounded-2xl border border-border bg-card text-foreground shadow-xl">
          <header className="flex items-start justify-between gap-3 border-b border-border p-5">
            <div>
              <Dialog.Title className="text-lg font-semibold">{data?.title || 'Chi tiết thông báo'}</Dialog.Title>
              {data && <time className="text-sm text-muted-foreground" dateTime={data.createdAt}>
                {new Date(data.createdAt).toLocaleString('vi-VN')}
              </time>}
            </div>
            <Dialog.Close render={<Button variant="ghost" size="icon" className="size-11 shrink-0" />} aria-label="Đóng chi tiết">
              <X aria-hidden="true" />
            </Dialog.Close>
          </header>
          <div className="space-y-4 overflow-y-auto p-5 text-sm leading-relaxed wrap-anywhere">
            {isLoading ? (
              <Skeleton className="h-24" aria-label="Đang tải chi tiết" />
            ) : isError || !data ? (
              <ErrorState title="Không thể mở thông báo này" onRetry={() => void refetch()} />
            ) : (
              <>
                {data.body && <Dialog.Description className="whitespace-pre-wrap">{data.body}</Dialog.Description>}
                {data.type === 'GAME5_SEMESTER_RECAP' && (questions.length ? (
                  <ol className="divide-y divide-border" aria-label="Câu hỏi được xác nhận">
                    {questions.map((question, index) => (
                      <li className="py-3" key={`${question.questionId}-${index}`}>
                        <div className="flex items-baseline justify-between gap-2 font-semibold">
                          <span>{index + 1}. {question.subjectName || 'Chung'}</span>
                          <span className="shrink-0 text-academic">+{question.points.toLocaleString('vi-VN')} điểm</span>
                        </div>
                        <p className="mt-1 text-muted-foreground">{question.questionSnippet || `Câu hỏi #${question.questionId}`}</p>
                      </li>
                    ))}
                  </ol>
                ) : <p className="text-muted-foreground">Chưa có chi tiết từng câu hỏi.</p>)}
              </>
            )}
          </div>
        </Dialog.Popup>
      </Dialog.Portal>
    </Dialog.Root>
  );
}

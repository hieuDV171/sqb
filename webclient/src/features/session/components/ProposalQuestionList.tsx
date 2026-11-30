import { Check, ListChecks, Plus } from 'lucide-react';
import { useLayoutEffect, useRef } from 'react';
import { Button } from '@/components/ui/button';
import { ActionError } from '@/components/ui/action-error';
import { cn } from '@/lib/utils';

interface ProposalQuestionListProps {
  questions: { content: string }[];
  ready: boolean[];
  activeIndex: number;
  uploadingQuestionNumber?: number;
  failedUploadQuestionNumber?: number;
  onSelect: (index: number) => void;
  onAdd: () => void;
}

export function ProposalQuestionList({ questions, ready, activeIndex, uploadingQuestionNumber, failedUploadQuestionNumber, onSelect, onAdd }: ProposalQuestionListProps) {
  const readyCount = ready.filter(Boolean).length;
  const listRef = useRef<HTMLOListElement>(null);

  useLayoutEffect(() => {
    const list = listRef.current;
    const activeButton = list?.querySelector('[aria-current="step"]');
    if (!list || !activeButton) return;

    const item = activeButton.getBoundingClientRect();
    const viewport = list.getBoundingClientRect();
    list.scrollTop += Math.min(item.top - viewport.top, 0) + Math.max(item.bottom - viewport.bottom, 0);
  }, [activeIndex, questions.length]);

  return (
    <aside aria-labelledby="proposal-question-list" className="min-w-0 space-y-3 rounded-2xl border border-border bg-card p-4 xl:sticky-study-progress xl:col-start-2 xl:row-start-1">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div className="min-w-0 space-y-0.5">
          <h3 id="proposal-question-list" className="flex items-center gap-2 text-sm font-semibold">
            <ListChecks aria-hidden="true" className="size-4 text-academic" />
            Danh sách câu hỏi
          </h3>
          <p className="text-sm text-muted-foreground">{readyCount}/{questions.length} câu đủ thông tin</p>
        </div>
        <Button variant="outline" className="min-h-11 xl:w-full" onClick={onAdd}>
          <Plus aria-hidden="true" />
          Thêm câu hỏi
        </Button>
      </div>

      <nav aria-label="Chọn câu hỏi để soạn">
        <ol ref={listRef} className="flex max-h-37 flex-wrap gap-2 overflow-y-auto p-0.5 xl:grid xl:max-h-[min(48dvh,28rem)] xl:grid-cols-1">
          {questions.map(({ content }, index) => {
            const active = index === activeIndex;
            const isReady = ready[index];
            return (
              <li key={index} className="min-w-0">
                <button
                  type="button"
                  aria-label={`Câu ${index + 1}, ${isReady ? 'đủ thông tin' : 'chưa đủ thông tin'}`}
                  aria-current={active ? 'step' : undefined}
                  onClick={() => onSelect(index)}
                  className={cn(
                    'flex min-h-11 min-w-11 cursor-pointer items-center justify-center gap-1.5 rounded-xl border px-2 text-sm font-semibold tabular-nums transition-colors focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-ring xl:w-full xl:justify-start xl:gap-2 xl:p-2',
                    active ? 'border-primary/40 bg-primary/10 text-primary' : 'border-border bg-background hover:bg-muted',
                  )}
                >
                  <span className="xl:flex xl:size-7 xl:shrink-0 xl:items-center xl:justify-center xl:rounded-lg xl:bg-surface-subtle">{index + 1}</span>
                  <span className="hidden min-w-0 flex-1 truncate text-left text-xs xl:block" title={content.trim() || undefined}>
                    {content.trim() || 'Chưa nhập đề bài'}
                  </span>
                  {isReady && <Check aria-hidden="true" className="size-3.5 shrink-0 text-success" />}
                </button>
              </li>
            );
          })}
        </ol>
      </nav>
      {uploadingQuestionNumber !== undefined && uploadingQuestionNumber !== activeIndex + 1 && (
        <p role="status" className="text-xs text-muted-foreground">Đang tải ảnh cho câu {uploadingQuestionNumber}…</p>
      )}
      {failedUploadQuestionNumber !== undefined && (
        <div>
          <ActionError message={`Ảnh của câu ${failedUploadQuestionNumber} chưa tải được.`} />
          <Button variant="link" className="min-h-11 px-0" onClick={() => onSelect(failedUploadQuestionNumber - 1)}>
            Mở câu {failedUploadQuestionNumber}
          </Button>
        </div>
      )}
    </aside>
  );
}

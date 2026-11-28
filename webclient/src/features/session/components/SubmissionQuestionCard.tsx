import { Bot, Check, Lightbulb, User } from 'lucide-react';
import { questionDifficultyLabels } from '@/lib/questionDifficulty';
import { cn } from '@/lib/utils';
import type { MySubmissionQuestionDto } from '../types/session.types';
import { QuestionReviewResult } from './QuestionReviewResult';

interface SubmissionQuestionCardProps {
  question: MySubmissionQuestionDto;
  number: number;
  onZoom: (imageUrl: string) => void;
  compact?: boolean;
}

export function SubmissionQuestionCard({ question, number, onZoom, compact = false }: SubmissionQuestionCardProps) {
  const generated = question.source === 'LLM';
  const SourceIcon = generated ? Bot : User;

  return (
    <div className={cn('rounded-2xl border border-border shadow-xs', compact
      ? 'bg-white dark:bg-slate-900 p-4 sm:p-5 space-y-3'
      : 'bg-card p-5 sm:p-6 space-y-4')}>
      <div className={cn('flex items-center justify-between gap-2 flex-wrap', !compact && 'border-b border-border pb-3')}>
        <span className={cn('text-xs font-bold bg-indigo-100/70 dark:bg-indigo-950/60 text-indigo-700 dark:text-indigo-300',
          compact ? 'px-2.5 py-0.5 rounded-lg' : 'px-3 py-1 rounded-xl')}>
          {compact ? `Câu ${number}` : `Câu hỏi #${number}`}
        </span>

        <div className="flex flex-wrap items-center gap-2 text-xs">
          <span className={cn('flex items-center gap-1 font-medium',
            compact ? 'px-2 py-0.5 rounded-md' : 'px-2.5 py-1 rounded-lg',
            generated ? 'bg-purple-50 dark:bg-purple-950/40 text-purple-600 dark:text-purple-300'
              : 'bg-slate-100 dark:bg-slate-800 text-foreground')}>
            <SourceIcon aria-hidden="true" className={compact ? 'size-3' : 'size-3.5'} />
            <span>{generated ? 'AI Generated' : 'Tự soạn thảo'}</span>
          </span>
          {question.confidenceScore != null && (
            <span className={cn('text-slate-400 font-mono', compact ? 'text-[11px]' : 'text-xs')}>
              {compact ? 'Độ tự tin' : 'Độ tin cậy'}: {question.confidenceScore.toFixed(1)}/4.0
            </span>
          )}
          <span className="text-xs text-muted-foreground">
            {!compact && question.topicName && <>{question.topicName} · </>}
            Độ khó · {questionDifficultyLabels[question.difficulty ?? 'UNCLASSIFIED']}
          </span>
        </div>
      </div>

      <p className="text-sm font-medium text-foreground leading-relaxed whitespace-pre-wrap">{question.content}</p>
      <QuestionReviewResult
        status={question.status}
        rejectionCode={question.rejectionCode}
        rejectionReason={question.rejectionReason}
      />

      {Boolean(question.imageUrls?.length) && (
        <div className="flex flex-wrap gap-2 pt-1">
          {question.imageUrls?.map((imageUrl, index) => (
            <button
              key={index}
              type="button"
              onClick={() => onZoom(imageUrl)}
              className="cursor-zoom-in rounded-xl transition-opacity hover:opacity-90"
            >
              <img
                src={imageUrl}
                alt={`Minh họa câu hỏi ${number}`}
                className="size-24 rounded-xl border border-slate-200 object-cover dark:border-slate-700"
              />
            </button>
          ))}
        </div>
      )}

      <div className="space-y-2 pt-2">
        {question.options?.map(({ key, isCorrect, text, mediaUrl }) => (
          <div key={key} className={cn('p-3 border text-xs sm:text-sm flex items-start gap-3 transition-colors',
            compact ? 'rounded-xl' : 'rounded-2xl',
            isCorrect ? 'bg-emerald-50/70 dark:bg-emerald-950/30 border-emerald-300 dark:border-emerald-800/80 text-emerald-900 dark:text-emerald-200 font-medium'
              : 'bg-slate-50/70 dark:bg-slate-800/30 border-slate-200 dark:border-slate-700/60 text-foreground')}>
            <span className={cn('flex items-center justify-center font-bold text-xs shrink-0',
              compact ? 'size-6 rounded-lg' : 'size-7 rounded-xl',
              isCorrect ? 'bg-emerald-600 text-white shadow-xs' : 'bg-slate-200 dark:bg-slate-700 text-foreground')}>
              {key}
            </span>
            <div className="flex-1 space-y-1.5 min-w-0">
              <p className="leading-snug">{text}</p>
              {mediaUrl && (
                <button type="button" onClick={() => onZoom(mediaUrl)} className="mt-1 block cursor-zoom-in rounded-lg">
                  <img src={mediaUrl} alt={`Đáp án ${key}`} className="size-16 rounded-lg border border-slate-200 object-cover dark:border-slate-700" />
                </button>
              )}
            </div>
            {isCorrect && (
              <span className={cn('flex items-center gap-1 font-bold text-emerald-600 dark:text-emerald-400 shrink-0',
                compact ? 'text-[11px]' : 'text-xs')}>
                <Check aria-hidden="true" className={compact ? 'size-3.5' : 'size-4'} />
                <span>Đáp án đúng</span>
              </span>
            )}
          </div>
        ))}
      </div>

      {question.explanation && (
        <div className={cn('dark:bg-amber-950/20 border border-amber-200/60 dark:border-amber-900/40 text-xs text-amber-900 dark:text-amber-200 flex items-start gap-2.5',
          compact ? 'p-3 rounded-xl bg-amber-50/50' : 'p-3.5 rounded-2xl bg-amber-50/60')}>
          <Lightbulb aria-hidden="true" className="size-4 text-amber-600 shrink-0 mt-0.5" />
          <div>
            <span className="font-bold">Giải thích: </span>
            <span className="leading-relaxed">{question.explanation}</span>
          </div>
        </div>
      )}
    </div>
  );
}

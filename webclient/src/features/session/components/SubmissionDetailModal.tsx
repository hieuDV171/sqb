import React, { useState } from 'react';
import { Dialog } from '@base-ui/react/dialog';
import {
  X,
  Edit3,
  Trash2,
  BookOpen,
  Calendar,
  MessageSquare,
  Heart,
} from 'lucide-react';
import type {
  MySubmissionDetailResponse,
  SessionStatus,
} from '../types/session.types';
import { SubmissionReviewNotice } from './SubmissionReviewNotice';
import { SubmissionCodeButton } from './SubmissionCodeButton';
import { SubmissionQuestionCard } from './SubmissionQuestionCard';
import { SubmissionStatusBadge } from './SubmissionStatusBadge';
import { ErrorState } from '@/components/ui/error-state';
import { Button } from '@/components/ui/button';

interface SubmissionDetailModalProps {
  detail?: MySubmissionDetailResponse | null;
  isLoading: boolean;
  errorMessage?: string;
  onRetry?: () => void;
  isOpen: boolean;
  onClose: () => void;
  onEdit?: (detail: MySubmissionDetailResponse) => void;
  onDelete?: (sessionId: number, sessionCode: string) => void;
}

export const SubmissionDetailModal: React.FC<SubmissionDetailModalProps> = ({
  detail,
  isLoading,
  errorMessage,
  onRetry,
  isOpen,
  onClose,
  onEdit,
  onDelete,
}) => {
  const [zoomedImage, setZoomedImage] = useState<string | null>(null);

  if (!isOpen) return null;

  const effectiveStatus: SessionStatus = detail?.status ?? 'PENDING';

  const isEditable = effectiveStatus === 'PENDING';

  return (
    <Dialog.Root open={isOpen} onOpenChange={(open) => { if (!open) onClose(); }}>
      <Dialog.Portal>
        <Dialog.Backdrop className="fixed inset-0 z-50 bg-black/60" />
        <Dialog.Popup className="fixed inset-x-3 top-1/2 z-50 mx-auto flex max-h-[calc(100dvh-2rem)] max-w-4xl -translate-y-1/2 flex-col overflow-hidden rounded-2xl border border-border bg-card shadow-xl">
        {/* Modal Header */}
        <div className="p-5 sm:p-6 border-b border-border flex items-start justify-between gap-4">
          <div className="space-y-1.5 flex-1 min-w-0">
            <div className="flex items-center gap-2 flex-wrap">
              <span className="px-2.5 py-1 rounded-xl text-xs font-bold bg-indigo-50 dark:bg-indigo-950/60 text-indigo-700 dark:text-indigo-300 border border-indigo-200/60 dark:border-indigo-800/60">
                {detail?.subjectCode || 'MÔN HỌC'}
              </span>

              {detail?.sessionCode && <SubmissionCodeButton key={detail.sessionCode} sessionCode={detail.sessionCode} />}

              <SubmissionStatusBadge status={effectiveStatus} compact />
            </div>

            <Dialog.Title className="wrap-break-word text-lg font-bold text-foreground sm:text-xl">
              {detail?.title || 'Chi tiết phiên nộp câu hỏi'}
            </Dialog.Title>

            <p className="text-xs text-muted-foreground">
              Môn học: <strong className="text-foreground">{detail?.subjectName}</strong>
            </p>
            {(detail?.classCode || detail?.semesterName) && (
              <p className="text-xs text-muted-foreground">
                Lớp học phần: <strong>{detail?.classCode || '—'}</strong>
                {detail?.semesterName && <> · Học kỳ <strong>{detail.semesterName}</strong></>}
              </p>
            )}
          </div>

          <Dialog.Close render={<Button variant="ghost" size="icon" className="size-11" aria-label="Đóng chi tiết phiên" />}>
            <X aria-hidden="true" />
          </Dialog.Close>
        </div>

        {/* Modal Body */}
        <div className="flex-1 overflow-y-auto p-5 sm:p-6 space-y-6 scrollbar-thin">
          {isLoading ? (
            <div className="flex flex-col items-center justify-center py-16 space-y-3">
              <div className="w-8 h-8 border-3 border-indigo-600 border-t-transparent rounded-full animate-spin" />
              <p className="text-xs text-slate-500">Đang tải thông tin chi tiết phiên...</p>
            </div>
          ) : !detail ? (
            <ErrorState title="Không thể tải chi tiết phiên" message={errorMessage} onRetry={onRetry} />
          ) : (
            <>
              {/* Description / Content */}
              {detail.content && (
                <div className="bg-surface-subtle p-4 rounded-2xl border border-border text-xs sm:text-sm text-foreground leading-relaxed">
                  <span className="font-semibold block text-foreground mb-1">
                    Mô tả / Ghi chú đề xuất:
                  </span>
                  {detail.content}
                </div>
              )}

              <SubmissionReviewNotice status={effectiveStatus} reviewedByLecturer={detail.reviewedByLecturer} reviewedAt={detail.reviewedAt} />

              {/* Questions List */}
              <div className="space-y-4">
                <div className="flex items-center justify-between">
                  <h4 className="text-sm font-bold text-foreground flex items-center gap-2">
                    <BookOpen className="w-4 h-4 text-indigo-600" />
                    <span>Danh sách câu hỏi ({detail.questions?.length || 0})</span>
                  </h4>
                </div>

                <div className="space-y-4">
                  {detail.questions?.map((question, index) => (
                    <SubmissionQuestionCard
                      key={question.questionId || index}
                      question={question}
                      number={index + 1}
                      onZoom={setZoomedImage}
                      compact
                    />
                  ))}
                </div>
              </div>
            </>
          )}
        </div>

        {/* Modal Footer */}
        <div className="p-4 sm:p-5 border-t border-border bg-slate-50 dark:bg-slate-900/60 flex items-center justify-between gap-3">
          <div className="flex items-center gap-4 text-xs text-slate-500">
            <span className="flex items-center gap-1">
              <Calendar className="w-3.5 h-3.5" />
              <span>
                {detail?.createdAt
                  ? new Date(detail.createdAt).toLocaleDateString('vi-VN')
                  : ''}
              </span>
            </span>
            <span className="flex items-center gap-1">
              <Heart className="w-3.5 h-3.5" />
              <span>{detail?.reactCount || 0}</span>
            </span>
            <span className="flex items-center gap-1">
              <MessageSquare className="w-3.5 h-3.5" />
              <span>{detail?.commentCount || 0}</span>
            </span>
          </div>

          <div className="flex items-center gap-2">
            {isEditable && onEdit && detail && (
              <button
                type="button"
                onClick={() => {
                  onEdit(detail);
                }}
                className="flex items-center gap-1.5 px-4 py-2 rounded-xl bg-indigo-50 dark:bg-indigo-950/60 text-indigo-700 dark:text-indigo-300 hover:bg-indigo-100 font-semibold text-xs sm:text-sm transition-colors cursor-pointer"
              >
                <Edit3 className="w-4 h-4" />
                <span>Chỉnh sửa</span>
              </button>
            )}

            {isEditable && onDelete && detail && (
              <button
                type="button"
                onClick={() => {
                  onDelete(detail.sessionId, detail.sessionCode);
                }}
                className="flex items-center gap-1.5 px-4 py-2 rounded-xl bg-rose-50 dark:bg-rose-950/60 text-rose-600 dark:text-rose-400 hover:bg-rose-100 font-semibold text-xs sm:text-sm transition-colors cursor-pointer"
              >
                <Trash2 className="w-4 h-4" />
                <span>Xóa phiên</span>
              </button>
            )}

            <button
              type="button"
              onClick={onClose}
              className="px-4 py-2 rounded-xl bg-slate-200 dark:bg-slate-800 text-foreground hover:bg-slate-300 dark:hover:bg-slate-700 font-medium text-xs sm:text-sm transition-colors cursor-pointer"
            >
              Đóng
            </button>
          </div>
        </div>
          <Dialog.Root open={Boolean(zoomedImage)} onOpenChange={(open) => { if (!open) setZoomedImage(null); }}>
            <Dialog.Portal>
              <Dialog.Backdrop className="fixed inset-0 z-60 bg-black/70" />
              <Dialog.Popup className="fixed inset-x-4 top-1/2 z-60 mx-auto max-w-4xl -translate-y-1/2 rounded-2xl border border-border bg-card p-4">
                <div className="mb-3 flex items-center justify-between gap-2">
                  <Dialog.Title className="font-semibold">Hình minh họa</Dialog.Title>
                  <Dialog.Close render={<Button variant="ghost" size="icon" className="size-11" aria-label="Đóng hình" />}><X aria-hidden="true" /></Dialog.Close>
                </div>
                {zoomedImage && <img src={zoomedImage} alt="Hình minh họa trong phiên" className="mx-auto max-h-[72dvh] max-w-full object-contain" />}
              </Dialog.Popup>
            </Dialog.Portal>
          </Dialog.Root>
        </Dialog.Popup>
      </Dialog.Portal>
    </Dialog.Root>
  );
};

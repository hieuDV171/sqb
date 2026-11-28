import { useState } from 'react';
import {
  ArrowLeft,
  Edit3,
  Trash2,
  BookOpen,
  Calendar,
  MessageSquare,
  Heart,
  AlertCircle,
  RefreshCw,
  PlayCircle,
} from 'lucide-react';
import { Button } from '@/components/ui/button';
import { useSubmissionDetail } from '../hooks/useSubmissionDetail';
import { useSessionMutations } from '../hooks/useSessionMutations';
import type { SessionStatus } from '../types/session.types';
import { EditSubmissionModal } from './EditSubmissionModal';
import { DeleteSubmissionDialog } from './DeleteSubmissionDialog';
import { SubmissionReviewNotice } from './SubmissionReviewNotice';
import { SubmissionCodeButton } from './SubmissionCodeButton';
import { SubmissionQuestionCard } from './SubmissionQuestionCard';
import { SubmissionStatusBadge } from './SubmissionStatusBadge';

interface SubmissionDetailProps {
  sessionId: number | null;
  onBack: () => void;
  onPractice: (sessionId: number) => void;
  onDeleted: () => void;
}

export function SubmissionDetail({ sessionId, onBack, onPractice, onDeleted }: SubmissionDetailProps) {
  const [zoomedImage, setZoomedImage] = useState<string | null>(null);
  const [isEditModalOpen, setIsEditModalOpen] = useState(false);
  const [isDeleteDialogOpen, setIsDeleteDialogOpen] = useState(false);

  const {
    data: detail,
    isLoading,
    isError,
    error,
    refetch,
  } = useSubmissionDetail(sessionId);

  const { updateMutation, deleteMutation } = useSessionMutations();

  const effectiveStatus: SessionStatus = detail?.status ?? 'PENDING';

  const isEditable = effectiveStatus === 'PENDING';

  if (isLoading) {
    return (
      <div className="max-w-4xl mx-auto px-4 py-16 flex flex-col items-center justify-center space-y-3">
        <div className="w-9 h-9 border-3 border-indigo-600 border-t-transparent rounded-full animate-spin" />
        <p className="text-xs text-slate-500">Đang tải chi tiết phiên đề xuất...</p>
      </div>
    );
  }

  if (isError || !detail) {
    return (
      <div className="max-w-xl mx-auto px-4 py-16 text-center space-y-4">
        <div className="w-14 h-14 rounded-2xl bg-rose-100 dark:bg-rose-950/40 text-rose-600 dark:text-rose-400 flex items-center justify-center mx-auto">
          <AlertCircle className="w-7 h-7" />
        </div>
        <h3 className="text-lg font-bold text-foreground">
          Không tìm thấy thông tin phiên
        </h3>
        <p className="text-xs text-muted-foreground">
          {error?.message || 'Phiên đề xuất này không tồn tại hoặc bạn không có quyền truy cập.'}
        </p>
        <div className="flex justify-center gap-3 pt-2">
          <Button variant="outline" className="min-h-11" onClick={onBack}>
            <ArrowLeft aria-hidden="true" /> Quay lại
          </Button>
          <button
            type="button"
            onClick={() => refetch()}
            className="flex items-center gap-1.5 px-4 py-2 rounded-xl bg-primary text-primary-foreground text-xs font-semibold shadow-xs"
          >
            <RefreshCw className="w-3.5 h-3.5" />
            <span>Thử lại</span>
          </button>
        </div>
      </div>
    );
  }

  return (
    <div className="mx-auto max-w-4xl space-y-6">
      {/* Top Navigation */}
      <div className="flex items-center justify-between">
        <Button variant="outline" className="min-h-11" onClick={onBack}>
          <ArrowLeft aria-hidden="true" /> Quay lại
        </Button>

        <div className="flex items-center gap-2">
          {isEditable && (
            <>
              <button
                type="button"
                onClick={() => setIsEditModalOpen(true)}
                className="flex items-center gap-1.5 px-3.5 py-1.5 rounded-xl bg-indigo-50 dark:bg-indigo-950/60 text-indigo-700 dark:text-indigo-300 font-semibold text-xs sm:text-sm hover:bg-indigo-100 transition-colors cursor-pointer"
              >
                <Edit3 className="w-4 h-4" />
                <span>Chỉnh sửa</span>
              </button>

              <button
                type="button"
                onClick={() => setIsDeleteDialogOpen(true)}
                className="flex items-center gap-1.5 px-3.5 py-1.5 rounded-xl bg-rose-50 dark:bg-rose-950/60 text-rose-600 dark:text-rose-400 font-semibold text-xs sm:text-sm hover:bg-rose-100 transition-colors cursor-pointer"
              >
                <Trash2 className="w-4 h-4" />
                <span>Xóa</span>
              </button>
            </>
          )}
        </div>
      </div>

      {/* Main Header Card */}
      <div className="rounded-2xl border border-border bg-card p-5 sm:p-7 shadow-xs backdrop-blur-md space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex items-center gap-2 flex-wrap">
            <span className="px-2.5 py-1 rounded-xl text-xs font-bold bg-indigo-50 dark:bg-indigo-950/60 text-indigo-700 dark:text-indigo-300 border border-indigo-200/60 dark:border-indigo-800/60">
              {detail.subjectCode}
            </span>

            {detail.sessionCode && <SubmissionCodeButton key={detail.sessionCode} sessionCode={detail.sessionCode} />}
          </div>

          <SubmissionStatusBadge status={effectiveStatus} />
        </div>

        <div>
          <h2 className="text-xl sm:text-2xl font-black text-foreground tracking-tight">
            {detail.title}
          </h2>
          <p className="text-xs text-muted-foreground mt-1">
            Môn học: <strong className="text-foreground">{detail.subjectName}</strong>
          </p>
          {(detail.classCode || detail.semesterName) && (
            <p className="text-xs text-muted-foreground mt-1">
              Lớp học phần: <strong>{detail.classCode || '—'}</strong>
              {detail.semesterName && <> · Học kỳ <strong>{detail.semesterName}</strong></>}
            </p>
          )}
        </div>

        {detail.content && (
          <div className="p-4 bg-surface-subtle rounded-2xl border border-border text-xs sm:text-sm text-foreground leading-relaxed">
            <span className="font-semibold block text-foreground mb-1">
              Ghi chú đề xuất:
            </span>
            {detail.content}
          </div>
        )}

        <SubmissionReviewNotice status={effectiveStatus} reviewedByLecturer={detail.reviewedByLecturer} reviewedAt={detail.reviewedAt} />

        {/* Practice Launch CTA */}
        {effectiveStatus === 'RESOLVED' && (
          <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 p-4 rounded-2xl bg-indigo-50/70 dark:bg-indigo-950/40 border border-indigo-200/80 dark:border-indigo-800/60">
            <div>
              <span className="font-bold text-indigo-950 dark:text-indigo-200 text-xs sm:text-sm block">
                Phiên câu hỏi đã sẵn sàng để luyện tập!
              </span>
              <span className="text-[11px] text-muted-foreground">
                Làm bài trắc nghiệm, kiểm tra đúng/sai và đối chiếu giải thích chi tiết
              </span>
            </div>
            <button
              type="button"
              onClick={() => onPractice(detail.sessionId)}
              className="flex items-center justify-center gap-2 px-4 py-2.5 rounded-xl bg-primary text-primary-foreground hover:bg-primary/85 font-bold text-xs sm:text-sm shadow-md shadow-indigo-600/20 transition-all active:scale-95 cursor-pointer shrink-0"
            >
              <PlayCircle className="w-4 h-4" />
              <span>Bắt đầu luyện tập</span>
            </button>
          </div>
        )}

        <div className="pt-3 border-t border-border/80 flex items-center justify-between text-xs text-slate-500">
          <div className="flex items-center gap-4">
            <span className="flex items-center gap-1">
              <Calendar className="w-3.5 h-3.5" />
              <span>{new Date(detail.createdAt).toLocaleDateString('vi-VN')}</span>
            </span>
            <span className="flex items-center gap-1">
              <Heart className="w-3.5 h-3.5" />
              <span>{detail.reactCount || 0}</span>
            </span>
            <span className="flex items-center gap-1">
              <MessageSquare className="w-3.5 h-3.5" />
              <span>{detail.commentCount || 0}</span>
            </span>
          </div>

          <span className="font-semibold text-academic">
            {detail.questions?.length || 0} câu hỏi
          </span>
        </div>
      </div>

      {/* Questions List */}
      <div className="space-y-4">
        <h3 className="text-base font-bold text-foreground flex items-center gap-2">
          <BookOpen className="w-5 h-5 text-indigo-600" />
          <span>Danh sách câu hỏi trắc nghiệm ({detail.questions?.length || 0})</span>
        </h3>

        <div className="space-y-4">
          {detail.questions?.map((question, index) => (
            <SubmissionQuestionCard
              key={question.questionId || index}
              question={question}
              number={index + 1}
              onZoom={setZoomedImage}
            />
          ))}
        </div>
      </div>

      {/* Edit Modal */}
      <EditSubmissionModal
        detail={detail}
        isOpen={isEditModalOpen}
        onClose={() => setIsEditModalOpen(false)}
        onSave={async (sessionId, data) => {
          await updateMutation.mutateAsync({ sessionId, data });
          setIsEditModalOpen(false);
        }}
        isSaving={updateMutation.isPending}
      />

      {/* Delete Dialog */}
      <DeleteSubmissionDialog
        isOpen={isDeleteDialogOpen}
        sessionId={sessionId}
        sessionCode={detail.sessionCode}
        onClose={() => setIsDeleteDialogOpen(false)}
        onConfirm={async (sessionId) => {
          await deleteMutation.mutateAsync(sessionId);
          setIsDeleteDialogOpen(false);
          onDeleted();
        }}
        isDeleting={deleteMutation.isPending}
      />

      {/* Lightbox zoomed image */}
      {zoomedImage && (
        <div
          onClick={() => setZoomedImage(null)}
          className="fixed inset-0 z-60 bg-black/80 flex items-center justify-center p-4 cursor-zoom-out animate-in fade-in"
        >
          <img
            src={zoomedImage}
            alt="Zoomed"
            className="max-w-full max-h-full object-contain rounded-2xl shadow-2xl"
          />
        </div>
      )}
    </div>
  );
}

import { useEffect, useState, useMemo } from 'react';
import { Button } from '@/components/ui/button';
import { useEnrolledSubjects } from '../hooks/useEnrolledSubjects';
import { useMySubmissions } from '../hooks/useMySubmissions';
import { useSubmissionDetail } from '../hooks/useSubmissionDetail';
import { useSessionMutations } from '../hooks/useSessionMutations';
import { SubmissionFilterBar } from './SubmissionFilterBar';
import { SubmissionList } from './SubmissionList';
import { SubmissionDetailModal } from './SubmissionDetailModal';
import { EditSubmissionModal } from './EditSubmissionModal';
import { DeleteSubmissionDialog } from './DeleteSubmissionDialog';
import { ProposeSessionForm } from './ProposeSessionForm';
import type {
  SessionStatus,
  SubmissionSessionSummaryDto,
  MySubmissionDetailResponse,
  UpdateSubmissionSessionRequest,
} from '../types/session.types';

interface SessionContentProps {
  isProposing: boolean;
  onPropose: () => void;
  onSubmissions: () => void;
}

export function SessionContent({ isProposing, onPropose, onSubmissions }: SessionContentProps) {
  // Filter States
  const [selectedSubjectId, setSelectedSubjectId] = useState<number | undefined>(undefined);
  const [selectedStatus, setSelectedStatus] = useState<SessionStatus | undefined>(undefined);
  const [searchQuery, setSearchQuery] = useState('');
  const [keyword, setKeyword] = useState('');
  useEffect(() => {
    const timeout = setTimeout(() => setKeyword(searchQuery.trim()), 250);
    return () => clearTimeout(timeout);
  }, [searchQuery]);

  // Modals & Active Session States
  const [detailSessionId, setDetailSessionId] = useState<number | null>(null);
  const [editDetail, setEditDetail] = useState<MySubmissionDetailResponse | null>(null);
  const [deleteTarget, setDeleteTarget] = useState<{
    sessionId: number;
    sessionCode: string;
  } | null>(null);

  // Queries & Mutations
  const subjectQuery = useEnrolledSubjects(!isProposing);

  const {
    data: submissionsPages,
    isLoading: isLoadingSubmissions,
    isLoadingError: isErrorSubmissions,
    isFetchNextPageError,
    error: submissionsError,
    refetch: refetchSubmissions,
    hasNextPage,
    isFetching: isFetchingSubmissions,
    isFetchingNextPage,
    fetchNextPage,
  } = useMySubmissions({
    subjectId: selectedSubjectId,
    status: selectedStatus,
    keyword,
    enabled: !isProposing,
  });

  const {
    data: sessionDetailData,
    isLoading: isLoadingDetail,
    error: detailError,
    refetch: refetchDetail,
  } = useSubmissionDetail(detailSessionId);

  const { updateMutation, deleteMutation } = useSessionMutations();

  // Flatten infinite query contents
  const allSubmissions = useMemo(() => {
    if (!submissionsPages?.pages) return [];
    return submissionsPages.pages.flatMap((page) => page?.contents || []);
  }, [submissionsPages]);

  // Handlers
  const handleOpenDetail = (sessionId: number) => {
    setDetailSessionId(sessionId);
  };

  const handleCloseDetail = () => {
    setDetailSessionId(null);
  };

  const handleOpenEditFromCard = (sub: SubmissionSessionSummaryDto) => {
    setDetailSessionId(sub.sessionId);
    // Detail data will load into sessionDetailData; when loaded, user can edit
  };

  const handleOpenEditFromDetail = (detail: MySubmissionDetailResponse) => {
    setEditDetail(detail);
    setDetailSessionId(null);
  };

  const handleSaveEdit = async (sessionId: number, data: UpdateSubmissionSessionRequest) => {
    await updateMutation.mutateAsync({ sessionId, data });
    setEditDetail(null);
  };

  const handleDeletePrompt = (sessionId: number, sessionCode: string) => {
    setDeleteTarget({ sessionId, sessionCode });
    setDetailSessionId(null);
  };

  const handleConfirmDelete = async (sessionId: number) => {
    await deleteMutation.mutateAsync(sessionId);
    setDeleteTarget(null);
  };

  return (
    <>
      {!isProposing && (
        <div className="space-y-6">
          {/* Filter Bar */}
          <SubmissionFilterBar
            subjects={subjectQuery.data ?? []}
            selectedSubjectId={selectedSubjectId}
            onSelectSubject={setSelectedSubjectId}
            selectedStatus={selectedStatus}
            onSelectStatus={setSelectedStatus}
            searchQuery={searchQuery}
            onSearchChange={setSearchQuery}
          />
          {subjectQuery.isError && (
            <div role="status" className="flex flex-wrap items-center gap-2 text-sm text-muted-foreground">
              Không tải được danh sách môn học.
              <Button variant="outline" onClick={() => void subjectQuery.refetch()} className="min-h-11">Thử lại</Button>
            </div>
          )}

          {/* Submissions List */}
          <SubmissionList
            submissions={allSubmissions}
            isLoading={isLoadingSubmissions}
            isError={isErrorSubmissions}
            errorMessage={submissionsError?.message}
            onRetry={() => void refetchSubmissions()}
            hasNextPage={Boolean(hasNextPage)}
            isFetching={isFetchingSubmissions}
            pageCount={submissionsPages?.pages.length ?? 0}
            isFetchingNextPage={isFetchingNextPage}
            isFetchNextPageError={isFetchNextPageError}
            selectedSubjectId={selectedSubjectId}
            onFetchNextPage={fetchNextPage}
            currentStatusFilter={selectedStatus}
            searchQuery={keyword}
            onViewDetail={handleOpenDetail}
            onEdit={handleOpenEditFromCard}
            onDelete={handleDeletePrompt}
            onProposeNew={onPropose}
          />
        </div>
      )}

      {/* Tab 2: Propose Session Form Tab */}
      {isProposing && (
        <ProposeSessionForm
          onSuccessNavigate={onSubmissions}
          onViewMySubmissions={onSubmissions}
        />
      )}

      {/* Submission Detail Modal */}
      <SubmissionDetailModal
        detail={sessionDetailData}
        isLoading={isLoadingDetail}
        errorMessage={detailError?.message}
        onRetry={() => void refetchDetail()}
        isOpen={detailSessionId !== null}
        onClose={handleCloseDetail}
        onEdit={handleOpenEditFromDetail}
        onDelete={handleDeletePrompt}
      />

      {/* Edit Submission Modal */}
      <EditSubmissionModal
        detail={editDetail}
        isOpen={editDetail !== null}
        onClose={() => setEditDetail(null)}
        onSave={handleSaveEdit}
        isSaving={updateMutation.isPending}
      />

      {/* Delete Submission Dialog */}
      <DeleteSubmissionDialog
        isOpen={deleteTarget !== null}
        sessionId={deleteTarget?.sessionId ?? null}
        sessionCode={deleteTarget?.sessionCode}
        onClose={() => setDeleteTarget(null)}
        onConfirm={handleConfirmDelete}
        isDeleting={deleteMutation.isPending}
      />
    </>
  );
}

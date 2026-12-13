import { useLocation, useNavigate, useParams, useSearchParams } from 'react-router-dom';
import { PracticeWorkspace } from '@/features/practice/components/PracticeWorkspace';

export function PracticeWorkspacePage() {
  const { sessionId } = useParams<{ sessionId: string }>();
  const [searchParams, setSearchParams] = useSearchParams();
  const { state } = useLocation();
  const navigate = useNavigate();
  const questionId = Number(searchParams.get('questionId'));
  const catalogSearch = state?.practiceCatalogSearch;
  const fromCatalog = typeof catalogSearch === 'string';
  const returnTo = fromCatalog ? `/questions/practice${catalogSearch ? `?${catalogSearch}` : ''}` : '/questions';

  function setDiscussionOpen(open: boolean) {
    const params = new URLSearchParams(searchParams);
    if (open) params.set('discussion', 'session');
    else {
      params.delete('discussion');
      params.delete('commentId');
    }
    setSearchParams(params, { replace: true, state, preventScrollReset: true });
  }

  return (
    <PracticeWorkspace
      key={`${sessionId}:${questionId}`}
      numericSessionId={Number(sessionId)}
      initialQuestionId={questionId}
      openQuestionDiscussion={searchParams.get('discussion') === 'question'}
      closeQuestionDiscussion={() => setDiscussionOpen(false)}
      isSessionDiscussionOpen={searchParams.get('discussion') === 'session'}
      onSessionDiscussionChange={setDiscussionOpen}
      returnTo={returnTo}
      returnLabel={fromCatalog ? 'Kho luyện tập' : 'Ngân hàng câu hỏi'}
      onReturn={() => navigate(returnTo)}
    />
  );
}

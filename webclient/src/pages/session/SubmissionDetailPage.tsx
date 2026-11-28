import { useNavigate, useParams } from 'react-router-dom';
import { SubmissionDetail } from '@/features/session/components/SubmissionDetail';

export function SubmissionDetailPage() {
  const { sessionId } = useParams<{ sessionId: string }>();
  const navigate = useNavigate();

  const handleBack = () => {
    if (window.history.state?.idx > 0) {
      navigate(-1);
    } else {
      navigate('/questions', { replace: true });
    }
  };

  return (
    <SubmissionDetail
      sessionId={sessionId ? Number(sessionId) : null}
      onBack={handleBack}
      onPractice={(id) => navigate(`/sessions/${id}/practice`)}
      onDeleted={() => navigate('/sessions')}
    />
  );
}

export default SubmissionDetailPage;

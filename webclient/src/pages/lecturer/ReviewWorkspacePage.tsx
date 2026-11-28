import { Link, useLocation, useNavigate, useParams } from 'react-router-dom';
import { ArrowLeft } from 'lucide-react';
import { Button } from '@/components/ui/button';
import { ErrorState } from '@/components/ui/error-state';
import { ReviewWorkspace } from '@/features/lecturer/components/ReviewWorkspace';

const queuePath = '/lecturer/sessions';

export function ReviewWorkspacePage() {
  const sessionId = Number(useParams().sessionId);
  const { state } = useLocation();
  const navigate = useNavigate();
  const search = typeof state?.queueSearch === 'string' ? state.queueSearch : '';
  const queue = { pathname: queuePath, search: search ? `?${search}` : '' };

  if (!Number.isSafeInteger(sessionId) || sessionId < 1) {
    return (
      <div className="mx-auto max-w-5xl space-y-4">
        <Button variant="ghost" nativeButton={false} render={<Link to={queue} />}>
          <ArrowLeft aria-hidden="true" /> Phiên cần duyệt
        </Button>
        <ErrorState title="Đường dẫn phiên không hợp lệ" message="Mở lại phiên từ danh sách cần duyệt." />
      </div>
    );
  }
  return (
    <div data-study-workspace className="mx-auto max-w-6xl space-y-5 pb-10">
      <Button variant="ghost" className="min-h-11" nativeButton={false} render={<Link to={queue} />}>
        <ArrowLeft aria-hidden="true" /> Phiên cần duyệt
      </Button>
      <ReviewWorkspace key={sessionId} sessionId={sessionId}
        onCompleted={() => navigate(queue, { replace: true })} />
    </div>
  );
}

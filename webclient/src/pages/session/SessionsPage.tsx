import { useLocation, useNavigate, useSearchParams } from 'react-router-dom';
import { StudyHeader } from '@/components/layout/StudyHeader';
import { StudyNavigation } from '@/components/layout/StudyNavigation';
import { SessionContent } from '@/features/session/components/SessionContent';

export function SessionsPage() {
  const [searchParams] = useSearchParams();
  const { pathname } = useLocation();
  const navigate = useNavigate();
  const isProposing = pathname.replace(/\/$/, '') === '/sessions/propose' || searchParams.get('tab') === 'propose';

  return (
    <div className="mx-auto max-w-6xl space-y-6">
      <StudyHeader
        section="Học tập"
        title={isProposing ? 'Đề xuất câu hỏi' : 'Ngân hàng câu hỏi'}
        description={isProposing
          ? 'Chọn lớp học phần, soạn câu hỏi và gửi để giảng viên xét duyệt.'
          : 'Theo dõi các phiên bạn đã nộp, xem kết quả duyệt và luyện tập với bộ câu hỏi của mình.'}
      />

      <StudyNavigation current={isProposing ? '/sessions/propose' : '/questions'} />

      <SessionContent
        isProposing={isProposing}
        onPropose={() => navigate('/sessions/propose')}
        onSubmissions={() => navigate('/questions')}
      />
    </div>
  );
}

export default SessionsPage;

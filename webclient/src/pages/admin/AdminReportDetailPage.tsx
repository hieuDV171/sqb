import { Link, useLocation, useParams } from 'react-router-dom';
import { ArrowLeft, ShieldAlert } from 'lucide-react';
import { Button } from '@/components/ui/button';
import { ErrorState } from '@/components/ui/error-state';
import { AdminPageHeader } from '@/features/admin/components/AdminPageHeader';
import { AdminReportReview } from '@/features/report/components/AdminReportReview';

export function AdminReportDetailPage() {
  const id = Number(useParams().reportId);
  const { search } = useLocation();

  if (!Number.isSafeInteger(id) || id <= 0) {
    return <ErrorState title="Mã báo cáo không hợp lệ" message="Mở một đơn từ danh sách báo cáo vi phạm." />;
  }

  return (
    <div className="mx-auto max-w-6xl space-y-4 pb-8">
      <Button nativeButton={false} variant="ghost" className="min-h-11"
        render={<Link to={{ pathname: '/admin/reports', search }} />}>
        <ArrowLeft aria-hidden="true" /> Danh sách báo cáo
      </Button>
      <AdminPageHeader icon={ShieldAlert} title={`Báo cáo #${id}`} description="Xem căn cứ và lịch sử xử lý của đối tượng." />
      <AdminReportReview id={id} getReportLocation={(reportId) => ({ pathname: `/admin/reports/${reportId}`, search })} />
    </div>
  );
}

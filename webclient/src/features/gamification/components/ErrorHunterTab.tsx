import { BookOpen, Flag, ShieldAlert, ShieldCheck } from 'lucide-react';
import { Link } from 'react-router-dom';
import { Button } from '@/components/ui/button';
import { useAuthStore } from '@/features/auth/stores/useAuthStore';
import { ErrorReportSummary, MyErrorReports } from './ErrorReportSummary';

// Point.GAME5_REPORT_AWARD in the backend.
const reportReward = new Intl.NumberFormat('vi-VN').format(0.5);
const steps = [
  { icon: BookOpen, title: 'Luyện tập câu hỏi', text: 'Mở một bộ câu hỏi và chọn câu bạn muốn kiểm tra.' },
  { icon: Flag, title: 'Gửi báo lỗi', text: 'Trong mục phản hồi của câu hỏi, chọn Báo lỗi và mô tả rõ điểm sai.' },
  { icon: ShieldCheck, title: 'Chờ thẩm định', text: 'Giảng viên kiểm tra báo cáo. Kết quả thưởng được tổng kết vào cuối học kỳ.' },
];

export function ErrorHunterTab() {
  const role = useAuthStore((state) => state.user?.role);
  const canReview = role === 'LECTURER' || role === 'ADMIN';
  if (canReview) return <ErrorReportSummary />;

  return (
    <div className="space-y-5">
      <section className="flex flex-wrap items-center justify-between gap-4 rounded-2xl border border-border bg-card p-4 sm:p-6">
        <div className="flex min-w-0 items-start gap-3">
          <span className="grid size-11 shrink-0 place-items-center rounded-xl bg-academic-soft text-academic">
            <ShieldAlert aria-hidden="true" className="size-5" />
          </span>
          <div className="space-y-1">
            <h2 className="text-xl font-bold tracking-tight sm:text-2xl">Thợ săn lỗi câu hỏi</h2>
            <p className="max-w-2xl text-sm leading-relaxed text-muted-foreground">
              Báo lỗi kiến thức, dữ kiện hoặc đáp án trong lúc luyện tập để giảng viên thẩm định.
            </p>
          </div>
        </div>
        <div className="rounded-xl border border-success/25 bg-success-soft px-4 py-3">
          <p className="text-lg font-bold tabular-nums text-success">+{reportReward} điểm bí mật</p>
          <p className="text-xs text-muted-foreground">Mỗi báo cáo hợp lệ được xác nhận</p>
        </div>
      </section>

      <ol className="grid gap-3 sm:grid-cols-3">
        {steps.map(({ icon: Icon, title, text }) => (
          <li key={title} className="space-y-2 rounded-2xl border border-border bg-card p-4">
            <Icon aria-hidden="true" className="size-5 text-academic" />
            <h3 className="font-semibold">{title}</h3>
            <p className="text-sm leading-relaxed text-muted-foreground">{text}</p>
          </li>
        ))}
      </ol>
      <Button render={<Link to="/questions/practice" />} nativeButton={false} variant="outline">
        <BookOpen aria-hidden="true" /> Mở bộ câu hỏi luyện tập
      </Button>

      <MyErrorReports />
    </div>
  );
}

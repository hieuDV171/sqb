import { CheckCircle2, Clock, Eye } from 'lucide-react';
import { cn } from '@/lib/utils';
import type { SessionStatus } from '../types/session.types';

const badges = {
  PENDING: {
    label: 'Chờ duyệt',
    icon: Clock,
    className: 'bg-amber-500/10 text-amber-600 dark:text-amber-400 border-amber-500/20',
  },
  REVIEWING: {
    label: 'Đang xem xét',
    icon: Eye,
    className: 'bg-blue-500/10 text-blue-600 dark:text-blue-400 border-blue-500/20',
  },
  RESOLVED: {
    label: 'Đã xét duyệt',
    icon: CheckCircle2,
    className: 'bg-emerald-500/10 text-emerald-600 dark:text-emerald-400 border-emerald-500/20',
  },
} satisfies Record<SessionStatus, { label: string; icon: typeof Clock; className: string }>;

export function SubmissionStatusBadge({ status, compact = false }: { status: SessionStatus; compact?: boolean }) {
  const { label, icon: Icon, className } = badges[status] ?? badges.PENDING;

  return (
    <span className={cn('flex items-center rounded-full text-xs font-semibold border', className,
      compact ? 'gap-1 px-2.5 py-0.5' : 'gap-1.5 px-3 py-1')}>
      <Icon aria-hidden="true" className={compact ? 'size-3' : 'size-3.5'} />
      <span>{label}</span>
    </span>
  );
}

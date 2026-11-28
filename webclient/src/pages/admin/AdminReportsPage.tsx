import { useSearchParams } from 'react-router-dom';
import { AdminReportQueue } from '@/features/admin/components/AdminReportQueue';
import { targetLabels, violationLabels } from '@/features/report/components/reportLabels';
import type { ReportFilters, ReportTargetType, ViolationType } from '@/features/report/types/report.types';

export function AdminReportsPage() {
  const [params, setParams] = useSearchParams();
  const selectedStatus = params.get('status');
  const target = params.get('target');
  const violation = params.get('violation');
  const filters: ReportFilters = {
    status: selectedStatus === 'RESOLVED' || selectedStatus === 'ALL' ? selectedStatus : 'PENDING',
    targetType: target && Object.hasOwn(targetLabels, target) ? target as ReportTargetType : undefined,
    violationType: violation && Object.hasOwn(violationLabels, violation) ? violation as ViolationType : undefined,
  };
  const search = params.toString();

  function updateFilter(key: 'status' | 'target' | 'violation', value: string) {
    const next = new URLSearchParams(params);
    if (value) next.set(key, value);
    else next.delete(key);
    setParams(next, { replace: true });
  }

  return (
    <AdminReportQueue
      filters={filters}
      onFilterChange={updateFilter}
      getReportLocation={(id) => ({ pathname: `/admin/reports/${id}`, search })}
    />
  );
}

import { useSearchParams } from 'react-router-dom';
import { ExamWorkspace } from '@/features/exam/components/ExamWorkspace';

export function LecturerExamsPage() {
  const [params, setParams] = useSearchParams();
  const requestedClassId = Number(params.get('classId'));
  const initialClassId = Number.isSafeInteger(requestedClassId) && requestedClassId > 0 ? requestedClassId : undefined;

  function clearInitialClass() {
    if (params.has('classId')) {
      const next = new URLSearchParams(params);
      next.delete('classId');
      setParams(next, { replace: true });
    }
  }

  return (
    <div className="mx-auto max-w-6xl space-y-6 pb-8">
      <ExamWorkspace initialClassId={initialClassId} onGenerateClosed={clearInitialClass} />
    </div>
  );
}

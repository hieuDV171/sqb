import { useSearchParams } from 'react-router-dom';
import { StudyHeader } from '@/components/layout/StudyHeader';
import { StudyNavigation } from '@/components/layout/StudyNavigation';
import { PracticeCatalog } from '@/features/practice/components/PracticeCatalog';

export function PracticeCatalogPage() {
  const [params, setParams] = useSearchParams();
  const subjectId = Number(params.get('subject'));
  const selectedSubjectId = Number.isSafeInteger(subjectId) && subjectId > 0 ? subjectId : undefined;
  const query = params.get('q')?.slice(0, 120).trim() ?? '';

  function setFilter(name: 'subject' | 'q', value?: string) {
    const next = new URLSearchParams(params);
    if (value) next.set(name, value);
    else next.delete(name);
    setParams(next);
  }

  return (
    <div className="mx-auto max-w-6xl space-y-6">
      <StudyHeader section="Ngân hàng câu hỏi" title="Kho luyện tập" description="Tìm bộ câu hỏi theo môn học, luyện tập và thảo luận cùng cộng đồng." />
      <StudyNavigation current="/questions/practice" />
      <PracticeCatalog
        selectedSubjectId={selectedSubjectId}
        query={query}
        catalogSearch={params.toString()}
        onSubjectChange={(value) => setFilter('subject', value?.toString())}
        onSearch={(value) => setFilter('q', value)}
      />
    </div>
  );
}

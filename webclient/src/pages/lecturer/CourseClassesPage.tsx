import { useSearchParams } from 'react-router-dom';
import { CourseClassList } from '@/features/course-class/components/CourseClassList';

export function CourseClassesPage() {
  const [params, setParams] = useSearchParams();
  const requestedSemester = Number(params.get('semester'));
  const requestedSemesterId = Number.isSafeInteger(requestedSemester) && requestedSemester > 0
    ? requestedSemester : undefined;

  function selectSemester(value: string) {
    setParams((current) => {
      const next = new URLSearchParams(current);
      if (value) next.set('semester', value);
      else next.delete('semester');
      return next;
    }, { replace: true });
  }

  return (
    <CourseClassList
      requestedSemesterId={requestedSemesterId}
      onSemesterChange={selectSemester}
      getClassHref={(id, semesterId) => {
        const search = semesterId === undefined ? '' : `?semester=${semesterId}`;
        return `/lecturer/course-classes/${id}${search}`;
      }}
    />
  );
}

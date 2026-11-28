import { useLocation, useParams } from 'react-router-dom';
import { ErrorState } from '@/components/ui/error-state';
import { CourseClassDetail } from '@/features/course-class/components/CourseClassDetail';

export function CourseClassDetailPage() {
  const { courseClassId: courseClassIdParam } = useParams();
  const { search } = useLocation();
  const courseClassId = Number(courseClassIdParam);

  if (!Number.isFinite(courseClassId) || courseClassId <= 0) {
    return <ErrorState title="Lớp học phần không hợp lệ" message="Đường dẫn lớp học phần không đúng." />;
  }

  return (
    <CourseClassDetail
      courseClassId={courseClassId}
      backTo={{ pathname: '/lecturer/course-classes', search }}
    />
  );
}

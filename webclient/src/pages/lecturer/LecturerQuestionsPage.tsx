import { ClipboardCheck, FileText, Layers } from 'lucide-react';
import { Link } from 'react-router-dom';
import { Button } from '@/components/ui/button';
import { LecturerQuestionsExportCard } from '@/features/exam/components/LecturerQuestionsExportCard';
import { LecturerSubjectBank } from '@/features/lecturer/components/LecturerSubjectBank';

export function LecturerQuestionsPage() {
  return (
    <div className="mx-auto max-w-6xl space-y-6 pb-8">
      <header className="flex flex-wrap items-end justify-between gap-4 border-b border-border pb-5">
        <div className="space-y-2">
          <p className="flex items-center gap-2 text-sm font-semibold text-academic">
            <Layers aria-hidden="true" className="size-4" /> Không gian giảng viên
          </p>
          <h1 className="text-2xl font-bold tracking-tight sm:text-3xl">Ngân hàng câu hỏi môn học</h1>
          <p className="text-sm text-muted-foreground">Quản lý chủ đề, xuất tài liệu ôn tập và xem các lớp học phần phụ trách.</p>
        </div>
        <div className="flex flex-wrap gap-2">
          <Button nativeButton={false} variant="outline" render={<Link to="/lecturer/sessions" />}>
            <ClipboardCheck aria-hidden="true" /> Duyệt câu hỏi
          </Button>
          <Button nativeButton={false} render={<Link to="/lecturer/exams" />}>
            <FileText aria-hidden="true" /> Quản lý đề thi
          </Button>
        </div>
      </header>

      <LecturerQuestionsExportCard />

      <LecturerSubjectBank
        classListHref="/lecturer/course-classes"
        getCreateExamHref={(courseClassId) => `/lecturer/exams?classId=${courseClassId}`}
      />
    </div>
  );
}

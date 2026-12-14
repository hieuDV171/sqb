import { TriangleAlert } from 'lucide-react';

export function QuestionErrorWarning({ compact = false }: { compact?: boolean }) {
  return (
    <span className={compact
      ? 'flex items-center gap-1 text-xs font-semibold text-warning'
      : 'flex items-start gap-2 rounded-xl border border-warning/30 bg-warning/10 p-3 text-sm leading-relaxed'}>
      <TriangleAlert aria-hidden className="mt-0.5 size-4 shrink-0 text-warning" />
      <span>
        <strong>Giảng viên đã xác nhận câu hỏi này có sai sót.</strong>
        {!compact && ' Bạn vẫn có thể luyện tập. Đáp án và lời giải gốc chỉ dùng để tham khảo.'}
      </span>
    </span>
  );
}

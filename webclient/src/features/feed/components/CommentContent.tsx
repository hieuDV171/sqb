import { useRef, useState } from 'react';
import { ReportCommentAction } from '@/features/report/components/ReportCommentAction';
import type { CommentResponseDto } from '../types/post.types';
import { AuthorProfileLink } from './AuthorProfileLink';
import { ImageViewerDialog } from './ImageViewerDialog';

const commentDateTime = new Intl.DateTimeFormat('vi-VN', {
  hour: '2-digit',
  minute: '2-digit',
  day: 'numeric',
  month: 'numeric',
  year: 'numeric',
});

const roleLabels = {
  STUDENT: 'Sinh viên',
  LECTURER: 'Giảng viên',
  ADMIN: 'Quản trị viên',
  SYSTEM: 'Hệ thống',
};

export function CommentContent({ comment, showAuthorRole = false }: {
  comment: CommentResponseDto;
  showAuthorRole?: boolean;
}) {
  const { author, content, createdAt, mediaUrl } = comment;
  const date = new Date(createdAt);
  const role = showAuthorRole && author?.role;

  return (
    <div className="flex items-start gap-1">
      <div className="min-w-0 flex-1 pt-1">
        <div className="flex flex-wrap items-baseline gap-x-2 gap-y-0.5">
          <div className="flex min-w-0 max-w-full items-baseline gap-x-1.5 sm:gap-x-2">
            <AuthorProfileLink userId={author?.userId} name={author?.fullName}
              className="min-w-0 wrap-break-word text-sm font-semibold hover:underline">
              {author?.fullName || 'Người dùng SQB'}
            </AuthorProfileLink>
            {!Number.isNaN(date.valueOf()) && (
              <time dateTime={createdAt} className="text-xs leading-tight text-muted-foreground sm:shrink-0 sm:whitespace-nowrap">
                {commentDateTime.format(date)}
              </time>
            )}
          </div>
          {role && (
            <span className={`rounded-full px-2 py-0.5 text-xs font-medium ${
              role === 'LECTURER' ? 'bg-academic-soft text-academic' : 'bg-primary/10 text-primary'
            }`}>
              {roleLabels[role]}
            </span>
          )}
        </div>
        {content && <p className="mt-1 wrap-anywhere whitespace-pre-wrap text-base leading-relaxed">{content}</p>}
        {mediaUrl && <CommentImage url={mediaUrl} />}
      </div>
      <ReportCommentAction comment={comment} />
    </div>
  );
}

function CommentImage({ url }: { url: string }) {
  const [activeIndex, setActiveIndex] = useState<number | null>(null);
  const trigger = useRef<HTMLButtonElement>(null);

  return (
    <>
      <button ref={trigger} type="button" aria-haspopup="dialog" aria-label="Xem ảnh đính kèm bình luận"
        onClick={() => setActiveIndex(0)}
        className="mt-2 block max-w-full cursor-pointer rounded-xl focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-ring">
        <img src={url} alt="" className="block max-h-48 max-w-full rounded-xl border border-border object-contain" />
      </button>
      <ImageViewerDialog title="Ảnh bình luận" imageUrls={[url]} activeIndex={activeIndex}
        onIndexChange={setActiveIndex} returnFocus={trigger} />
    </>
  );
}

import { useRef, useState } from 'react';
import { Menu } from '@base-ui/react/menu';
import { Flag, MoreHorizontal, Pencil, Trash2 } from 'lucide-react';
import { ActionError } from '@/components/ui/action-error';
import { Button } from '@/components/ui/button';
import { useAuthStore } from '@/features/auth/stores/useAuthStore';
import { ReportModal } from '@/features/report/components/ReportModal';
import { getActionErrorMessage } from '@/lib/errorMessage';
import type { CommentResponseDto } from '../types/post.types';
import type { useComments } from '../hooks/useComments';
import { AuthorProfileLink } from './AuthorProfileLink';
import { EditComment } from './EditComment';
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

export type CommentDeletion = Pick<ReturnType<typeof useComments>,
  'deleteComment' | 'isDeleting' | 'failedDeleteId' | 'deleteError'>;

const menuItemClass = 'flex min-h-11 cursor-pointer items-center gap-2 rounded-lg px-3 text-sm outline-none data-highlighted:bg-accent data-disabled:cursor-default data-disabled:opacity-50';

export function CommentContent({ comment, showAuthorRole = false, deletion }: {
  comment: CommentResponseDto;
  showAuthorRole?: boolean;
  deletion?: CommentDeletion;
}) {
  const { author, content, createdAt, mediaUrl } = comment;
  const date = new Date(createdAt);
  const role = showAuthorRole && author?.role;
  const userId = useAuthStore((state) => state.user?.id);
  const canOpenMenu = userId != null && !comment.deleted;
  const isOwner = canOpenMenu && userId === author?.userId;
  const triggerRef = useRef<HTMLButtonElement>(null);
  const nextAction = useRef<'edit' | 'report' | null>(null);
  const [activeAction, setActiveAction] = useState<'edit' | 'report' | null>(null);

  function closeAction() {
    setActiveAction(null);
    requestAnimationFrame(() => triggerRef.current?.focus());
  }

  return (
    <>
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
        {canOpenMenu && (
          <Menu.Root modal={false} onOpenChangeComplete={(open) => {
            if (open || nextAction.current === null) return;
            setActiveAction(nextAction.current);
            nextAction.current = null;
          }}>
            <Menu.Trigger ref={triggerRef} aria-label="Mở tùy chọn bình luận"
              disabled={activeAction === 'edit'}
              render={<Button type="button" variant="ghost" size="icon" className="size-11 shrink-0 text-muted-foreground" />}>
              <MoreHorizontal aria-hidden="true" />
            </Menu.Trigger>
            <Menu.Portal>
              <Menu.Positioner align="end" sideOffset={4} className="z-60 max-w-(--available-width)">
                <Menu.Popup className="max-w-(--available-width) rounded-xl border border-border bg-popover p-1 text-popover-foreground shadow-lg">
                  {isOwner ? (
                    <>
                      <Menu.Item className={menuItemClass} onClick={() => { nextAction.current = 'edit'; }}>
                        <Pencil className="size-4 shrink-0" aria-hidden="true" /> Sửa
                      </Menu.Item>
                      {deletion && (
                        <Menu.Item className={`${menuItemClass} text-destructive`} disabled={deletion.isDeleting}
                          onClick={() => deletion.deleteComment(comment.commentId)}>
                          <Trash2 className="size-4 shrink-0" aria-hidden="true" /> Xóa bình luận
                        </Menu.Item>
                      )}
                    </>
                  ) : (
                    <Menu.Item className={menuItemClass} onClick={() => { nextAction.current = 'report'; }}>
                      <Flag className="size-4 shrink-0" aria-hidden="true" /> Báo cáo
                    </Menu.Item>
                  )}
                </Menu.Popup>
              </Menu.Positioner>
            </Menu.Portal>
          </Menu.Root>
        )}
      </div>
      {isOwner && activeAction === 'edit' && <EditComment comment={comment} onClose={closeAction} />}
      {canOpenMenu && !isOwner && activeAction === 'report' && (
        <ReportModal isOpen targetType="COMMENT" targetId={comment.commentId} onClose={closeAction} />
      )}
      {deletion?.failedDeleteId === comment.commentId && (
        <ActionError message={getActionErrorMessage(deletion.deleteError, 'Không thể xóa bình luận. Hãy thử lại.')} />
      )}
    </>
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

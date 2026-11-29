import { useRef, useState } from 'react';
import { Menu } from '@base-ui/react/menu';
import { Flag, MoreHorizontal } from 'lucide-react';
import { Button } from '@/components/ui/button';
import { useAuthStore } from '@/features/auth/stores/useAuthStore';
import { ReportModal } from './ReportModal';

interface ReportableComment {
  commentId: number;
  author?: { userId: number | null } | null;
  deleted?: boolean;
}

export function ReportCommentAction({ comment }: { comment: ReportableComment }) {
  const userId = useAuthStore((state) => state.user?.id);
  const [open, setOpen] = useState(false);
  const triggerRef = useRef<HTMLButtonElement>(null);
  if (userId == null || comment.deleted || comment.author?.userId === userId) return null;

  return (
    <>
      <Menu.Root modal={false}>
        <Menu.Trigger ref={triggerRef} aria-label="Mở tùy chọn bình luận"
          render={<Button variant="ghost" size="icon" className="size-11 shrink-0 text-muted-foreground" />}>
          <MoreHorizontal aria-hidden="true" />
        </Menu.Trigger>
        <Menu.Portal>
          <Menu.Positioner align="end" sideOffset={4} className="z-50 max-w-(--available-width)">
            <Menu.Popup className="max-w-(--available-width) rounded-xl border border-border bg-popover p-1 text-popover-foreground shadow-lg">
              <Menu.Item onClick={() => setOpen(true)}
                className="flex min-h-11 cursor-pointer items-center gap-2 rounded-lg px-3 text-sm outline-none data-highlighted:bg-accent">
                <Flag className="size-4 shrink-0" aria-hidden="true" /> Báo cáo
              </Menu.Item>
            </Menu.Popup>
          </Menu.Positioner>
        </Menu.Portal>
      </Menu.Root>
      {open && (
        <ReportModal isOpen targetType="COMMENT" targetId={comment.commentId} onClose={() => {
          setOpen(false);
          requestAnimationFrame(() => triggerRef.current?.focus());
        }} />
      )}
    </>
  );
}

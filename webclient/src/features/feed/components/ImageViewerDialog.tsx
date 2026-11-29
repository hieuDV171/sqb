import type { RefObject } from 'react';
import { Dialog } from '@base-ui/react/dialog';
import { ChevronLeft, ChevronRight, X } from 'lucide-react';
import { Button } from '@/components/ui/button';
import { cn } from '@/lib/utils';

interface ImageViewerDialogProps {
  title: string;
  imageUrls: string[];
  activeIndex: number | null;
  onIndexChange: (index: number | null) => void;
  returnFocus: RefObject<HTMLButtonElement | null>;
}

export function ImageViewerDialog({ title, imageUrls, activeIndex, onIndexChange, returnFocus }: ImageViewerDialogProps) {
  const total = imageUrls.length;
  const activeUrl = activeIndex === null ? undefined : imageUrls[activeIndex];
  const move = (offset: number) => {
    if (activeIndex !== null) onIndexChange((activeIndex + offset + total) % total);
  };

  return (
    <Dialog.Root open={activeUrl !== undefined} onOpenChange={(open) => { if (!open) onIndexChange(null); }}>
      <Dialog.Portal>
        <Dialog.Backdrop className="fixed inset-0 z-60 bg-black/75" />
        <Dialog.Popup finalFocus={returnFocus}
          onKeyDown={(event) => {
            if (total < 2) return;
            if (event.key === 'ArrowLeft' || event.key === 'ArrowRight') {
              event.preventDefault();
              move(event.key === 'ArrowLeft' ? -1 : 1);
            }
          }}
          className={cn(
            'fixed top-1/2 left-1/2 z-60 flex w-max min-w-[min(13rem,calc(100vw-1.5rem))] max-w-[calc(100vw-1.5rem)] max-h-[calc(100dvh-1.5rem)] -translate-1/2 flex-col overflow-auto rounded-2xl border border-border bg-card shadow-xl [--viewer-bar-height:3.75rem]',
            total > 1 && '[--viewer-footer-height:var(--viewer-bar-height)]',
          )}>
          <div className="flex h-(--viewer-bar-height) shrink-0 items-center justify-between gap-2 px-3">
            <Dialog.Title className="font-semibold">{title}</Dialog.Title>
            <Dialog.Close aria-label="Đóng trình xem ảnh" render={<Button variant="ghost" size="icon" className="size-11" />}>
              <X aria-hidden="true" />
            </Dialog.Close>
          </div>
          {total > 1 && (
            <Dialog.Description className="sr-only">Dùng phím mũi tên trái và phải để chuyển ảnh.</Dialog.Description>
          )}
          <div className="flex shrink-0 justify-center bg-muted">
            {activeUrl && activeIndex !== null && (
              <img src={activeUrl} alt={total === 1 ? title : `Ảnh ${activeIndex + 1}`}
                className="block h-auto w-auto max-h-[max(1px,calc(100dvh-1.5rem-2px-var(--viewer-bar-height)-var(--viewer-footer-height,0px)))] max-w-[min(64rem,calc(100vw-1.5rem-2px))] object-contain" />
            )}
          </div>
          {total > 1 && activeIndex !== null && (
            <div className="flex h-(--viewer-bar-height) shrink-0 items-center justify-center gap-2 px-2">
              <Button variant="ghost" size="icon" className="size-11" aria-label="Ảnh trước" onClick={() => move(-1)}>
                <ChevronLeft aria-hidden="true" />
              </Button>
              <span aria-live="polite" className="text-sm tabular-nums text-muted-foreground">
                Ảnh {activeIndex + 1} / {total}
              </span>
              <Button variant="ghost" size="icon" className="size-11" aria-label="Ảnh tiếp theo" onClick={() => move(1)}>
                <ChevronRight aria-hidden="true" />
              </Button>
            </div>
          )}
        </Dialog.Popup>
      </Dialog.Portal>
    </Dialog.Root>
  );
}

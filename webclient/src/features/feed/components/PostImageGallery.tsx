import { useRef, useState } from 'react';
import { cn } from '@/lib/utils';
import type { MediaItem } from '../types/post.types';
import { ImageViewerDialog } from './ImageViewerDialog';

const maxPreviewImages = 5;
const wideImageRatio = 1.25;
const galleryLayouts = [
  '',
  '',
  'grid-cols-2 [&>button]:aspect-square',
  'grid-cols-2 [&>button]:aspect-3/2 [&>button:first-child]:col-span-2',
  'grid-cols-2 [&>button]:aspect-4/3',
  'grid-cols-6 [&>button]:col-span-2 [&>button]:aspect-square [&>button:nth-child(-n+2)]:col-span-3',
];

export function PostImageGallery({ images }: { images: MediaItem[] }) {
  const [activeIndex, setActiveIndex] = useState<number | null>(null);
  const [loadedRatios, setLoadedRatios] = useState<Partial<Record<string, number>>>({});
  const trigger = useRef<HTMLButtonElement>(null);
  const total = images.length;
  if (total === 0) return null;

  const preview = images.slice(0, maxPreviewImages);
  const hiddenCount = total - preview.length;
  const isWidePair = total === 2 && images.every(({ url, width, height }) => {
    const ratio = loadedRatios[url] ?? (width && height && width > 0 && height > 0 ? width / height : 0);
    return ratio >= wideImageRatio;
  });
  const layout = isWidePair ? 'grid-cols-1 [&>button]:aspect-2/1' : galleryLayouts[preview.length];

  return (
    <>
      <div className={cn('mb-3.5 grid gap-1.5', layout)}>
        {preview.map((image, index) => {
          const hasMore = hiddenCount > 0 && index === preview.length - 1;
          return (
            <button key={`${image.objectKey}-${index}`} type="button" aria-haspopup="dialog"
              aria-label={hasMore ? `Xem thêm ${hiddenCount} ảnh` : `Xem ảnh ${index + 1} trong ${total} ảnh`}
              onClick={(event) => {
                trigger.current = event.currentTarget;
                setActiveIndex(hasMore ? preview.length : index);
              }}
              className="relative min-w-0 cursor-pointer overflow-hidden rounded-xl bg-muted focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-ring"
            >
              <img src={image.url} alt="" loading="lazy"
                onLoad={total === 2 ? (event) => {
                  const { naturalWidth, naturalHeight } = event.currentTarget;
                  if (naturalHeight > 0) {
                    const ratio = naturalWidth / naturalHeight;
                    setLoadedRatios((current) => current[image.url] === ratio ? current : { ...current, [image.url]: ratio });
                  }
                } : undefined}
                className={total === 1
                  ? 'mx-auto block max-h-[min(65svh,36rem)] max-w-full object-contain'
                  : 'absolute inset-0 size-full object-cover'} />
              {hasMore && (
                <span aria-hidden="true" className="absolute inset-0 grid place-items-center bg-black/55 text-xl font-semibold text-white sm:text-3xl">
                  +{hiddenCount}
                </span>
              )}
            </button>
          );
        })}
      </div>
      <ImageViewerDialog title="Ảnh bài viết" imageUrls={images.map(({ url }) => url)} activeIndex={activeIndex}
        onIndexChange={setActiveIndex} returnFocus={trigger} />
    </>
  );
}

import { useRef, useState } from 'react';
import { cn } from '@/lib/utils';
import type { MediaItem } from '../types/post.types';
import { getPostImageLayout, maxPostImagePreviews } from '../utils/postImageLayout';
import { ImageViewerDialog } from './ImageViewerDialog';

function previewInset(fraction: number) {
  return fraction === 0 ? '0' : `calc(${fraction * 100}% + 3px)`;
}

export function PostImageGallery({ images }: { images: MediaItem[] }) {
  const [activeIndex, setActiveIndex] = useState<number | null>(null);
  const [loadedRatios, setLoadedRatios] = useState<Partial<Record<string, number>>>({});
  const trigger = useRef<HTMLButtonElement>(null);
  const total = images.length;
  if (total === 0) return null;

  const preview = images.slice(0, maxPostImagePreviews);
  const hiddenCount = total - preview.length;
  const ratios = preview.map(({ url, width, height }) => {
    const ratio = width && height && width > 0 && height > 0 ? width / height : undefined;
    return ratio ?? loadedRatios[url];
  });
  const layout = getPostImageLayout(ratios.every((ratio) => ratio !== undefined)
    ? ratios
    : preview.map(() => 1));

  function saveRatio(url: string, ratio: number) {
    setLoadedRatios((current) => current[url] === ratio ? current : { ...current, [url]: ratio });
  }

  return (
    <>
      <div className="relative mb-3.5" style={{ aspectRatio: layout?.aspectRatio }}>
        {preview.map((image, index) => {
          const hasMore = hiddenCount > 0 && index === preview.length - 1;
          const tile = layout?.tiles[index];
          const needsRatio = total > 1 && ratios[index] === undefined;
          return (
            <button key={`${image.objectKey}-${index}`} type="button" aria-haspopup="dialog"
              aria-label={hasMore ? `Xem thêm ${hiddenCount} ảnh` : `Xem ảnh ${index + 1} trong ${total} ảnh`}
              onClick={(event) => {
                trigger.current = event.currentTarget;
                setActiveIndex(hasMore ? preview.length : index);
              }}
              className={cn(
                'cursor-pointer overflow-hidden rounded-xl bg-muted focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-ring',
                tile ? 'absolute' : 'mx-auto block w-fit max-w-full',
              )}
              style={tile && { inset: [tile.top, tile.right, tile.bottom, tile.left].map(previewInset).join(' ') }}
            >
              <img src={image.url} alt="" loading="lazy"
                onLoad={needsRatio ? (event) => {
                  const { naturalWidth, naturalHeight } = event.currentTarget;
                  saveRatio(image.url, naturalWidth > 0 && naturalHeight > 0 ? naturalWidth / naturalHeight : 1);
                } : undefined}
                onError={needsRatio ? () => saveRatio(image.url, 1) : undefined}
                className={total === 1
                  ? 'block max-h-[min(65svh,36rem)] max-w-full object-contain'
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

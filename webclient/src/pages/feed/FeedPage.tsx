import { UsersRound } from 'lucide-react';
import { Navigate, useSearchParams } from 'react-router-dom';
import { FeedTimeline } from '@/features/feed/components/FeedTimeline';
import { useAuthStore } from '@/features/auth/stores/useAuthStore';

export function FeedRoute() {
  const [searchParams] = useSearchParams();
  const userId = useAuthStore((state) => state.user?.id);
  const role = useAuthStore((state) => state.user?.role);
  const legacyPostId = Number(searchParams.get('postId'));

  if (Number.isSafeInteger(legacyPostId) && legacyPostId > 0) {
    return <Navigate to={`/posts/${legacyPostId}`} replace />;
  }

  return <FeedPage key={`${userId}:${role}`} />;
}

export function FeedPage() {
  return (
    <div data-feed-page className="mx-auto max-w-6xl">
      <header className="mb-6 flex flex-col gap-3 sm:flex-row sm:items-end sm:justify-between">
        <div>
          <div className="flex items-center gap-2 text-sm font-semibold text-primary">
            <UsersRound className="size-4" aria-hidden="true" />
            Social Mode
          </div>
          <h1 className="mt-2 text-2xl font-bold tracking-tight sm:text-3xl">Bảng tin học thuật</h1>
          <p className="mt-1 max-w-2xl text-sm leading-6 text-muted-foreground">
            Theo dõi câu hỏi, tài liệu, bài giảng và thành tích mới nhất trong cộng đồng SQB.
          </p>
        </div>
      </header>
      <FeedTimeline />
    </div>
  );
}

export default FeedPage;

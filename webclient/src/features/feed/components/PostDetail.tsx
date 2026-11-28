import { useMemo } from 'react';
import { ErrorState } from '@/components/ui/error-state';
import { usePostDetail } from '../hooks/usePostDetail';
import { toFeedItem } from '../utils/toFeedItem';
import { FeedCardSkeleton } from './FeedCardSkeleton';
import { PostFeedCard } from './PostFeedCard';

interface PostDetailProps {
  postId: number | null;
  onDeleted: () => void;
}

export function PostDetail({ postId, onDeleted }: PostDetailProps) {
  const { data: post, isLoading, isError, refetch } = usePostDetail(postId);
  const feedItem = useMemo(() => (post ? toFeedItem(post) : null), [post]);

  if (postId === null) {
    return (
      <ErrorState
        title="Đường dẫn bài viết không hợp lệ"
        message="Mã bài viết trong đường dẫn không đúng. Hãy quay lại bảng tin và chọn lại bài viết."
      />
    );
  }

  if (isLoading) {
    return (
      <div aria-busy="true" aria-live="polite">
        <span className="sr-only">Đang tải chi tiết bài viết</span>
        <FeedCardSkeleton />
      </div>
    );
  }

  if (isError || !feedItem) {
    return (
      <ErrorState
        title="Không thể mở bài viết"
        message="Bài viết không tồn tại, đã bị xóa hoặc bạn không có quyền xem nội dung này."
        onRetry={() => refetch()}
      />
    );
  }

  return <PostFeedCard isDetail item={feedItem} initiallyShowComments onDeleted={onDeleted} />;
}

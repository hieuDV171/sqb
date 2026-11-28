import { useEffect, useRef } from 'react';
import { Link, useLocation, useNavigate, useParams } from 'react-router-dom';
import { ArrowLeft, Newspaper } from 'lucide-react';
import { PostDetail } from '@/features/feed/components/PostDetail';

export function PostDetailPage() {
  const { postId: postIdParam } = useParams<{ postId: string }>();
  const parsedPostId = Number(postIdParam);
  const postId = Number.isSafeInteger(parsedPostId) && parsedPostId > 0 ? parsedPostId : null;
  const navigate = useNavigate();
  const location = useLocation();
  const pageRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    pageRef.current?.focus();
  }, []);

  const handleBack = () => {
    if (location.key !== 'default') {
      navigate(-1);
      return;
    }
    navigate('/feed', { replace: true });
  };

  return (
    <div
      ref={pageRef}
      tabIndex={-1}
      aria-labelledby="post-detail-heading"
      className="mx-auto w-full max-w-3xl outline-none"
    >
      <div className="mb-5 flex items-center justify-between gap-3">
        <button
          type="button"
          onClick={handleBack}
          aria-label="Quay lại trang trước"
          className="inline-flex min-h-11 items-center gap-2 rounded-xl px-3 text-sm font-semibold text-muted-foreground transition-colors hover:bg-card hover:text-primary focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring"
        >
          <ArrowLeft aria-hidden="true" className="h-5 w-5" />
          <span>Quay lại</span>
        </button>

        <div className="flex min-w-0 items-center gap-2 text-foreground">
          <Newspaper aria-hidden="true" className="h-5 w-5 shrink-0 text-primary" />
          <h1
            id="post-detail-heading"
            className="truncate text-base font-bold sm:text-lg"
          >
            Chi tiết bài viết
          </h1>
        </div>

        <Link
          to="/feed"
          className="inline-flex min-h-11 items-center rounded-xl px-3 text-sm font-semibold text-primary transition-colors hover:bg-accent focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring"
        >
          Bảng tin
        </Link>
      </div>

      <PostDetail postId={postId} onDeleted={() => navigate('/feed', { replace: true })} />
    </div>
  );
}

export default PostDetailPage;

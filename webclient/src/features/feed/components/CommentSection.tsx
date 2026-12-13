import { useSearchParams } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { commentService } from '../services/commentService';
import { Form } from '@/components/ui/form';
import { InfiniteListFooter } from '@/components/ui/infinite-list-footer';
import type { CommentResponseDto } from '../types/post.types';
import React, { useId, useRef, useState, type Dispatch, type SetStateAction } from 'react';
import { useAuthStore } from '@/features/auth/stores/useAuthStore';
import { useComments, useCommentReplies } from '../hooks/useComments';
import { mediaService } from '@/services/mediaService';
import { ActionError } from '@/components/ui/action-error';
import { getActionErrorMessage } from '@/lib/errorMessage';
import { Button } from '@/components/ui/button';
import { Skeleton } from '@/components/ui/skeleton';
import { UserAvatar } from '@/components/ui/user-avatar';
import { AuthorProfileLink } from './AuthorProfileLink';
import { CommentContent, type CommentDeletion } from './CommentContent';
import { useCurrentUserAvatarName } from '@/features/profile/hooks/useCurrentUserAvatarName';
import {
  Send,
  Loader2,
  CornerDownRight,
  Image as ImageIcon,
  X,
} from 'lucide-react';

interface CommentSectionProps {
  targetType: 'POST' | 'COMMENT' | 'SESSION';
  targetId: number;
}

export const CommentSection: React.FC<CommentSectionProps> = ({ targetType, targetId }) => {
  const [search, setSearch] = useSearchParams();
  const { user } = useAuthStore();
  const avatarName = useCurrentUserAvatarName(user);
  const {
    comments,
    isLoading,
    isLoadingError,
    refetch,
    isCreating,
    createComment,
    deleteComment,
    deleteError,
    failedDeleteId,
    isDeleting,
    commentsQuery,
  } = useComments(targetType, targetId);
  const deletion = { deleteComment, deleteError, failedDeleteId, isDeleting };

  const commentsRoot = useRef<HTMLDivElement>(null);
  const [commentError, setCommentError] = useState<string>();
  const [inputContent, setInputContent] = useState('');
  const [replyingToCommentId, setReplyingToCommentId] = useState<number | null>(null);
  const [commentMediaUrl, setCommentMediaUrl] = useState<string | null>(null);
  const [isUploadingMedia, setIsUploadingMedia] = useState(false);
  const replyActions = { replyingToCommentId, setReplyingToCommentId, isCreating, createComment };

  const handleMediaUpload = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    setCommentError(undefined);
    setIsUploadingMedia(true);
    try {
      const { publicUrl } = await mediaService.uploadViaPresign(file, 'POST');
      setCommentMediaUrl(publicUrl);
    } catch (error) {
      setCommentError(getActionErrorMessage(error, 'Không thể tải ảnh bình luận lên.'));
    } finally {
      setIsUploadingMedia(false);
    }
  };

  const handleSubmitComment = async (e: React.SubmitEvent<HTMLFormElement>) => {
    e.preventDefault();
    if (isCreating || (!inputContent.trim() && !commentMediaUrl)) return;

    try {
      setCommentError(undefined);
      await createComment({ content: inputContent.trim(), mediaUrl: commentMediaUrl || undefined });
      if (search.has('commentId')) {
        const next = new URLSearchParams(search);
        next.delete('commentId');
        setSearch(next, { replace: true, preventScrollReset: true });
      }
      setInputContent('');
      setCommentMediaUrl(null);
    } catch (failure) {
      setCommentError(getActionErrorMessage(failure, 'Không thể đăng bình luận. Hãy thử lại.'));
    }
  };

  if (isLoadingError) {
    return (
      <div className="space-y-3 py-6 text-center">
        <p role="status" className="text-sm text-muted-foreground">Không thể tải cuộc thảo luận.</p>
        <Button variant="outline" onClick={() => void refetch()} className="min-h-11">Thử lại</Button>
      </div>
    );
  }

  return (
      <section aria-label="Bình luận" className={targetType === 'SESSION' ? undefined : 'mt-3 border-t border-border pt-4'}>
          {/* 1. Comment Input Box */}
          <Form
              onSubmit={handleSubmitComment}
              className="flex gap-2.5 items-start mb-4"
          >
              <AuthorProfileLink userId={user?.id} name={avatarName} className="grid size-11 shrink-0 place-items-center rounded-full">
                <UserAvatar
                  avatarUrl={user?.avatarUrl}
                  name={avatarName}
                  className="size-10"
                  decorative
                />
              </AuthorProfileLink>

              <div className="min-w-0 flex-1 rounded-2xl border border-border bg-surface-subtle p-2.5 transition-[border-color,box-shadow] focus-within:border-primary/40 focus-within:ring-2 focus-within:ring-ring/30">
                  <textarea
                      aria-label="Nội dung bình luận"
                      value={inputContent}
                      onChange={(e) => setInputContent(e.target.value)}
                      placeholder={targetType === 'SESSION' ? 'Chia sẻ góp ý về cả bộ câu hỏi…' : 'Viết bình luận hoặc lời giải của bạn...'}
                      rows={2}
                      className="w-full resize-none bg-transparent px-1 py-1 text-base leading-relaxed text-foreground placeholder:text-muted-foreground focus:outline-none"
                  />

                  {commentMediaUrl && (
                      <div className="relative inline-block mt-2">
                          <img
                              src={commentMediaUrl}
                              alt="Ảnh đính kèm bình luận"
                              className="size-20 rounded-xl border border-border object-cover"
                          />
                          <button
                              type="button"
                              aria-label="Gỡ ảnh đính kèm"
                              onClick={() => setCommentMediaUrl(null)}
                              className="absolute -top-1.5 -right-1.5 p-1 bg-black/70 hover:bg-black text-white rounded-full"
                          >
                              <X className="w-3 h-3" />
                          </button>
                      </div>
                  )}

                  <div className="mt-1 flex items-center justify-between border-t border-border pt-1.5">
                      <label className="grid size-11 cursor-pointer place-items-center rounded-xl text-muted-foreground transition-colors hover:bg-muted hover:text-primary focus-within:ring-2 focus-within:ring-ring">
                          <ImageIcon className="w-4 h-4" />
                          <input
                              type="file"
                              accept="image/*"
                              onChange={handleMediaUpload}
                              className="sr-only"
                              aria-label="Đính kèm ảnh"
                              disabled={isUploadingMedia}
                          />
                      </label>

                      <button
                          type="submit"
                          disabled={
                              isCreating ||
                              isUploadingMedia ||
                              (!inputContent.trim() && !commentMediaUrl)
                          }
                          className="flex min-h-11 items-center gap-1.5 rounded-xl bg-primary px-4 text-sm font-semibold text-primary-foreground shadow-[var(--shadow-primitive-xs)] transition-colors hover:bg-primary/85 disabled:opacity-40"
                      >
                          {isCreating || isUploadingMedia ? (
                              <Loader2 className="w-3.5 h-3.5 animate-spin" />
                          ) : (
                              <>
                                  <span>Gửi</span>
                                  <Send className="w-3 h-3" />
                              </>
                          )}
                      </button>
                  </div>
              </div>
          </Form>

          <ActionError message={commentError} className="mb-4" />
          {/* 2. Comments List */}
          {search.has('commentId') ? (
            <LinkedComment targetId={targetId} targetType={targetType} deletion={deletion} replyActions={replyActions} />
          ) : isLoading ? (
              <div className="space-y-4 py-2" role="status">
                  <span className="sr-only">Đang tải bình luận</span>
                  {[0, 1].map((item) => (
                      <div key={item} className="flex gap-2.5" aria-hidden="true">
                          <Skeleton className="size-10 shrink-0 rounded-full" />
                          <div className="flex-1 space-y-2 py-1">
                              <Skeleton className="h-4 w-40 max-w-full" />
                              <Skeleton className="h-5 w-3/4" />
                          </div>
                      </div>
                  ))}
              </div>
          ) : comments.length === 0 ? (
              <div className="py-5 text-center text-sm text-muted-foreground">
                  Chưa có bình luận nào. Hãy là người đầu tiên trao đổi!
              </div>
          ) : (
              // Allow wheel/touch scrolling to continue into the page at either boundary.
              <div ref={commentsRoot} className="max-h-[min(65dvh,36rem)] space-y-4 overflow-y-auto overscroll-auto pr-1">
                  {comments.map((comment) => (
                    <CommentRow key={comment.commentId} comment={comment} depth={0} targetType={targetType}
                      targetId={targetId} deletion={deletion} replyActions={replyActions} />
                  ))}

                  <InfiniteListFooter query={commentsQuery} label="Xem các bình luận trước đó" scrollRoot={commentsRoot} />
              </div>
          )}
      </section>
  );
};

interface ReplyActions extends Pick<ReturnType<typeof useComments>, 'createComment' | 'isCreating'> {
  replyingToCommentId: number | null;
  setReplyingToCommentId: Dispatch<SetStateAction<number | null>>;
}

interface CommentRowProps extends CommentSectionProps {
  comment: CommentResponseDto;
  deletion: CommentDeletion;
  depth: number;
  replyActions: ReplyActions;
}

export function LinkedComment({ targetId, targetType, deletion, replyActions }: {
  targetId: number;
  targetType: string;
  deletion?: CommentDeletion;
  replyActions?: ReplyActions;
}) {
  const [params, setParams] = useSearchParams();
  const id = Number(params.get('commentId'));
  const valid = Number.isSafeInteger(id) && id > 0;
  const context = useQuery({
    queryKey: ['comment-context', targetType, targetId, id],
    enabled: valid,
    retry: false,
    queryFn: async ({ signal }) => {
      const { data } = await commentService.getContext(id, signal);
      if (!data?.length || data.at(-1)?.commentId !== id ||
          data.some(row => row.targetType !== targetType || row.targetId !== targetId)) {
        throw new Error('Bình luận không thuộc cuộc thảo luận này.');
      }
      return data;
    },
  });
  function select(commentId?: number) {
    const next = new URLSearchParams(params);
    if (commentId) next.set('commentId', String(commentId));
    else next.delete('commentId');
    setParams(next, { replace: true, preventScrollReset: true });
  }

  return (
    <section aria-label="Bình luận từ thông báo" className="space-y-3">
      <Button type="button" variant="outline" onClick={() => select()}>Xem tất cả bình luận</Button>
      {context.isLoading ? <Skeleton className="h-20" /> : context.isError || !context.data ? (
        <div role="status" className="space-y-2">
          <p className="text-sm text-muted-foreground">Không thể mở bình luận này. Nội dung có thể đã bị ẩn hoặc xóa.</p>
          {valid && <Button variant="ghost" onClick={() => void context.refetch()}>Thử lại</Button>}
        </div>
      ) : context.data.map(comment => (
        <div key={comment.commentId} tabIndex={-1}
          ref={comment.commentId === id ? focusLinkedComment : undefined}
          className={comment.commentId === id
            ? 'scroll-mt-24 rounded-xl border border-academic/40 bg-academic-soft p-3 outline-none'
            : 'border-l-2 border-border pl-3'}>
          <CommentContent comment={comment} deletion={deletion} />
          {replyActions && comment.commentId === id && !comment.deleted && (
            <ReplyComposer comment={comment} actions={replyActions} onSent={select} />
          )}
        </div>
      ))}
    </section>
  );
}

function focusLinkedComment(node: HTMLDivElement | null) {
  if (!node) return;
  node.focus({ preventScroll: true });
  node.scrollIntoView({ block: 'center' });
}

function CommentRow(props: CommentRowProps) {
  const { comment, deletion, depth, replyActions } = props;
  const [repliesOpen, setRepliesOpen] = useState(false);
  const isRoot = depth === 0;
  const branch = <CommentReplies {...props} open={repliesOpen} setOpen={setRepliesOpen} />;

  return (
    <div>
      <div className={isRoot ? 'flex items-start gap-2.5' : 'flex items-start gap-2'}>
        <AuthorProfileLink userId={comment.author?.userId} name={comment.author?.fullName}
          className="grid size-11 shrink-0 place-items-center rounded-full">
          <UserAvatar avatarUrl={comment.author?.avatarUrl} name={comment.author?.fullName}
            className={isRoot ? 'size-10' : 'size-9'} decorative />
        </AuthorProfileLink>
        <div className="min-w-0 flex-1">
          <CommentContent comment={comment} showAuthorRole={isRoot} deletion={deletion} />
          {!comment.deleted && (
            <ReplyComposer comment={comment} actions={replyActions} onSent={isRoot ? undefined : () => setRepliesOpen(true)} />
          )}
          {isRoot && branch}
        </div>
      </div>
      {!isRoot && branch}
    </div>
  );
}

function ReplyComposer({ comment, actions, onSent }: {
  comment: CommentResponseDto;
  actions: ReplyActions;
  onSent?: (id?: number) => void;
}) {
  const { replyingToCommentId, setReplyingToCommentId, createComment, isCreating } = actions;
  const [draft, setDraft] = useState('');
  const [error, setError] = useState<string>();
  const trigger = useRef<HTMLButtonElement>(null);
  const formId = useId();
  const active = replyingToCommentId === comment.commentId;
  const label = `Trả lời ${comment.author?.fullName || 'người dùng SQB'}`;
  const errorId = `${formId}-error`;

  async function submit(event: React.SubmitEvent<HTMLFormElement>) {
    const content = draft.trim();
    if (isCreating || !content) return;
    const form = event.currentTarget;
    setError(undefined);
    try {
      const result = await createComment({ content, parentCommentId: comment.commentId });
      setDraft('');
      setReplyingToCommentId((id) => id === comment.commentId ? null : id);
      onSent?.(result.data?.commentId);
      if (form.contains(document.activeElement)) trigger.current?.focus();
    } catch (failure) {
      setError(getActionErrorMessage(failure, 'Không thể gửi phản hồi. Hãy thử lại.'));
    }
  }

  return (
    <>
      <Button ref={trigger} type="button" variant="ghost" className="min-h-11 px-1 font-medium text-muted-foreground hover:text-primary"
        aria-expanded={active} aria-controls={active ? formId : undefined}
        onClick={() => setReplyingToCommentId(active ? null : comment.commentId)}>
        Trả lời
      </Button>
      {active && (
        <Form id={formId} className="mt-2 space-y-2" onSubmit={submit} onKeyDown={(event) => {
          if (event.key !== 'Escape' || isCreating) return;
          event.stopPropagation();
          setReplyingToCommentId(null);
          trigger.current?.focus();
        }}>
          <div className="flex items-center gap-2">
            <CornerDownRight className="hidden size-4 shrink-0 text-muted-foreground sm:block" aria-hidden="true" />
            <input type="text" autoFocus aria-label={label} aria-describedby={error ? errorId : undefined}
              placeholder={`${label}…`} value={draft} readOnly={isCreating} onChange={(event) => setDraft(event.target.value)}
              className="min-h-11 min-w-0 flex-1 rounded-xl border border-input bg-surface-subtle px-3 py-2 text-base text-foreground placeholder:text-muted-foreground focus-visible:border-primary" />
            <Button type="submit" size="icon" className="size-11"
              aria-label={isCreating ? 'Đang gửi phản hồi…' : 'Gửi phản hồi'} aria-busy={isCreating}
              disabled={isCreating || !draft.trim()} focusableWhenDisabled={isCreating}>
              {isCreating ? <Loader2 className="size-4 motion-safe:animate-spin" aria-hidden="true" />
                : <Send className="size-4" aria-hidden="true" />}
            </Button>
          </div>
          <ActionError id={errorId} message={error} />
        </Form>
      )}
    </>
  );
}

interface CommentRepliesProps extends CommentRowProps {
  open: boolean;
  setOpen: (open: boolean) => void;
}

function CommentReplies(props: CommentRepliesProps) {
  const previews = props.comment.replies ?? [];
  const total = props.comment.replyCount ?? previews.length;
  const hasMore = props.comment.hasMoreReplies ?? total > previews.length;
  if (!props.open && !hasMore && previews.length === 0) return null;

  return <ReplyThread {...props} previews={previews} total={total} hasMore={hasMore} />;
}

function ReplyThread({ comment, targetType, targetId, deletion, depth, replyActions, open, setOpen, previews, total, hasMore }: CommentRepliesProps & {
  previews: CommentResponseDto[];
  total: number;
  hasMore: boolean;
}) {
  const listRef = useRef<HTMLDivElement>(null);
  const listId = useId();
  const query = useCommentReplies(targetType, targetId, comment.commentId, open);
  const replies = open && query.data ? query.data.pages.flatMap((page) => page.items) : previews;
  const previewCount = previews.filter((reply) => !reply.deleted).length;
  const showLabel = total > previewCount ? `Xem ${previews.length > 0 ? 'tất cả ' : ''}${total} phản hồi` : 'Xem phản hồi';
  const indent = depth === 0 ? '-ml-6 border-l-2 border-border pl-2 sm:ml-0 sm:pl-3'
    : depth === 1 ? 'border-l-2 border-border pl-2 sm:pl-3' : '';

  return (
    <div className={`mt-2 space-y-2 ${indent}`}>
      {(open || hasMore) && (
        <Button type="button" variant="ghost" className="min-h-11" aria-expanded={open} aria-controls={listId}
          onClick={() => setOpen(!open)}>
          {open ? 'Thu gọn phản hồi' : showLabel}
        </Button>
      )}
      <div id={listId} ref={listRef}
        className={open && depth === 0 ? 'max-h-64 space-y-3 overflow-y-auto overscroll-auto pr-1' : 'space-y-3'}>
        {replies.map((reply) => (
          <CommentRow key={reply.commentId} comment={reply} targetType={targetType} targetId={targetId}
            deletion={deletion} depth={depth + 1} replyActions={replyActions} />
        ))}
        {open && query.isPending && <p role="status" className="text-sm text-muted-foreground">Đang tải phản hồi…</p>}
        {open && query.isLoadingError && (
          <div className="space-y-2">
            <ActionError message="Không thể tải phản hồi." />
            <Button type="button" variant="outline" className="min-h-11" onClick={() => void query.refetch()}>
              Thử tải lại phản hồi
            </Button>
          </div>
        )}
        {open && query.isSuccess && replies.length === 0 && (
          <p role="status" className="text-sm text-muted-foreground">Chưa có phản hồi nào.</p>
        )}
        {open && <InfiniteListFooter query={query} scrollRoot={depth === 0 ? listRef : undefined} label="Xem thêm phản hồi" />}
      </div>
    </div>
  );
}

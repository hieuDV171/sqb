import { Form } from '@/components/ui/form';
import React, { useState, useRef } from 'react';
import { Popover } from '@base-ui/react/popover';
import { useAuthStore } from '@/features/auth/stores/useAuthStore';
import { UserAvatar } from '@/components/ui/user-avatar';
import { Button } from '@/components/ui/button';
import { useCurrentUserAvatarName } from '@/features/profile/hooks/useCurrentUserAvatarName';
import { usePostMutations } from '../hooks/usePostMutations';
import { useLectureVideoUpload } from '../hooks/useLectureVideoUpload';
import { useSubjectOptions } from '@/features/session/hooks/useSubjectOptions';
import { mediaService } from '@/services/mediaService';
import { ActionError } from '@/components/ui/action-error';
import { getActionErrorMessage } from '@/lib/errorMessage';
import type { PostVisibility, PostType, MediaItem } from '../types/post.types';
import {
  CircleQuestionMark,
  Image as ImageIcon,
  Video,
  Globe,
  Send,
  X,
  Loader2,
  GraduationCap,
  FileText,
} from 'lucide-react';
import { cn } from '@/lib/utils';
import { PostVisibilityDropdown } from './PostVisibilityDropdown';
import { SubjectSelectDropdown } from './SubjectSelectDropdown';

const maxPostImages = 10;
const maxPostVideos = 1;
const maxPostVideoMiB = 100;
const maxPostVideoBytes = maxPostVideoMiB * 1024 * 1024;

export const CreatePostBox: React.FC = () => {
  const { user } = useAuthStore();
  const avatarName = useCurrentUserAvatarName(user);
  const { createPost, isCreating } = usePostMutations();

  const isLecturerOrAdmin = user?.role === 'LECTURER' || user?.role === 'ADMIN';

  const [error, setError] = useState<{ area: 'content' | 'subject' | 'media' | 'submit'; message: string }>();
  const [content, setContent] = useState('');
  const [visibility, setVisibility] = useState<PostVisibility>('PUBLIC');
  const [draftPostType, setPostType] = useState<PostType>('SOCIAL_POST');
  const postType = isLecturerOrAdmin ? draftPostType : 'SOCIAL_POST';
  const [selectedSubjectId, setSelectedSubjectId] = useState<number | undefined>(undefined);
  const subjectQuery = useSubjectOptions('publishing');
  const subjects = subjectQuery.data ?? [];
  const [mediaList, setMediaList] = useState<MediaItem[]>([]);
  const imageCount = mediaList.filter((media) => media.mediaType === 'IMAGE').length;
  const videoCount = mediaList.filter((media) => media.mediaType === 'VIDEO').length;
  const [isUploadingMedia, setIsUploadingMedia] = useState(false);
  const lectureVideo = useLectureVideoUpload();
  const { upload } = lectureVideo;
  const lectureReady = upload?.state === 'ready';
  const lectureProgress = upload?.state === 'uploading'
    ? Math.min(99, Math.floor(upload.loaded * 100 / upload.file.size))
    : 0;

  const fileInputRef = useRef<HTMLInputElement>(null);
  const videoInputRef = useRef<HTMLInputElement>(null);

  const handleFileSelect = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const files = Array.from(e.currentTarget.files ?? []);
    e.currentTarget.value = '';
    if (isCreating || isUploadingMedia || files.length === 0) return;

    const videos = files.filter((file) => file.type.startsWith('video/'));
    const selectedImageCount = files.length - videos.length;
    if (imageCount + selectedImageCount > maxPostImages) {
      setError({
        area: 'media',
        message: `Mỗi bài đăng tối đa ${maxPostImages} ảnh. Bạn đã chọn ${imageCount}/${maxPostImages} ảnh.`,
      });
      return;
    }
    if (videoCount + videos.length > maxPostVideos) {
      setError({ area: 'media', message: `Mỗi bài đăng tối đa ${maxPostVideos} video.` });
      return;
    }
    if (videos.some((video) => video.size === 0 || video.size > maxPostVideoBytes)) {
      setError({ area: 'media', message: `Dung lượng video phải lớn hơn 0 và không quá ${maxPostVideoMiB} MiB.` });
      return;
    }

    setError(undefined);
    setIsUploadingMedia(true);
    try {
      const uploadPromises = files.map(async (file) => {
        const { objectKey, publicUrl, dimensions } = await mediaService.uploadViaPresign(file, 'POST');
        const isVideo = videos.includes(file);
        const mediaItem: MediaItem = {
          objectKey,
          url: publicUrl,
          mediaType: isVideo ? 'VIDEO' : 'IMAGE',
          ...dimensions,
          size: file.size,
          name: file.name,
        };
        return mediaItem;
      });

      const uploaded = await Promise.all(uploadPromises);
      setMediaList((prev) => [...prev, ...uploaded]);
    } catch (error) {
      setError({ area: 'media', message: getActionErrorMessage(error, 'Không thể tải tệp lên. Hãy thử lại.') });
    } finally {
      setIsUploadingMedia(false);
    }
  };

  const removeMedia = (index: number) => {
    setMediaList((prev) => prev.filter((_, i) => i !== index));
    if (error?.area === 'media') setError(undefined);
  };

  const handleSubmit = async (e: React.SubmitEvent<HTMLFormElement>) => {
    e.preventDefault();
    if (isCreating || isUploadingMedia) return;
    setError(undefined);

    // 1. Kiểm tra validation cho LEARNING_VIDEO
    if (postType === 'LEARNING_VIDEO') {
      if (!isLecturerOrAdmin) {
        setError({ area: 'submit', message: 'Chỉ Giảng viên hoặc Quản trị viên mới được đăng video bài giảng.' });
        return;
      }
      if (!selectedSubjectId) {
        setError({ area: 'subject', message: 'Video bài giảng bắt buộc phải gắn với 1 môn học.' });
        return;
      }
      if (!lectureReady) {
        setError({ area: 'media', message: 'Vui lòng tải lên tệp video bài giảng.' });
        return;
      }
      if (!content.trim()) {
        setError({ area: 'content', message: 'Vui lòng nhập tiêu đề hoặc tóm tắt nội dung bài giảng.' });
        return;
      }
    } else {
      // 2. SOCIAL_POST
      if (!content.trim() && mediaList.length === 0) {
        setError({ area: 'content', message: 'Vui lòng nhập nội dung bài viết hoặc đính kèm ảnh/video.' });
        return;
      }
    }

    try {
      await createPost({
        content: content.trim(),
        visibility: postType === 'LEARNING_VIDEO' ? 'PUBLIC' : visibility,
        postType: isLecturerOrAdmin ? postType : 'SOCIAL_POST',
        subjectId: postType === 'LEARNING_VIDEO' ? selectedSubjectId : undefined,
        mediaUrls: postType === 'LEARNING_VIDEO' && lectureReady ? [upload.media] : mediaList,
      });

      setContent('');
      setMediaList([]);
      setSelectedSubjectId(undefined);
      if (postType === 'LEARNING_VIDEO') {
        lectureVideo.published();
        setPostType('SOCIAL_POST');
      }
    } catch (failure) {
      setError({ area: 'submit', message: getActionErrorMessage(failure, 'Không thể đăng bài. Hãy thử lại.') });
    }
  };

  return (
    <section aria-labelledby="create-post-heading" className="relative z-30 mb-6 rounded-2xl border border-border bg-card shadow-(--card-shadow)">
      {/* Role & Post Type Switcher (Dành riêng cho Giảng viên / Admin) */}
      {isLecturerOrAdmin && (
        <div className="bg-slate-50/90 dark:bg-slate-800/50 px-4 py-2.5 border-b border-slate-200/70 dark:border-slate-800 flex items-center justify-between flex-wrap gap-2 text-xs rounded-t-3xl">
          <div className="flex items-center gap-1.5 p-1 bg-slate-200/60 dark:bg-slate-700/60 rounded-2xl">
            <button
              type="button"
              disabled={isCreating}
              onClick={() => {
                setPostType('SOCIAL_POST');
              }}
              className={cn(
                'flex items-center gap-1.5 px-3 py-1.5 rounded-xl font-semibold transition-all cursor-pointer',
                postType === 'SOCIAL_POST'
                  ? 'bg-white dark:bg-slate-900 text-slate-900 dark:text-white shadow-xs'
                  : 'text-slate-600 dark:text-slate-400 hover:text-slate-900 dark:hover:text-white'
              )}
            >
              <FileText className="w-3.5 h-3.5 text-blue-500" />
              <span>Bài viết thông thường</span>
            </button>

            <button
              type="button"
              disabled={isCreating}
              onClick={() => {
                setPostType('LEARNING_VIDEO');
                setVisibility('PUBLIC');
              }}
              className={cn(
                'flex items-center gap-1.5 px-3 py-1.5 rounded-xl font-semibold transition-all cursor-pointer',
                postType === 'LEARNING_VIDEO'
                  ? 'bg-indigo-600 text-white shadow-xs'
                  : 'text-slate-600 dark:text-slate-400 hover:text-indigo-600 dark:hover:text-indigo-400'
              )}
            >
              <GraduationCap className="w-3.5 h-3.5 text-amber-300" />
              <span>Video bài giảng môn học</span>
            </button>
          </div>

          <span className="inline-flex items-center gap-1.5 text-[11px] font-medium text-slate-500 dark:text-slate-400">
            {postType === 'LEARNING_VIDEO'
              ? <><GraduationCap aria-hidden="true" className="size-3.5" /> Chế độ đăng bài giảng cho sinh viên</>
              : <><FileText aria-hidden="true" className="size-3.5" /> Chế độ bài viết mạng xã hội</>}
          </span>
        </div>
      )}

      {/* LEARNING_VIDEO Banner for Lecturer */}
      {postType === 'LEARNING_VIDEO' && (
        <div className="bg-linear-to-r from-indigo-500/10 via-purple-500/10 to-transparent border-b border-indigo-200/60 dark:border-indigo-900/40 px-4 py-2.5 flex items-center justify-between text-xs">
          <div className="flex items-center gap-2 text-indigo-700 dark:text-indigo-300 font-medium">
            <GraduationCap className="w-4 h-4 text-indigo-600 dark:text-indigo-400 shrink-0" />
            <span>
              Video bài giảng yêu cầu <strong>chọn môn học</strong> và luôn ở chế độ <strong>Công khai (PUBLIC)</strong>.
            </span>
          </div>
          <button
            type="button"
            disabled={isCreating}
            onClick={() => setPostType('SOCIAL_POST')}
            className="text-xs text-indigo-600 dark:text-indigo-400 hover:underline cursor-pointer"
          >
            Quay lại bài viết thường
          </button>
        </div>
      )}

      <Form onSubmit={handleSubmit} className="p-4 md:p-5">
        <div className="mb-4 flex flex-wrap items-center justify-between gap-x-2">
          <h2 id="create-post-heading" className="text-base font-semibold text-foreground">Chia sẻ với cộng đồng</h2>
          {postType === 'SOCIAL_POST' && (
            <Popover.Root>
              <Popover.Trigger
                type="button" openOnHover delay={200} closeDelay={120}
                className="ml-auto inline-flex min-h-11 cursor-help items-center gap-1 rounded-md px-1.5 text-xs text-muted-foreground hover:text-foreground focus-visible:outline-2 focus-visible:outline-ring md:min-h-8"
              >
                Có áp dụng giới hạn
                <CircleQuestionMark aria-hidden="true" className="size-3.5 shrink-0" />
              </Popover.Trigger>
              <Popover.Portal>
                <Popover.Positioner side="bottom" align="end" sideOffset={4} collisionPadding={12} className="z-50">
                  <Popover.Popup aria-label="Giới hạn đính kèm"
                    className="max-w-[calc(100vw-1.5rem)] rounded-lg border border-border bg-popover px-3 py-2 text-sm text-popover-foreground shadow-lg">
                    <Popover.Description className="space-y-1 tabular-nums">
                      <span className="block">{imageCount}/{maxPostImages} ảnh · {videoCount}/{maxPostVideos} video</span>
                      <span className="block text-muted-foreground">Tối đa {maxPostVideoMiB} MiB/video</span>
                    </Popover.Description>
                  </Popover.Popup>
                </Popover.Positioner>
              </Popover.Portal>
            </Popover.Root>
          )}
        </div>
        <div className="flex gap-3.5 items-start">
          <div className="relative shrink-0">
            <UserAvatar
              avatarUrl={user?.avatarUrl}
              name={avatarName}
              className="md:size-11 ring-2 ring-slate-100 dark:ring-slate-800"
            />
            {user?.role && (
              <span
                className={`absolute -bottom-1 -right-1 text-[9px] font-bold px-1.5 py-0.2 rounded-full border border-white dark:border-slate-900 ${
                  user.role === 'LECTURER'
                    ? 'bg-amber-700 text-white dark:bg-amber-400 dark:text-amber-950'
                    : user.role === 'ADMIN'
                    ? 'bg-rose-700 text-white dark:bg-rose-400 dark:text-rose-950'
                    : 'bg-blue-700 text-white dark:bg-blue-400 dark:text-blue-950'
                }`}
              >
                {user.role === 'LECTURER' ? 'GV' : user.role === 'ADMIN' ? 'AD' : 'SV'}
              </span>
            )}
          </div>

          <div className="flex-1">
            <textarea
              id="post-content"
              aria-label="Nội dung bài viết"
              value={content}
              aria-invalid={error?.area === 'content' || undefined}
              aria-describedby={error?.area === 'content' ? 'post-content-error' : undefined}
              onChange={(e) => {
                if (error?.area === 'content') setError(undefined);
                setContent(e.target.value);
              }}
              placeholder={
                postType === 'LEARNING_VIDEO'
                  ? 'Nhập tiêu đề hoặc tóm tắt nội dung video bài giảng hôm nay... *'
                  : 'Bạn có câu hỏi chuyên môn, hoặc chia sẻ tài liệu học tập gì hôm nay?...'
              }
              rows={3}
              className="w-full resize-none rounded-2xl border border-border bg-surface-subtle p-3 text-sm text-foreground placeholder:text-muted-foreground transition-[border-color,box-shadow] focus:border-primary/40 focus:outline-none focus:ring-2 focus:ring-ring/30 md:text-base"
            />

            <ActionError id="post-content-error" className="mt-1" message={error?.area === 'content' ? error.message : undefined} />

            {/* Media Upload Previews */}
            {postType === 'SOCIAL_POST' && mediaList.length > 0 && (
              <div className="flex flex-wrap gap-2.5 mt-3">
                {mediaList.map((media, idx) => (
                  <div
                    key={idx}
                    className="relative rounded-2xl overflow-hidden border border-slate-200 dark:border-slate-700 bg-slate-100 dark:bg-slate-800 w-28 h-28 group shadow-xs"
                  >
                    {media.mediaType === 'VIDEO' ? (
                      <div className="w-full h-full relative flex items-center justify-center bg-slate-900">
                        <video
                          src={media.url}
                          preload="metadata"
                          className="w-full h-full object-cover opacity-80"
                          controls={false}
                        />
                        <div className="absolute inset-0 flex items-center justify-center">
                          <span className="p-2 rounded-full bg-black/60 text-white">
                            <Video className="w-5 h-5 text-indigo-400" />
                          </span>
                        </div>
                        <span className="absolute bottom-1 left-1.5 text-[10px] font-bold text-white bg-indigo-600/90 px-1.5 py-0.2 rounded-md">
                          Video
                        </span>
                      </div>
                    ) : (
                      <img
                        src={media.url}
                        alt="attachment"
                        className="w-full h-full object-cover"
                      />
                    )}
                    <button
                      type="button"
                      aria-label={`Gỡ ${media.name || `tệp ${idx + 1}`}`}
                      onClick={() => removeMedia(idx)}
                      className="absolute top-1.5 right-1.5 p-1 bg-black/60 hover:bg-black text-white rounded-full transition-colors cursor-pointer shadow-xs"
                    >
                      <X className="w-3.5 h-3.5" />
                    </button>
                  </div>
                ))}
              </div>
            )}

            {isUploadingMedia && (
              <div className="flex items-center gap-2 mt-2 text-xs text-blue-600 dark:text-blue-400 font-medium">
                <Loader2 className="w-4 h-4 animate-spin" />
                <span>Đang tải tệp lên…</span>
              </div>
            )}

            {postType === 'LEARNING_VIDEO' && lectureVideo.selectionError && (
              <p role="alert" className="mt-3 text-sm text-destructive">{lectureVideo.selectionError}</p>
            )}
            {postType === 'LEARNING_VIDEO' && upload && (
              <div className="mt-3 space-y-2 rounded-xl border border-border p-3 text-sm">
                <p className="break-all font-medium">{upload.file.name}</p>
                {upload.state === 'uploading' && (
                  <div className="flex items-center gap-2">
                    <progress aria-label="Tiến độ tải video" value={lectureProgress} max={100}
                      className="h-2 min-w-0 flex-1 accent-indigo-600" />
                    <span aria-hidden="true" className="tabular-nums">{lectureProgress}%</span>
                  </div>
                )}
                <p role="status" className="text-muted-foreground">
                  {upload.state === 'uploading' && 'Đang tải video lên…'}
                  {upload.state === 'finalizing' && 'Đang xác minh video…'}
                  {upload.state === 'ready' && 'Video đã tải xong.'}
                </p>
                {upload.state === 'failed' && <p role="alert" className="text-destructive">{upload.message}</p>}
                <div className="flex flex-wrap items-center gap-2">
                  {upload.state === 'failed' && upload.retryable && (
                    <button type="button" onClick={lectureVideo.retry}
                      className="min-h-11 rounded-lg px-3 font-semibold text-primary hover:bg-muted">
                      Tải tiếp
                    </button>
                  )}
                  <button type="button" onClick={lectureVideo.clear} disabled={isCreating}
                    className="min-h-11 rounded-lg px-3 font-medium text-muted-foreground hover:bg-muted disabled:opacity-50">
                    {lectureReady ? 'Gỡ video' : 'Hủy tải'}
                  </button>
                </div>
              </div>
            )}

            {/* Subject Selector: CHỈ HIỂN THỊ KHI LÀ LEARNING_VIDEO (BẮT BUỘC) */}
            {postType === 'LEARNING_VIDEO' && (
              <div className="flex flex-col sm:flex-row sm:items-center gap-2 mt-3 pt-3 border-t border-slate-100 dark:border-slate-800/80">
                <span className="text-xs font-semibold text-indigo-900 dark:text-indigo-200 shrink-0">
                  Môn học bài giảng <span className="text-rose-500">*</span>:
                </span>
                <SubjectSelectDropdown
                  subjects={subjects}
                  value={selectedSubjectId}
                  onChange={(id) => {
                    if (error?.area === 'subject') setError(undefined);
                    setSelectedSubjectId(id);
                  }}
                  disabled={isCreating || subjectQuery.isPending}
                  placeholder={subjectQuery.isPending ? 'Đang tải môn học…' : undefined}
                />
                {subjectQuery.isError && (
                  <p role="alert" className="text-sm text-destructive">
                    Không thể tải danh sách môn học.{' '}
                    <button type="button" className="underline" onClick={() => void subjectQuery.refetch()}>Thử lại</button>
                  </p>
                )}
              </div>
            )}
          </div>
        </div>

        <ActionError id="post-action-error" className="mt-2" message={error && error.area !== 'content' ? error.message : undefined} />
        {/* Footer Actions */}
        <div className="flex items-center justify-between mt-3 pt-2.5 border-t border-slate-100 dark:border-slate-800/80 flex-wrap gap-2">
          <div className="flex items-center gap-2 flex-wrap">
            {/* Input file cho ảnh & video */}
            <input
              type="file"
              ref={fileInputRef}
              onChange={handleFileSelect}
              multiple
              accept="image/*,video/*"
              className="hidden"
            />
            {/* Input riêng cho video bài giảng */}
            <input
              type="file"
              ref={videoInputRef}
              onChange={(e) => {
                const file = e.target.files?.[0];
                if (file) {
                  if (error?.area === 'media') setError(undefined);
                  lectureVideo.choose(file);
                }
                e.target.value = '';
              }}
              accept="video/mp4,video/webm,.mp4,.webm"
              className="hidden"
            />

            {postType === 'LEARNING_VIDEO' ? (
              <button
                type="button"
                onClick={() => videoInputRef.current?.click()}
                disabled={isUploadingMedia || isCreating || !!upload}
                className="flex items-center gap-1.5 px-3 py-1.5 rounded-xl text-xs md:text-sm font-semibold bg-indigo-50 dark:bg-indigo-950/60 text-indigo-600 dark:text-indigo-400 hover:bg-indigo-100 transition-colors cursor-pointer disabled:opacity-50"
              >
                <Video className="w-4 h-4 text-indigo-600 dark:text-indigo-400" />
                <span>Tải tệp video bài giảng</span>
              </button>
            ) : (
              <button
                type="button"
                onClick={() => fileInputRef.current?.click()}
                disabled={isUploadingMedia || isCreating}
                aria-describedby={error?.area === 'media' ? 'post-action-error' : undefined}
                className="flex items-center gap-1.5 px-3 py-1.5 rounded-xl text-xs md:text-sm font-medium text-slate-600 dark:text-slate-400 hover:text-blue-600 hover:bg-blue-50 dark:hover:bg-slate-800 transition-colors cursor-pointer"
              >
                <ImageIcon aria-hidden="true" className="w-4 h-4 text-emerald-500" />
                <span>Ảnh / Video</span>
              </button>
            )}

            {/* Visibility Selector: Luôn luôn hiển thị ngay từ đầu cho mọi màn hình */}
            {postType === 'LEARNING_VIDEO' ? (
              <div className="flex items-center gap-1.5 px-3 py-1.5 rounded-xl bg-emerald-50 dark:bg-emerald-950/60 text-emerald-700 dark:text-emerald-300 font-semibold border border-emerald-200/60 dark:border-emerald-800/60 text-xs">
                <Globe className="w-3.5 h-3.5 text-emerald-600 dark:text-emerald-400 shrink-0" />
                <span>Công khai (PUBLIC)</span>
              </div>
            ) : (
              <PostVisibilityDropdown
                value={visibility}
                onChange={setVisibility}
                disabled={isCreating}
              />
            )}
          </div>

          <Button type="submit" className="min-h-11"
            disabled={isUploadingMedia || (postType === 'LEARNING_VIDEO'
              ? !selectedSubjectId || !lectureReady || !content.trim()
              : !content.trim() && mediaList.length === 0)}
            pending={{ active: isCreating, label: postType === 'LEARNING_VIDEO' ? 'Đang xuất bản…' : 'Đang đăng…' }}
          >
            <Send aria-hidden="true" />
            {postType === 'LEARNING_VIDEO' ? 'Xuất bản bài giảng' : 'Đăng bài'}
          </Button>
        </div>
      </Form>
    </section>
  );
};

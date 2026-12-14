import { QuestionErrorWarning } from '@/components/common/QuestionErrorWarning';
import { Link } from 'react-router-dom';
import { ArrowRight, GraduationCap } from 'lucide-react';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { UserAvatar } from '@/components/ui/user-avatar';
import { cn } from '@/lib/utils';
import { getSearchResultLink, getUserDisplayName, getUserIdentifier } from '../searchResult';
import type { SearchResultItemDto } from '../types/search.types';

const resultMetaClass = 'flex flex-wrap items-center gap-x-3 gap-y-2 text-sm text-muted-foreground';
const resultFooterClass = 'mt-4 flex flex-wrap items-center justify-between gap-2 border-t border-border pt-3 text-sm text-muted-foreground';
const resultTitleClass = 'break-words text-lg font-semibold text-foreground sm:text-xl';
const resultActionClass = 'min-h-11 text-primary';

interface SearchResultCardProps {
  item: SearchResultItemDto;
  onOpen: () => void;
  onSearchSubject: (subjectName: string) => void;
}

export function SearchResultCard({ item, onOpen, onSearchSubject }: SearchResultCardProps) {
  const link = getSearchResultLink(item);
  const action = link && (
    <Button variant="ghost" nativeButton={false} render={<Link to={link.to} />} onClick={onOpen} className={resultActionClass}>
      {link.label} <ArrowRight aria-hidden="true" />
    </Button>
  );

  return (
    <article className="rounded-2xl border border-border bg-card p-4 sm:p-5">
      {item.type === 'USER' && item.user && (
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex min-w-0 items-center gap-3">
            <UserAvatar name={getUserDisplayName(item.user)} avatarUrl={item.user.avatarUrl} className="size-12" decorative />
            <div className="min-w-0">
              <div className={resultMetaClass}>
                <h2 className={resultTitleClass}>
                  {getUserDisplayName(item.user)}
                </h2>
                <Badge variant="role">
                  {item.user.role === 'LECTURER' ? 'Giảng viên' : 'Sinh viên'}
                </Badge>
              </div>
              <p className="mt-1 wrap-break-word text-sm text-muted-foreground">
                {getUserIdentifier(item.user) || 'Thành viên SQB'} • {item.user.schoolFaculty || item.user.major || 'Đại học Bách Khoa Hà Nội'}
              </p>
            </div>
          </div>

          {action}
        </div>
      )}

      {item.type === 'POST' && item.post && (
        <div>
          <div className={cn(resultMetaClass, 'mb-3 justify-between')}>
            <div className={resultMetaClass}>
              <Badge variant="outline">Bài viết</Badge>
              <span className="font-semibold text-foreground">
                {item.post.authorName}
              </span>
            </div>
            {item.post.createdAt && (
              <time dateTime={item.post.createdAt}>
                {new Date(item.post.createdAt).toLocaleDateString('vi-VN')}
              </time>
            )}
          </div>

          <p className="line-clamp-3 wrap-break-word text-base leading-relaxed text-foreground">
            {item.post.content}
          </p>

          <div className={resultFooterClass}>
            <div className={resultMetaClass}>
              {item.post.reactCount != null && <span>{item.post.reactCount} cảm xúc</span>}
              {item.post.commentCount != null && <span>{item.post.commentCount} bình luận</span>}
            </div>
            {action}
          </div>
        </div>
      )}

      {item.type === 'QUESTION' && item.question && (
        <div>
          <div className={cn(resultMetaClass, 'mb-3')}>
            <Badge className="bg-academic-soft text-academic hover:bg-academic-soft">Câu hỏi trắc nghiệm</Badge>
            {item.question.subjectName && (
              <span>{item.question.subjectName}</span>
            )}
            {item.question.difficulty && (
              <Badge variant="outline">{item.question.difficulty}</Badge>
            )}
          </div>

          {item.question.confirmedError && <QuestionErrorWarning compact />}
          <p className="line-clamp-3 wrap-break-word text-base font-medium leading-relaxed text-foreground">
            {item.question.content}
          </p>

          <div className={resultFooterClass}>
            <span>
              {item.question.ratingCount ? `${item.question.ratingCount} lượt đánh giá` : 'Chưa có đánh giá'}
            </span>
            {action}
          </div>
        </div>
      )}

      {item.type === 'SESSION' && item.session && (
        <div>
          <div className={cn(resultMetaClass, 'mb-3')}>
            <Badge className="bg-academic-soft text-academic hover:bg-academic-soft">Phiên đề xuất</Badge>
            {item.session.subjectName && <span>{item.session.subjectName}</span>}
            {item.session.status === 'REVIEWING' && <Badge variant="info">Đang xem xét</Badge>}
            {item.session.status === 'PENDING' && <Badge variant="warning">Chờ duyệt</Badge>}
          </div>

          <h2 className={resultTitleClass}>
            {item.session.title}
          </h2>
          {item.session.sessionCode && (
            <p className="mt-1 wrap-break-word font-mono text-sm text-muted-foreground">#{item.session.sessionCode}</p>
          )}

          <div className={resultFooterClass}>
            <span>{item.session.questionCount ?? 0} câu hỏi trong phiên</span>
            {action}
          </div>
        </div>
      )}

      {item.type === 'SUBJECT' && item.subject && (
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex min-w-0 items-center gap-3">
            <div className="grid size-11 shrink-0 place-items-center rounded-xl bg-academic-soft text-academic">
              <GraduationCap aria-hidden="true" className="size-5" />
            </div>
            <div className="min-w-0">
              <div className={resultMetaClass}>
                <Badge variant="outline">{item.subject.subjectCode}</Badge>
                <h2 className={resultTitleClass}>
                  {item.subject.subjectName}
                </h2>
              </div>
              <p className="mt-1 text-sm text-muted-foreground">
                Môn học trong ngân hàng câu hỏi SQB
              </p>
            </div>
          </div>

          <Button
            type="button"
            variant="ghost"
            onClick={() => {
              const subjectName = item.subject?.subjectName || '';
              onOpen();
              onSearchSubject(subjectName);
            }}
            className={resultActionClass}
          >
            Xem câu hỏi môn này <ArrowRight aria-hidden="true" />
          </Button>
        </div>
      )}
    </article>
  );
}

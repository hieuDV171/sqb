import type { SearchResultItemDto, UserSearchResultDto } from './types/search.types';

export function getUserDisplayName(user: UserSearchResultDto) {
  return (
    user.fullName?.trim() ||
    user.studentLecturerCode?.trim() ||
    user.email?.trim() ||
    'Thành viên SQB'
  );
}

export function getUserIdentifier(user: UserSearchResultDto) {
  return user.studentLecturerCode?.trim() || user.email?.trim();
}

export function getSearchResultLink(item: SearchResultItemDto) {
  switch (item.type) {
    case 'USER':
      return item.user && { to: `/users/${item.user.userId}`, label: 'Trang cá nhân' };
    case 'POST':
      return item.post && { to: `/posts/${item.post.postId}`, label: 'Xem chi tiết bài viết' };
    case 'QUESTION':
      if (!item.question?.sessionId) return;
      return {
        to: `/sessions/${item.question.sessionId}/practice?questionId=${item.question.questionId}`,
        label: 'Luyện tập câu này',
      };
    case 'SESSION': {
      if (!item.session) return;
      const { sessionId, sessionCode, status } = item.session;
      return sessionCode && status !== 'RESOLVED'
        ? { to: `/sessions/${sessionId}`, label: 'Xem chi tiết phiên' }
        : { to: `/sessions/${sessionId}/practice`, label: 'Luyện tập phiên này' };
    }
  }
}

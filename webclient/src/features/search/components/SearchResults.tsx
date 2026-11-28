import { Component, type ReactNode } from 'react';
import {
  Search,
  User,
  FileText,
  HelpCircle,
  FolderKanban,
  BookOpen,
  RefreshCw,
  SlidersHorizontal,
} from 'lucide-react';
import { Button } from '@/components/ui/button';
import { EmptyState } from '@/components/ui/empty-state';
import { ErrorState } from '@/components/ui/error-state';
import { Skeleton } from '@/components/ui/skeleton';
import { cn } from '@/lib/utils';
import { useInfiniteScroll } from '@/hooks/useInfiniteScroll';
import { useInfiniteGlobalSearch, useRecordSearch } from '../hooks/useSearch';
import type { SearchType, SearchResultItemDto } from '../types/search.types';
import { SearchResultCard } from './SearchResultCard';

const tabs: { key: SearchType; label: string; icon: typeof User }[] = [
  { key: 'ALL', label: 'Tất cả', icon: SlidersHorizontal },
  { key: 'POST', label: 'Bài viết', icon: FileText },
  { key: 'USER', label: 'Người dùng', icon: User },
  { key: 'QUESTION', label: 'Câu hỏi ôn tập', icon: HelpCircle },
  { key: 'SESSION', label: 'Phiên đề xuất', icon: FolderKanban },
  { key: 'SUBJECT', label: 'Môn học', icon: BookOpen },
];

interface SearchResultsProps {
  query: string;
  selectedType: SearchType;
  onSearchChange: (query: string, type: SearchType) => void;
}

export function SearchResults({ query, selectedType, onSearchChange }: SearchResultsProps) {
  const {
    data: searchData,
    isLoading,
    isFetching,
    isLoadingError,
    isFetchingNextPage,
    isFetchNextPageError,
    hasNextPage,
    fetchNextPage,
    refetch,
  } = useInfiniteGlobalSearch(query, selectedType);
  const recordSearchMutation = useRecordSearch();

  const items: SearchResultItemDto[] = searchData?.pages.flatMap((page) => page?.items ?? []) ?? [];
  const totalHits = searchData?.pages[0]?.totalHits ?? items.length;
  const { sentinel, supportsAutoLoad } = useInfiniteScroll(
    hasNextPage && !isFetching && !isFetchNextPageError && items.length > 0,
    fetchNextPage,
    searchData?.pages.length ?? 0,
  );

  const recordCurrentQuery = () => {
    const confirmedQuery = query.trim();
    if (confirmedQuery.length >= 2) {
      recordSearchMutation.mutate(confirmedQuery);
    }
  };

  return (
    <div className="mx-auto max-w-5xl space-y-5 sm:space-y-6">
      <h1 className="text-2xl font-bold tracking-tight sm:text-3xl">Kết quả tìm kiếm</h1>

      {/* Tabs Toolbar */}
      {query && (
        <div className="flex flex-wrap items-center justify-between gap-2 rounded-2xl border border-border bg-card p-3">
          <div role="group" aria-label="Loại kết quả tìm kiếm" className="flex flex-wrap items-center gap-1">
            {tabs.map((tab) => {
              const Icon = tab.icon;
              return (
                <Button
                  key={tab.key}
                  type="button"
                  variant="ghost"
                  aria-pressed={selectedType === tab.key}
                  onClick={() => onSearchChange(query, tab.key)}
                  className={cn('min-h-11 px-3', selectedType === tab.key
                    ? 'bg-academic-soft text-academic hover:bg-academic-soft hover:text-academic'
                    : 'text-muted-foreground')}
                >
                  <Icon aria-hidden="true" />
                  {tab.label}
                </Button>
              );
            })}
          </div>

          <div className="ml-auto flex items-center gap-2">
            {!isLoading && !isLoadingError && (
              <span role="status" className="text-sm text-muted-foreground">
                <strong className="text-foreground">{totalHits}</strong> kết quả
              </span>
            )}
            <Button
              type="button"
              variant="ghost"
              size="icon"
              onClick={() => void refetch()}
              disabled={isFetching}
              className="size-11 text-muted-foreground"
              title="Làm mới"
              aria-label="Làm mới kết quả tìm kiếm"
            >
              <RefreshCw aria-hidden="true" className={cn(isFetching && 'motion-safe:animate-spin')} />
            </Button>
          </div>
        </div>
      )}

      {/* Results Content */}
      {!query.trim() ? (
        <EmptyState
          icon={Search}
          title="Bắt đầu tìm kiếm thông tin"
          description="Nhập từ khóa vào ô tìm kiếm ở thanh trên cùng."
        />
      ) : isLoading ? (
        <div className="space-y-4" aria-busy="true" aria-label="Đang tải kết quả tìm kiếm">
          {[1, 2, 3, 4].map((i) => (
            <div
              key={i}
              className="space-y-3 rounded-2xl border border-border bg-card p-5"
            >
              <Skeleton className="h-5 w-32" />
              <Skeleton className="h-6 w-2/3" />
              <Skeleton className="h-4 w-1/3" />
            </div>
          ))}
        </div>
      ) : isLoadingError ? (
        <ErrorState
          title="Không thể tải kết quả tìm kiếm"
          message="Máy chủ tìm kiếm hiện chưa phản hồi. Vui lòng thử lại."
          onRetry={() => refetch()}
        />
      ) : items.length === 0 ? (
        <EmptyState
          icon={Search}
          title={hasNextPage ? 'Trang kết quả này chưa có mục phù hợp' : `Không tìm thấy kết quả nào cho "${query}"`}
          description={hasNextPage ? 'Bạn có thể tải thêm để xem các kết quả tiếp theo.' : 'Hãy thử thay đổi loại bộ lọc danh mục hoặc sử dụng các từ khóa học phần khác.'}
        />
      ) : (
        <div className="space-y-4">
          {items.map((item, index) => (
            <SearchResultCard
              key={index}
              item={item}
              onOpen={recordCurrentQuery}
              onSearchSubject={(subjectName) => onSearchChange(subjectName, 'QUESTION')}
            />
          ))}
        </div>
      )}

      {hasNextPage && (
        <div className="space-y-2 text-center">
          <div ref={sentinel} aria-hidden="true" className="h-px" />
          {isFetchNextPageError && <p role="status" className="text-sm text-destructive">Không tải được trang kết quả tiếp theo.</p>}
          {isFetchingNextPage ? (
            <p role="status" className="inline-flex items-center gap-2 text-sm text-muted-foreground">
              <RefreshCw aria-hidden="true" className="size-4 motion-safe:animate-spin" /> Đang tải thêm kết quả...
            </p>
          ) : (!supportsAutoLoad || isFetchNextPageError || items.length === 0) && (
            <Button variant="outline" onClick={() => void fetchNextPage({ cancelRefetch: false })} disabled={isFetching} className="min-h-11">
              {isFetchNextPageError ? 'Thử tải lại' : 'Tải thêm kết quả'}
            </Button>
          )}
        </div>
      )}
    </div>
  );
}

export class SearchRenderBoundary extends Component<
  { children: ReactNode },
  { hasError: boolean }
> {
  state = { hasError: false };

  static getDerivedStateFromError() {
    return { hasError: true };
  }

  render() {
    if (this.state.hasError) {
      return (
        <ErrorState
          title="Trang tìm kiếm gặp sự cố"
          message="Dữ liệu kết quả chưa đúng định dạng hoặc giao diện không thể hiển thị. Hãy thử tải lại trang tìm kiếm."
          onRetry={() => this.setState({ hasError: false })}
        />
      );
    }

    return this.props.children;
  }
}

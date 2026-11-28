import { useInfiniteQuery } from '@tanstack/react-query';
import type { CursorResponse, GlobalResponse } from '@/types/response.types';

export function useConnectionList<T, Page extends CursorResponse<T> & { nextCursor?: string | null }>(
  key: string,
  load: (cursor?: string | number) => Promise<GlobalResponse<Page>>,
  enabled = true,
  refreshOnFocus = false,
) {
  return useInfiniteQuery({
    queryKey: [key],
    queryFn: async ({ pageParam }) => (await load(pageParam)).data,
    initialPageParam: undefined as string | number | undefined,
    getNextPageParam: (last, _pages, _previous, params) => {
      const after = last.nextCursor ?? last.pagination?.after;
      return last.pagination?.hasNext && after != null && !params.includes(after) ? after : undefined;
    },
    enabled,
    ...(refreshOnFocus ? { staleTime: 0, refetchOnWindowFocus: true } : {}),
  });
}

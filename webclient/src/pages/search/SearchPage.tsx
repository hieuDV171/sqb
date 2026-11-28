import { useLocation, useSearchParams } from 'react-router-dom';
import { SearchRenderBoundary, SearchResults } from '@/features/search/components/SearchResults';
import type { SearchType } from '@/features/search/types/search.types';

export function SearchPage() {
  const location = useLocation();
  const [searchParams, setSearchParams] = useSearchParams();
  const query = searchParams.get('q') || '';
  const selectedType = (searchParams.get('type') as SearchType) || 'ALL';

  return (
    <SearchRenderBoundary key={`${location.pathname}${location.search}`}>
      <SearchResults query={query} selectedType={selectedType}
        onSearchChange={(q, type) => setSearchParams({ q, type })} />
    </SearchRenderBoundary>
  );
}

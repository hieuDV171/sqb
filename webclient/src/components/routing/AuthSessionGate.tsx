import type { ReactNode } from 'react';
import { Button } from '@/components/ui/button';
import { useSessionBootstrap } from '@/features/auth/hooks/useSessionBootstrap';
import { SessionLoading } from './SessionLoading';
import { warmInitialRoute } from './routeModules';

function warmAuthenticatedRoute() {
  // Start the lazy shell and page together after session validation per ADR-071.
  void warmInitialRoute(window.location.pathname).catch(() => undefined);
}

export function AuthSessionGate({ children }: { children: ReactNode }) {
  const { status, error, retry } = useSessionBootstrap(warmAuthenticatedRoute);
  if (status === 'ready') return children;
  if (status === 'loading') return <SessionLoading />;
  return <main className="grid min-h-dvh place-items-center p-6">
    <div className="max-w-md space-y-4 text-center">
      <h1 className="text-xl font-semibold">Chưa thể khôi phục phiên</h1>
      <p role="alert" className="text-sm text-muted-foreground">{error}</p>
      <div className="flex flex-wrap justify-center gap-2">
        <Button onClick={retry}>Thử lại</Button>
        <Button variant="outline" onClick={() => window.location.reload()}>Tải lại trang</Button>
      </div>
    </div>
  </main>;
}

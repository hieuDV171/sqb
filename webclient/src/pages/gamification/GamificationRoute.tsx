import { useEffect } from 'react';
import { useLocation, useNavigate, useSearchParams } from 'react-router-dom';
import { GamificationHub } from '@/features/gamification/components/GamificationHub';
import type { GamificationTab } from '@/features/gamification/types/gamification.types';

const VALID_TABS = new Set<string>(['leaderboard', 'shop', 'predictions', 'badges']);

function tabPath(tab: GamificationTab) {
  return tab === 'shop' ? '/shop' : '/leaderboard';
}

export function GamificationRoute({ initialTab }: { initialTab: GamificationTab }) {
  const [searchParams] = useSearchParams();
  const { pathname } = useLocation();
  const navigate = useNavigate();

  const tabParam = searchParams.get('tab');
  const legacyErrorHunter = tabParam === 'error-hunter';
  const currentTab = legacyErrorHunter ? 'predictions'
    : tabParam && VALID_TABS.has(tabParam) ? tabParam as GamificationTab
      : initialTab;

  useEffect(() => {
    const targetPath = tabPath(currentTab);
    if (pathname !== targetPath || tabParam !== currentTab) {
      const next = new URLSearchParams(searchParams);
      next.set('tab', currentTab);
      if (legacyErrorHunter) next.set('game', 'game5');
      navigate({ pathname: targetPath, search: next.toString() }, { replace: true });
    }
  }, [currentTab, searchParams, tabParam, pathname, legacyErrorHunter, navigate]);

  function handleTabChange(tab: GamificationTab) {
    if (tab === currentTab) return;
    const next = new URLSearchParams(searchParams);
    next.set('tab', tab);
    if (tab !== 'predictions') next.delete('game');
    navigate({ pathname: tabPath(tab), search: next.toString() });
  }

  return <GamificationHub currentTab={currentTab} onTabChange={handleTabChange} />;
}

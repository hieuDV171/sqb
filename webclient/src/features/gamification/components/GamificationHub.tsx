import { useShop, useCheckInStatus } from '../hooks/useGamification';
import type { GamificationTab } from '../types/gamification.types';
import { GamificationHeader } from './GamificationHeader';
import { DailyCheckInModal } from './DailyCheckInModal';
import { LeaderboardTab } from './LeaderboardTab';
import { ShopInventoryTab } from './ShopInventoryTab';
import { PredictionArenaTab } from './PredictionArenaTab';
import { BadgesTab } from './BadgesTab';

interface GamificationHubProps {
  currentTab: GamificationTab;
  onTabChange: (tab: GamificationTab) => void;
}

export function GamificationHub({ currentTab, onTabChange }: GamificationHubProps) {
  const { data: shopData } = useShop({ limit: 1 });
  const checkIn = useCheckInStatus();
  const currentStreak = checkIn.data?.currentStreak;
  const hasCheckedInToday = checkIn.data?.hasCheckedInToday;

  return (
    <div className="mx-auto max-w-7xl space-y-4 pb-8 sm:space-y-5">
      {/* Top Banner & Tab Navigation */}
      <GamificationHeader
        userCoins={shopData?.userPoints}
        streakCount={currentStreak}
        hasCheckedInToday={hasCheckedInToday}
        currentTab={currentTab}
        onTabChange={onTabChange}
        onRetryCheckIn={checkIn.isError ? () => void checkIn.refetch() : undefined}
      />

      {/* Daily Check-in Modal */}
      <DailyCheckInModal
        currentStreak={currentStreak}
        hasCheckedInToday={hasCheckedInToday}
      />

      {/* Main Tab Content */}
      <div className="pt-2">
        {currentTab === 'leaderboard' && <LeaderboardTab />}
        {currentTab === 'shop' && <ShopInventoryTab />}
        {currentTab === 'predictions' && <PredictionArenaTab />}
        {currentTab === 'badges' && <BadgesTab />}
      </div>
    </div>
  );
}

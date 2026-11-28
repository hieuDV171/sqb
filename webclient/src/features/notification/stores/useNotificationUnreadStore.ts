import { create } from 'zustand';
import { persist } from 'zustand/middleware';

interface NotificationUnreadState {
  unreadNotifications: number;
  setUnreadNotifications: (count: number) => void;
}

export const useNotificationUnreadStore = create<NotificationUnreadState>()(
  persist(
    (set) => ({
      unreadNotifications: 0,
      setUnreadNotifications: (unreadNotifications) => set({ unreadNotifications }),
    }),
    {
      // Read the badge count saved by earlier Webclient versions.
      name: 'sqb-gamification-storage',
      partialize: ({ unreadNotifications }) => ({ unreadNotifications }),
      merge: (persisted, current) => {
        const savedCount = (persisted as Partial<NotificationUnreadState> | undefined)?.unreadNotifications;
        return typeof savedCount === 'number' ? { ...current, unreadNotifications: savedCount } : current;
      },
    }
  )
);

import { create } from 'zustand';

interface CheckInModalState {
  isCheckInModalOpen: boolean;
  setCheckInModalOpen: (open: boolean) => void;
}

export const useCheckInModalStore = create<CheckInModalState>((set) => ({
  isCheckInModalOpen: false,
  setCheckInModalOpen: (open) => set({ isCheckInModalOpen: open }),
}));

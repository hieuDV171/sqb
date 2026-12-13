import { useMutationState } from '@tanstack/react-query';
import { ActionError } from '@/components/ui/action-error';
import { Button } from '@/components/ui/button';
import { useAuthStore } from '@/features/auth/stores/useAuthStore';
import { NOTIFICATION_KEYS, useMarkAsRead } from '../hooks/useNotification';

export function NotificationReadError() {
  const userId = useAuthStore(state => state.user?.id);
  const retry = useMarkAsRead();
  const failedId = useMutationState({
    filters: { mutationKey: NOTIFICATION_KEYS.read(userId) },
    select: ({ state }) => state.status === 'error' ? state.variables : null,
  }).at(-1);

  if (typeof failedId !== 'number' && typeof failedId !== 'string') return null;
  return (
    <div className="flex items-center justify-between gap-2 px-3">
      <ActionError message="Không thể đánh dấu thông báo đã đọc." />
      <Button variant="ghost" className="min-h-11" onClick={() => retry.mutate(failedId)}>Thử lại</Button>
    </div>
  );
}

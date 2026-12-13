import { useQuery, useInfiniteQuery, useMutation, useQueryClient, type InfiniteData } from '@tanstack/react-query';
import { useEffect, useRef, useState } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import { useStompStatus, useStompSubscription } from '@/lib/stompClient';
import { notificationService } from '../services/notificationService';
import type {
  UpdatePushSettingsRequestDto,
  NotificationListResponseDto,
} from '../types/notification.types';
import { useAuthStore } from '@/features/auth/stores/useAuthStore';
import { toast } from '@/stores/useToastStore';
import { useNotificationUnreadStore } from '../stores/useNotificationUnreadStore';

export const NOTIFICATION_KEYS = {
  all: ['notifications'] as const,
  lists: ['notifications', 'list'] as const,
  list: (limit: number) => [...NOTIFICATION_KEYS.lists, limit] as const,
  pushSettings: () => [...NOTIFICATION_KEYS.all, 'push-settings'] as const,
};

type NotificationPages = InfiniteData<NotificationListResponseDto>;
const PUSH_NOTIFICATION_ID_PARAM = 'pushNotificationId';

export function useNotificationClock() {
  const [now, setNow] = useState(Date.now);
  useEffect(() => {
    const timer = setInterval(() => setNow(Date.now()), 60_000);
    return () => clearInterval(timer);
  }, []);
  return now;
}

export function useNotifications({ limit = 20 } = {}) {
  const setUnread = useNotificationUnreadStore((s) => s.setUnreadNotifications);

  return useInfiniteQuery({
    queryKey: NOTIFICATION_KEYS.list(limit),
    initialPageParam: undefined as number | undefined,
    queryFn: async ({ pageParam, signal }) => {
      const { data } = await notificationService.getNotifications({ after: pageParam, limit }, signal);
      if (!data) throw new Error('Không thể tải thông báo.');
      if (pageParam === undefined && !signal.aborted) setUnread(data.unreadCount);
      return data;
    },
    getNextPageParam: (page, _, __, pageParams) => {
      const cursor = page.pagination?.after;
      return page.pagination?.hasNext && typeof cursor === 'number' && !pageParams.includes(cursor) ? cursor : undefined;
    },
  });
}

export function useNotificationDetail(id: string) {
  const userId = useAuthStore(state => state.user?.id);
  return useQuery({
    queryKey: [...NOTIFICATION_KEYS.all, 'detail', userId, id],
    queryFn: async ({ signal }) => {
      if (!/^[1-9]\d{0,18}$/.test(id)) throw new Error('Mã thông báo không hợp lệ.');
      const { data } = await notificationService.getDetail(id, signal);
      if (!data) throw new Error('Không thể tải thông báo.');
      return data;
    },
    retry: false,
  });
}

export function useNotificationRealtime() {
  const queryClient = useQueryClient();
  const status = useStompStatus();

  const refreshTimer = useRef<ReturnType<typeof setTimeout> | undefined>(undefined);
  useEffect(() => () => {
    clearTimeout(refreshTimer.current);
    refreshTimer.current = undefined;
  }, []);
  useStompSubscription<{ eventType: string }>('/user/queue/notifications', (event) => {
    if (event?.eventType !== 'NOTIFICATIONS_CHANGED') return;

    if (refreshTimer.current !== undefined) return;
    refreshTimer.current = setTimeout(() => {
      refreshTimer.current = undefined;
      const lists = { queryKey: NOTIFICATION_KEYS.lists };
      void queryClient.cancelQueries(lists).then(() => queryClient.invalidateQueries(lists));
      void queryClient.invalidateQueries({ queryKey: ['receivedRequests'] });
    }, 200);
  });

  useEffect(() => {
    if (status !== 'CONNECTED') return;
    void queryClient.invalidateQueries({ queryKey: NOTIFICATION_KEYS.lists });
  }, [queryClient, status]);
}

export function useMarkAsRead() {
  const queryClient = useQueryClient();
  const setUnread = useNotificationUnreadStore((s) => s.setUnreadNotifications);

  return useMutation({
    mutationFn: (notificationId: number | string) =>
      notificationService.markAsRead(notificationId),
    onMutate: async (notificationId) => {
      // 1. Dừng các query notifications đang chạy để tránh xung đột
      await queryClient.cancelQueries({ queryKey: NOTIFICATION_KEYS.lists });

      // 2. Chụp snapshot cache hiện tại và số đếm unread
      const previousNotifications = queryClient.getQueriesData<NotificationPages>({
        queryKey: NOTIFICATION_KEYS.lists,
      });
      const isTarget = (itemId: number) => String(itemId) === String(notificationId);
      const isKnownUnread = previousNotifications.some(([, data]) =>
        data?.pages.some((page) => page.items.some((item) => isTarget(item.notificationId) && !item.readAt))
      );
      if (!isKnownUnread) return;

      const previousUnreadCount = useNotificationUnreadStore.getState().unreadNotifications;

      // 3. Giảm số thông báo chưa đọc ngay lập tức (không để âm)
      setUnread(Math.max(0, previousUnreadCount - 1));

      // Cập nhật ngay readAt cho thông báo đó trong cache (chấm xanh biến mất ở 0ms)
      const nowIso = new Date().toISOString();
      queryClient.setQueriesData<NotificationPages>(
        { queryKey: NOTIFICATION_KEYS.lists },
        (oldData) => oldData && ({
          ...oldData,
          pages: oldData.pages.map((page) => ({
            ...page,
            unreadCount: Math.max(0, page.unreadCount - 1),
            items: page.items.map((item) => isTarget(item.notificationId)
              ? { ...item, readAt: item.readAt || nowIso }
              : item),
          })),
        })
      );

      return { previousNotifications, previousUnreadCount };
    },
    onError: (_err, _id, context) => {
      // 4. Rollback lại dữ liệu cũ nếu mất mạng/server lỗi
      if (context?.previousNotifications) {
        for (const [queryKey, data] of context.previousNotifications) {
          queryClient.setQueryData(queryKey, data);
        }
      }
      if (context?.previousUnreadCount !== undefined) {
        setUnread(context.previousUnreadCount);
      }
      console.warn('[Notifications] Không thể đánh dấu đã đọc trong nền.');
    },
    onSuccess: (res, notificationId) => {
      if (!res.data) return;
      const { unreadCount, readAt } = res.data;
      setUnread(unreadCount);
      queryClient.setQueriesData<NotificationPages>(
        { queryKey: NOTIFICATION_KEYS.lists },
        (oldData) => oldData && ({
          ...oldData,
          pages: oldData.pages.map((page) => ({
            ...page,
            unreadCount,
            items: page.items.map((item) => String(item.notificationId) === String(notificationId)
              ? { ...item, readAt }
              : item),
          })),
        })
      );
    },
    onSettled: () => {
      // 6. Luôn làm mới ngầm sau cùng
      void queryClient.invalidateQueries({ queryKey: NOTIFICATION_KEYS.lists });
    },
  });
}

export function usePushNotificationClick() {
  const location = useLocation();
  const navigate = useNavigate();
  const { mutate: markAsRead } = useMarkAsRead();
  const handledLocation = useRef<string | null>(null);

  useEffect(() => {
    const params = new URLSearchParams(location.search);
    const id = params.get(PUSH_NOTIFICATION_ID_PARAM);
    if (id === null || handledLocation.current === location.key) return;

    handledLocation.current = location.key;
    if (/^[1-9]\d{0,18}$/.test(id)) markAsRead(id);

    params.delete(PUSH_NOTIFICATION_ID_PARAM);
    const search = params.toString();
    void navigate({ pathname: location.pathname, search: search ? `?${search}` : '', hash: location.hash }, {
      replace: true,
      state: location.state,
    });
  }, [location, markAsRead, navigate]);
}

export function useMarkAllAsRead() {
  const queryClient = useQueryClient();
  const setUnread = useNotificationUnreadStore((s) => s.setUnreadNotifications);

  return useMutation({
    mutationFn: () => notificationService.markAllAsRead(),
    onMutate: async () => {
      // 1. Dừng các query notifications đang chạy
      await queryClient.cancelQueries({ queryKey: NOTIFICATION_KEYS.lists });

      // 2. Chụp snapshot cache hiện tại
      const previousNotifications = queryClient.getQueriesData<NotificationPages>({
        queryKey: NOTIFICATION_KEYS.lists,
      });
      const previousUnreadCount = useNotificationUnreadStore.getState().unreadNotifications;

      // 3. Optimistic Update: Xóa sạch unread về 0 ngay lập tức (0ms)
      setUnread(0);

      const nowIso = new Date().toISOString();
      queryClient.setQueriesData<NotificationPages>(
        { queryKey: NOTIFICATION_KEYS.lists },
        (oldData) => oldData && ({
          ...oldData,
          pages: oldData.pages.map((page) => ({
            ...page,
            unreadCount: 0,
            items: page.items.map((item) => ({ ...item, readAt: item.readAt || nowIso })),
          })),
        })
      );

      return { previousNotifications, previousUnreadCount };
    },
    onError: (_err, _vars, context) => {
      // 4. Rollback nếu có lỗi
      if (context?.previousNotifications) {
        for (const [queryKey, data] of context.previousNotifications) {
          queryClient.setQueryData(queryKey, data);
        }
      }
      if (context?.previousUnreadCount !== undefined) {
        setUnread(context.previousUnreadCount);
      }
    },
    onSuccess: () => {
      toast.success('Đã đánh dấu đọc tất cả thông báo');
    },
    onSettled: () => {
      // 5. Invalidate ngầm
      void queryClient.invalidateQueries({ queryKey: NOTIFICATION_KEYS.lists });
    },
  });
}

export function usePushSettings(enabled = true) {
  return useQuery({
    queryKey: NOTIFICATION_KEYS.pushSettings(),
    enabled,
    queryFn: async () => {
      const res = await notificationService.getPushSettings();
      return res.data;
    },
  });
}

export function useUpdatePushSettings() {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: (data: UpdatePushSettingsRequestDto) =>
      notificationService.updatePushSettings(data),
    onSuccess: () => {
      toast.success('Cập nhật cài đặt thông báo thành công');
      return queryClient.invalidateQueries({ queryKey: NOTIFICATION_KEYS.pushSettings() });
    },
  });
}

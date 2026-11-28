import { useMutation, useQueryClient } from '@tanstack/react-query';
import type { ProfileResponse } from '@/features/profile/types/profile.types';
import { getActionErrorMessage } from '@/lib/errorMessage';
import { toast } from '@/stores/useToastStore';
import { followService } from '../services/followService';
import { FOLLOW_LIST_KEYS } from './useFollowLists';

export function useProfileFollow(userId: number, onError: (message: string) => void) {
  const queryClient = useQueryClient();
  const profileKey = ['userProfile', userId] as const;

  const setFollowState = (following: boolean, followersCount: number) => {
    queryClient.setQueryData<ProfileResponse>(profileKey, (old) => old && ({
      ...old,
      followersCount,
      relationships: {
        ...(old.relationships ?? { isFriend: false, isFollowing: false, friendRequestStatus: 'NONE' }),
        isFollowed: following,
      },
    }));
  };

  return useMutation({
    mutationFn: (wasFollowing: boolean) => {
      return wasFollowing ? followService.unfollowUser(userId) : followService.followUser(userId);
    },
    onMutate: async (wasFollowing) => {
      await queryClient.cancelQueries({ queryKey: profileKey, exact: true });
      const previous = queryClient.getQueryData<ProfileResponse>(profileKey);
      if (previous) {
        setFollowState(!wasFollowing, Math.max(0, (previous.followersCount ?? 0) + (wasFollowing ? -1 : 1)));
      }
      return previous;
    },
    onError: (error, _vars, previous) => {
      if (previous) {
        setFollowState(previous.relationships?.isFollowed ?? false, previous.followersCount);
      }
      onError(getActionErrorMessage(error, 'Không thể cập nhật theo dõi. Hãy thử lại.'));
    },
    onSuccess: ({ data }, wasFollowing) => {
      if (data) setFollowState(!wasFollowing, data.newFollowersCount);
      toast.success(wasFollowing ? 'Đã hủy theo dõi' : 'Đã theo dõi người dùng');
    },
    onSettled: () => {
      return Promise.all([profileKey, ['userProfile', 'me'], ...FOLLOW_LIST_KEYS.map((key) => [key])].map(
        (queryKey) => queryClient.invalidateQueries({ queryKey }),
      ));
    },
  });
}

import { Fragment } from 'react';
import { UserRound } from 'lucide-react';
import { EmptyState } from '@/components/ui/empty-state';
import { ErrorState } from '@/components/ui/error-state';
import { Skeleton } from '@/components/ui/skeleton';
import { useProfile } from '../hooks/useProfile';
import { ProfileHeader } from './ProfileHeader';
import { ProfileAcademicInfo } from './ProfileAcademicInfo';
import { ProfileGamificationStats } from './ProfileGamificationStats';
import { ProfilePosts } from './ProfilePosts';
import { ProfileBadges } from './ProfileBadges';

export function ProfileScreen({ target }: { target: 'me' | number }) {
  const isOwnProfile = target === 'me';
  const profile = useProfile(target, true);

  if (profile.isLoading) {
    return (
      <div role="status" aria-label="Đang tải hồ sơ" className="space-y-5">
        <div className="rounded-2xl border border-border bg-card">
          <Skeleton className="h-36 rounded-t-2xl rounded-b-none sm:h-52" />
          <div className="relative space-y-4 px-4 pb-5 sm:px-6">
            <Skeleton className="-mt-10 size-24 rounded-full" />
            <Skeleton className="h-8 w-48 max-w-full" />
            <Skeleton className="h-5 w-64 max-w-full" />
          </div>
        </div>
        <div className="grid gap-5 lg:grid-cols-2">
          <Skeleton className="h-52 rounded-2xl" />
          <Skeleton className="h-52 rounded-2xl" />
        </div>
      </div>
    );
  }

  if (profile.isError) {
    return <ErrorState title="Không thể tải hồ sơ" message="Hãy kiểm tra kết nối và quyền truy cập hồ sơ." onRetry={() => void profile.refetch()} />;
  }

  const data = profile.data;
  if (!data) {
    return <EmptyState icon={UserRound} title="Không tìm thấy hồ sơ" description="Hồ sơ này hiện không có dữ liệu để hiển thị." />;
  }

  return (
    <Fragment key={data.userId}>
      <ProfileHeader profile={data} isOwnProfile={isOwnProfile} />
      <div className="grid items-start gap-5 lg:grid-cols-2">
        <ProfileAcademicInfo profile={data} />
        <ProfileGamificationStats profile={data} isOwnProfile={isOwnProfile} />
      </div>
      <ProfileBadges userId={data.userId} />
      <ProfilePosts userId={data.userId} isOwnProfile={isOwnProfile} />
    </Fragment>
  );
}

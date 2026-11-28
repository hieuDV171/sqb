import { Link } from 'react-router-dom';
import { ArrowLeft } from 'lucide-react';
import { Button } from '@/components/ui/button';
import { BlockedUsers } from '@/features/profile/block/components/BlockedUsers';

export function BlockedUsersPage() {
  return (
    <div className="mx-auto max-w-4xl space-y-5 pb-10">
      <Button nativeButton={false} variant="ghost" render={<Link to="/friends" />}><ArrowLeft aria-hidden="true" /> Bạn bè</Button>
      <BlockedUsers />
    </div>
  );
}

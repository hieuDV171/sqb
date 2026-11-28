import { useNavigate, useSearchParams } from 'react-router-dom';
import { FriendsHub } from '@/features/friends/components/FriendsHub';

export function FriendsPage() {
  const [params, setParams] = useSearchParams();
  const navigate = useNavigate();
  const tab = params.get('tab');
  const activeTab = tab === 'received' || tab === 'sent' ? tab : 'friends';

  return (
    <FriendsHub
      activeTab={activeTab}
      onTabChange={(next) => setParams(next === 'friends' ? {} : { tab: next })}
      onConversationOpen={(id) => navigate(`/messages/${id}`)}
    />
  );
}

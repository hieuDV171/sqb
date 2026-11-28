import { useNavigate, useParams } from 'react-router-dom';
import { ChatInbox } from '@/features/chat/components/ChatInbox';

export function MessagesPage() {
  const { conversationId } = useParams<{ conversationId?: string }>();
  const navigate = useNavigate();
  const parsedId = Number(conversationId);
  const activeConversationId = Number.isSafeInteger(parsedId) && parsedId > 0 ? parsedId : null;

  return (
    <div className="mx-auto flex h-[max(24rem,calc(100dvh-var(--app-header-height)-var(--app-mobile-nav-height)-4rem-env(safe-area-inset-bottom)))] max-w-7xl overflow-hidden rounded-2xl border border-border bg-card md:h-[max(24rem,calc(100dvh-var(--app-header-height)-3rem))] lg:h-[max(24rem,calc(100dvh-var(--app-header-height)-4rem))]">
      <ChatInbox
        activeConversationId={activeConversationId}
        onSelectConversation={(id) => navigate(`/messages/${id}`)}
        onBackToList={() => navigate('/messages')}
      />
    </div>
  );
}

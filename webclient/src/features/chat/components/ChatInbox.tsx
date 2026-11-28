import { useCallback, useState, useEffect } from 'react';
import { MessageSquare, Users, MessageSquarePlus } from 'lucide-react';
import { Button } from '@/components/ui/button';
import { useGroupInvitations } from '../hooks/useChat';
import { useChatStore } from '../stores/useChatStore';
import type { MessageDto } from '../types/chat.types';
import { ConversationList } from './ConversationList';
import { ChatWindow } from './ChatWindow';
import { HiddenChatPinModal } from './HiddenChatPinModal';
import { CreateGroupModal } from './CreateGroupModal';
import { NewDirectChatModal } from './NewDirectChatModal';
import { GroupMembersModal } from './GroupMembersModal';
import { GroupInvitationsModal } from './GroupInvitationsModal';
import { DeleteMessageModal } from './DeleteMessageModal';

interface ChatInboxProps {
  activeConversationId: number | null;
  onSelectConversation: (id: number) => void;
  onBackToList: () => void;
}

export function ChatInbox({ activeConversationId, onSelectConversation, onBackToList }: ChatInboxProps) {
  const setActiveConversationId = useChatStore((state) => state.setActiveConversationId);
  const selectedChatLocked = useChatStore((state) => activeConversationId !== null
    && !state.isPinUnlocked && state.hiddenConversationIds.includes(activeConversationId));

  // Modals state
  const [isPinModalOpen, setIsPinModalOpen] = useState(false);
  const [isNewDirectModalOpen, setIsNewDirectModalOpen] = useState(false);
  const [isCreateGroupModalOpen, setIsCreateGroupModalOpen] = useState(false);
  const [isGroupMembersModalOpen, setIsGroupMembersModalOpen] = useState(false);
  const [isGroupInvitationsOpen, setIsGroupInvitationsOpen] = useState(false);
  const groupInvitations = useGroupInvitations();
  const [deleteModalState, setDeleteModalState] = useState<{
    isOpen: boolean;
    message: MessageDto | null;
  }>({
    isOpen: false,
    message: null,
  });

  useEffect(() => {
    setActiveConversationId(activeConversationId);
    return () => setActiveConversationId(null);
  }, [activeConversationId, setActiveConversationId]);

  const closeConversationModals = useCallback(() => {
    setIsGroupMembersModalOpen(false);
    setDeleteModalState({ isOpen: false, message: null });
  }, []);

  return (
    <>
      {/* Cột trái: Danh sách hội thoại (Ẩn trên màn hình nhỏ nếu đang mở chat) */}
      <div
        className={`h-full min-h-0 w-full shrink-0 flex-col md:w-72 xl:w-96 ${
          activeConversationId ? 'hidden md:flex' : 'flex'
        }`}
      >
        <ConversationList
          onSelectConversation={onSelectConversation}
          onOpenNewDirectModal={() => setIsNewDirectModalOpen(true)}
          onOpenCreateGroupModal={() => setIsCreateGroupModalOpen(true)}
          onOpenPinModal={() => setIsPinModalOpen(true)}
          onCloseConversation={onBackToList}
          onOpenGroupInvitations={() => {
            setIsGroupInvitationsOpen(true);
            void groupInvitations.refetch();
          }}
          hasGroupInvitations={Boolean(groupInvitations.data?.pages[0]?.items.length)}
        />
      </div>

      {/* Cột phải: Cửa sổ Chat thời gian thực (Ẩn trên màn hình nhỏ nếu chưa chọn chat) */}
      <div
        className={`h-full min-h-0 min-w-0 flex-1 flex-col ${
          activeConversationId ? 'flex' : 'hidden md:flex'
        }`}
      >
        {activeConversationId ? (
          <ChatWindow
            key={activeConversationId}
            conversationId={activeConversationId}
            onBack={onBackToList}
            onUnlock={() => setIsPinModalOpen(true)}
            onOpenGroupMembers={() => setIsGroupMembersModalOpen(true)}
            onOpenDeleteModal={(msg) => setDeleteModalState({ isOpen: true, message: msg })}
            onMembershipLost={closeConversationModals}
          />
        ) : (
          <div className="flex-1 flex flex-col items-center justify-center p-5 text-center bg-surface-subtle">
            <div className="mb-4 grid size-16 place-items-center rounded-2xl bg-academic-soft text-academic">
              <MessageSquare className="w-8 h-8" />
            </div>

            <h3 className="text-xl font-bold text-foreground">
              Chọn một cuộc trò chuyện
            </h3>
            <p className="text-sm text-muted-foreground max-w-sm mt-1 mb-6">
              Mở hội thoại trong hộp thư hoặc bắt đầu trao đổi mới.
            </p>

            <div className="flex flex-wrap justify-center gap-2">
              <Button
                type="button"
                onClick={() => setIsNewDirectModalOpen(true)}
                className="min-h-11"
              >
                <MessageSquarePlus className="w-4 h-4" />
                Nhắn tin 1-1
              </Button>

              <Button variant="outline"
                type="button"
                onClick={() => setIsCreateGroupModalOpen(true)}
                className="min-h-11"
              >
                <Users className="w-4 h-4" />
                Tạo nhóm học tập
              </Button>
            </div>
          </div>
        )}
      </div>

      {/* Modals */}
      {isGroupInvitationsOpen && (
        <GroupInvitationsModal
          invitations={groupInvitations}
          onClose={() => setIsGroupInvitationsOpen(false)}
          onJoined={onSelectConversation}
        />
      )}
      <HiddenChatPinModal
        isOpen={isPinModalOpen}
        onClose={() => setIsPinModalOpen(false)}
      />

      <CreateGroupModal
        isOpen={isCreateGroupModalOpen}
        onClose={() => setIsCreateGroupModalOpen(false)}
        onCreated={onSelectConversation}
      />

      <NewDirectChatModal
        isOpen={isNewDirectModalOpen}
        onClose={() => setIsNewDirectModalOpen(false)}
        onCreated={onSelectConversation}
      />

      {activeConversationId && !selectedChatLocked && (
        <GroupMembersModal
          conversationId={activeConversationId}
          isOpen={isGroupMembersModalOpen}
          onClose={() => setIsGroupMembersModalOpen(false)}
        />
      )}

      {activeConversationId && !selectedChatLocked && (
        <DeleteMessageModal
          conversationId={activeConversationId}
          isOpen={deleteModalState.isOpen}
          message={deleteModalState.message}
          onClose={() => setDeleteModalState({ isOpen: false, message: null })}
        />
      )}
    </>
  );
}

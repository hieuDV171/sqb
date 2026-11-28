const messageHistoryKey = 'messages';

export const CHAT_QUERY_KEYS = {
  conversations: ['conversations'] as const,
  hiddenConversations: ['conversations', 'hidden'] as const,
  groupMembers: (conversationId: number) => ['conversations', conversationId, 'members'] as const,
  groupCandidates: ['group-candidates'] as const,
  groupInvitations: ['group-invitations'] as const,
  allMessages: [messageHistoryKey] as const,
  messages: (conversationId: number) => [messageHistoryKey, conversationId] as const,
};

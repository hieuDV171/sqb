package com.frozenheart.backend.modules.conversation.listener;

import com.frozenheart.backend.modules.conversation.dto.ws.WsGroupDetailsChangedDto;
import com.frozenheart.backend.modules.conversation.dto.ws.WsGroupMemberRemovedDto;
import com.frozenheart.backend.modules.conversation.dto.ws.WsGroupMembersAddedDto;
import com.frozenheart.backend.modules.conversation.dto.ws.WsGroupRolesChangedDto;
import com.frozenheart.backend.modules.conversation.dto.ws.WsMessageRevokedDto;
import com.frozenheart.backend.modules.conversation.service.ChatRealtimePublisher;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@RequiredArgsConstructor
public class ChatRealtimeListener {
    private final ChatRealtimePublisher publisher;

    @TransactionalEventListener
    public void publishRevocation(WsMessageRevokedDto event) {
        publisher.publishRevocation(event);
    }

    @TransactionalEventListener
    public void publishGroupRolesChanged(WsGroupRolesChangedDto event) {
        publisher.publishGroupRolesChanged(event);
    }

    @TransactionalEventListener
    public void publishGroupMembersAdded(WsGroupMembersAddedDto event) {
        publisher.publishGroupMembersAdded(event);
    }

    @TransactionalEventListener
    public void publishGroupDetailsChanged(WsGroupDetailsChangedDto event) {
        publisher.publishGroupDetailsChanged(event);
    }

    @TransactionalEventListener
    public void publishGroupMemberRemoved(WsGroupMemberRemovedDto event) {
        publisher.publishGroupMemberRemoved(event);
    }
}

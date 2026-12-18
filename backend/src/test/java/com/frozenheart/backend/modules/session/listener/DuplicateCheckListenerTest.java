package com.frozenheart.backend.modules.session.listener;

import com.frozenheart.backend.modules.session.service.DuplicateCheckRequested;
import com.frozenheart.backend.modules.session.service.DuplicateDetectionService;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.event.TransactionalEventListenerFactory;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

import static org.mockito.Mockito.*;

class DuplicateCheckListenerTest {
    @Test
    void startsOneCheckOnlyAfterCommitAndNoneOnRollback() {
        var checks = mock(DuplicateDetectionService.class);
        var tx = new TransactionTemplate(new AbstractPlatformTransactionManager() {
            protected Object doGetTransaction() { return new Object(); }
            protected void doBegin(Object transaction, TransactionDefinition definition) {}
            protected void doCommit(DefaultTransactionStatus status) {}
            protected void doRollback(DefaultTransactionStatus status) {}
        });
        try (var context = new AnnotationConfigApplicationContext()) {
            context.registerBean(DuplicateDetectionService.class, () -> checks);
            context.register(TransactionalEventListenerFactory.class, DuplicateCheckListener.class);
            context.refresh();
            context.publishEvent(new DuplicateCheckRequested(1L));
            tx.executeWithoutResult(status -> {
                context.publishEvent(new DuplicateCheckRequested(2L));
                status.setRollbackOnly();
            });
            tx.executeWithoutResult(status -> {
                context.publishEvent(new DuplicateCheckRequested(3L));
                verifyNoInteractions(checks);
            });
            verify(checks).asyncCheckDuplicates(3L);
            verifyNoMoreInteractions(checks);
        }
    }
}

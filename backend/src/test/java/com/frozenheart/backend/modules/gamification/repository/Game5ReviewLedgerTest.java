package com.frozenheart.backend.modules.gamification.repository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

class Game5ReviewLedgerTest {
    @Test
    @EnabledIfEnvironmentVariable(named = "SQB_TEST_POSTGRES", matches = "jdbc:postgresql://127[.]0[.]0[.]1:.*")
    void concurrentReviewsSerializeAcrossReportersAndRetries() throws Exception {
        var ds = new DriverManagerDataSource(System.getenv("SQB_TEST_POSTGRES"));
        var db = JdbcClient.create(ds);
        String schema = "test_game5_" + UUID.randomUUID().toString().replace("-", "");
        db.sql("CREATE SCHEMA " + schema).update();
        try {
            ds.setSchema(schema);
            db.sql("CREATE TABLE questions (id bigint PRIMARY KEY)").update();
            db.sql("INSERT INTO questions VALUES (8), (9)").update();
            db.sql("CREATE TABLE point_histories (target_type text, target_id bigint, user_id bigint, reason text)").update();
            var ledger = new Game5ReviewLedger(db);
            var tx = new TransactionTemplate(new DataSourceTransactionManager(ds));
            var start = new CyclicBarrier(4);
            try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
                var tasks = List.of(22L, 23L, 22L, 23L).stream().map(reporter -> pool.submit(() -> {
                    start.await(10, TimeUnit.SECONDS);
                    tx.executeWithoutResult(status -> {
                        var prior = ledger.lockAndRead(8, reporter);
                        if (prior.reporterRewarded()) return;
                        db.sql("INSERT INTO point_histories VALUES ('QUESTION',8,?,'GAME_5_REPORT_ERROR_APPROVED')")
                                .param(reporter).update();
                        if (!prior.questionProcessed()) {
                            db.sql("INSERT INTO point_histories VALUES ('QUESTION',8,11,'GAME_5_QUESTION_ERROR_PENALTY')")
                                    .update();
                        }
                    });
                    return true;
                })).toList();
                for (var task : tasks) assertTrue(task.get(20, TimeUnit.SECONDS));
            }
            assertEquals(List.of(11L, 22L, 23L),
                    db.sql("SELECT user_id FROM point_histories ORDER BY user_id").query(Long.class).list());
            tx.executeWithoutResult(status -> {
                assertEquals(new Game5ReviewLedger.State(true, true), ledger.lockAndRead(8, 22));
                assertEquals(new Game5ReviewLedger.State(false, true), ledger.lockAndRead(8, 24));
                assertEquals(new Game5ReviewLedger.State(false, false), ledger.lockAndRead(9, 22));
            });
        } finally {
            db.sql("DROP SCHEMA " + schema + " CASCADE").update();
        }
    }
}

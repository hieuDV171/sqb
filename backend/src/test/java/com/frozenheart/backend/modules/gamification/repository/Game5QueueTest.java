package com.frozenheart.backend.modules.gamification.repository;

import com.frozenheart.backend.core.entity.socialinteraction.QuestionErrorReport.Status;
import com.frozenheart.backend.modules.gamification.dto.Game5.Counts;
import com.frozenheart.backend.modules.session.repository.QuestionRepository;
import com.frozenheart.backend.modules.session.repository.QuestionErrorReportRepository;
import org.hibernate.boot.MetadataSources;
import org.hibernate.boot.registry.StandardServiceRegistryBuilder;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.data.jpa.repository.Query;
import org.springframework.orm.jpa.persistenceunit.PersistenceManagedTypesScanner;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class Game5QueueTest {
    @Test
    void hibernateValidatesReviewAndPracticeQueries() {
        var registry = new StandardServiceRegistryBuilder()
                .applySetting("hibernate.dialect", "org.hibernate.dialect.PostgreSQLDialect")
                .applySetting("hibernate.boot.allow_jdbc_metadata_access", "false")
                .build();
        try {
            var metadata = new MetadataSources(registry);
            new PersistenceManagedTypesScanner(new DefaultResourceLoader())
                    .scan("com.frozenheart.backend.core.entity")
                    .getManagedClassNames().forEach(metadata::addAnnotatedClassName);
            try (var factory = metadata.buildMetadata().buildSessionFactory();
                 var session = factory.openSession()) {
                for (var method : List.of(
                        QuestionRepository.class.getMethod("findForErrorReview", Long.class, Long.class),
                        QuestionRepository.class.getMethod("findReviewableDuplicateMatches", List.class, Long.class, Long.class),
                        QuestionRepository.class.getMethod("findByIdFetchSessionAndCourseClass", Long.class),
                        QuestionRepository.class.getMethod("findSearchPracticeTargets", List.class),
                        QuestionRepository.class.getMethod("findByIdForFeedback", Long.class),
                        QuestionErrorReportRepository.class.getMethod("findOwnReports", Long.class, List.class),
                        QuestionErrorReportRepository.class.getMethod("findAllForQuestion", Long.class))) {
                    var query = method.getAnnotation(Query.class).value();
                    assertDoesNotThrow(() -> session.createQuery(query, Object.class), method::toGenericString);
                }
            }
        } catch (NoSuchMethodException e) {
            fail(e);
        } finally {
            StandardServiceRegistryBuilder.destroy(registry);
        }
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "SQB_TEST_POSTGRES", matches = "jdbc:postgresql://127[.]0[.]0[.]1:.*")
    void scopesGroupsLegacyRewardsAndHistory() {
        var ds = new DriverManagerDataSource(System.getenv("SQB_TEST_POSTGRES"));
        var db = JdbcClient.create(ds);
        String schema = "game5_queue_" + UUID.randomUUID().toString().replace("-", "");
        db.sql("CREATE SCHEMA " + schema).update();
        try {
            ds.setSchema(schema);
            db.sql("""
                    CREATE TABLE subjects(id bigint primary key, name text, code text);
                    CREATE TABLE course_classes(id bigint primary key, subject_id bigint, class_code text, lecturer_id bigint);
                    CREATE TABLE sessions(id bigint primary key, course_class_id bigint, title text, session_code text, status text);
                    CREATE TABLE questions(id bigint primary key, content text, session_id bigint, status text, rejection_code text);
                    CREATE TABLE question_error_reports(rated_question_id bigint, user_id bigint, description text,
                        report_source varchar(24) NOT NULL DEFAULT 'GAME_5',
                        status text, created_at timestamptz default now(), updated_at timestamptz, reviewed_at timestamptz);
                    CREATE TABLE point_histories(target_id bigint, user_id bigint, reason text, target_type text);
                    INSERT INTO subjects VALUES (1, 'Cơ sở dữ liệu', 'IT');
                    INSERT INTO course_classes VALUES (10,1,'A',7),(11,1,'B',8);
                    INSERT INTO sessions VALUES (2,10,'SQL','A2','RESOLVED'),(3,11,'SQL','B3','RESOLVED');
                    INSERT INTO questions VALUES (21,'A',2,'REJECTED','ERROR_REPORT_CONFIRMED'),
                        (22,'B',2,'REJECTED','OTHER'),(23,'C',3,'APPROVED',null);
                    INSERT INTO question_error_reports(rated_question_id,user_id,description,status) VALUES
                        (21,41,'one',null),(21,42,'two','PENDING'),(21,43,'three',null),(21,44,'four','REJECTED'),
                        (22,45,'five',null),(23,46,'six','PENDING');
                    INSERT INTO point_histories VALUES (21,43,'GAME_5_REPORT_ERROR_APPROVED','QUESTION');
                    """).update();
            var queue = new Game5Queue(db);
            assertEquals(new Counts(2,1,1), queue.counts(7L));
            assertEquals(new Counts(3,1,1), queue.counts(null));
            db.sql("""
                    INSERT INTO question_error_reports(rated_question_id,user_id,description,status,report_source) VALUES
                    (23,47,'review','PENDING','ANSWER_CONFLICT'), (23,48,'ok','CONFIRMED','ANSWER_CONFLICT'),
                    (23,49,'no','REJECTED','ANSWER_CONFLICT')
                    """).update();
            assertEquals(new Counts(2,1,1), queue.counts(8L));
            assertEquals(2, queue.groups(8L, Status.PENDING, null, "", 0).items().getFirst().reportCount());
            var groups = queue.groups(7L, Status.PENDING, null, "sql", 0);
            assertEquals(1, groups.items().size());
            var group = groups.items().getFirst();
            assertTrue(group.confirmedError());
            assertEquals(2, group.reportCount());
            assertNotNull(group.lastActivity());
            assertTrue(queue.groups(7L, Status.PENDING, 11L, "", 0).items().isEmpty());
            assertEquals(21L, queue.groups(7L, Status.CONFIRMED, null, "", 0).items().getFirst().questionId());
            assertEquals("one", queue.mine(41, 0).items().getFirst().description());
            assertFalse(queue.mine(41, 0).items().getFirst().reviewed());
            assertTrue(queue.mine(43, 0).items().getFirst().reviewed());
            assertTrue(queue.mine(44, 0).items().getFirst().reviewed());
            // Staff requests have a separate moderation origin, even in the same queue.
            assertTrue(queue.mine(47, 0).items().isEmpty());
            assertTrue(queue.mine(48, 0).items().isEmpty());
            assertTrue(queue.mine(49, 0).items().isEmpty());
            assertTrue(queue.mine(50, 0).items().isEmpty());
        } finally {
            db.sql("DROP SCHEMA " + schema + " CASCADE").update();
        }
    }
}

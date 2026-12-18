package com.frozenheart.backend.architecture;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Controller;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.bind.annotation.RestController;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LayerBoundaryTest {
    private static final String ROOT = "com.frozenheart.backend";
    private static final String MODULES = ROOT + ".modules..";
    private static final String[] ENTRIES = {
            MODULES + "controller..", MODULES + "scheduler..",
            MODULES + "job..", MODULES + "listener.."
    };
    private static final String[] DATA_ACCESS = {
            ROOT + ".persistence..", ROOT + ".infrastructure..",
            "org.springframework.data.repository..", "org.springframework.data.jpa.repository..",
            "org.springframework.data.redis..", "org.springframework.jdbc..", "java.sql..",
            "javax.sql..", "org.redisson..", "io.minio..", "co.elastic.clients..",
            "org.elasticsearch.client..", "org.springframework.web.client..",
            "java.net.http..", "com.google.firebase.messaging.."
    };
    private static JavaClasses production;

    @BeforeAll
    static void importApplication() {
        production = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages(ROOT);
        assertFalse(production.isEmpty());
    }

    @AfterAll
    static void releaseClasses() {
        production = null;
    }

    @Test
    void entryPointsCannotBypassServices() {
        // Identify annotated entry points even if they are placed outside the expected packages.
        var entry = new DescribedPredicate<JavaClass>("application entry points") {
            @Override
            public boolean test(JavaClass type) {
                return type.isAnnotatedWith(Controller.class) || type.isAnnotatedWith(RestController.class)
                        || type.isAssignableTo(CommandLineRunner.class) || type.isAssignableTo(ApplicationRunner.class)
                        || type.getMethods().stream().anyMatch(method -> method.isAnnotatedWith(Scheduled.class)
                        || method.isAnnotatedWith(EventListener.class)
                        || method.isAnnotatedWith(TransactionalEventListener.class));
            }
        };
        noClasses().that().resideInAnyPackage(ENTRIES).or(entry)
                .should().dependOnClassesThat().resideInAnyPackage(DATA_ACCESS)
                .orShould().dependOnClassesThat().haveFullyQualifiedName("jakarta.persistence.EntityManager")
                .check(production);
    }

    @Test
    void schedulingBelongsToDedicatedEntryPoints() {
        methods().that().areAnnotatedWith(Scheduled.class)
                .should().beDeclaredInClassesThat().resideInAnyPackage(MODULES + "scheduler..", MODULES + "job..")
                .check(production);
    }

    @Test
    void businessCodeDoesNotDependOnEntryPoints() {
        noClasses().that().resideInAnyPackage(MODULES + "service..", MODULES + "evaluator..", ROOT + ".shared..")
                .should().dependOnClassesThat().resideInAnyPackage(ENTRIES)
                .orShould().dependOnClassesThat().resideInAPackage(ROOT + ".bootstrap..")
                .check(production);
    }

    @Test
    void otherModulesUseServiceContracts() {
        String prefix = ROOT + ".modules.";
        var violations = production.stream()
                .filter(type -> type.getPackageName().startsWith(prefix))
                .flatMap(type -> type.getDirectDependenciesFromSelf().stream())
                .filter(dependency -> {
                    JavaClass target = dependency.getTargetClass();
                    String origin = dependency.getOriginClass().getPackageName();
                    String module = origin.substring(prefix.length()).split("\\.", 2)[0];
                    return target.getPackageName().startsWith(prefix)
                            && !target.getPackageName().startsWith(prefix + module + ".")
                            && target.getPackageName().contains(".service")
                            && !target.isInterface()
                            && (target.isAnnotatedWith(Service.class) || target.isAnnotatedWith(Component.class));
                })
                .map(dependency -> dependency.getDescription())
                .sorted().toList();
        assertTrue(violations.isEmpty(), () -> String.join("\n", violations));
    }

    @Test
    void dataAccessAndCoreHaveNoUpwardDependencies() {
        noClasses().that().resideInAnyPackage(ROOT + ".persistence..", ROOT + ".infrastructure..", ROOT + ".core..")
                .should().dependOnClassesThat().resideInAnyPackage(MODULES, ROOT + ".shared..", ROOT + ".bootstrap..")
                .check(production);
        noClasses().that().resideInAPackage(ROOT + ".core..")
                .should().dependOnClassesThat().resideInAnyPackage(ROOT + ".persistence..", ROOT + ".infrastructure..")
                .check(production);
    }
}

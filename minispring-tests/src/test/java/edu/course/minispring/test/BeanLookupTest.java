package edu.course.minispring.test;

import edu.course.minispring.DefaultMiniApplicationContext;
import edu.course.minispring.ScopeType;
import edu.course.minispring.annotation.Init;
import edu.course.minispring.annotation.Qualifier;
import edu.course.minispring.exception.AmbiguousBeanException;
import edu.course.minispring.exception.BeanException;
import edu.course.minispring.exception.BeanNotFoundException;
import edu.course.minispring.exception.CircularDependencyException;
import edu.course.minispring.exception.ContainerStateException;
import edu.course.minispring.exception.DuplicateBeanDefinitionException;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class BeanLookupTest {
    @Test
    void t01LooksUpByExactNameAndAssignableInterface() {
        try (var context = new DefaultMiniApplicationContext()) {
            context.register("primary", PrimaryService.class, ScopeType.SINGLETON);

            assertThrows(ContainerStateException.class, () -> context.getBean("primary"));
            context.start();

            assertSame(context.getBean("primary"), context.getBean(Service.class));
            assertEquals("primary", context.getBean(Service.class).label());

            var missing = assertThrows(BeanNotFoundException.class, () -> context.getBean("Primary"));
            assertTrue(missing.getMessage().contains("Primary"));
            assertThrows(ContainerStateException.class,
                    () -> context.register("late", SecondaryService.class, ScopeType.SINGLETON));
        }
    }

    @Test
    void t02CreatesAndInitializesSingletonOnceOnDemand() {
        CountedBean.constructions = 0;
        try (var context = new DefaultMiniApplicationContext()) {
            context.register("counted", CountedBean.class, ScopeType.SINGLETON);
            assertEquals(0, CountedBean.constructions);
            context.start();
            assertEquals(0, CountedBean.constructions);

            var first = context.getBean(CountedBean.class);
            assertSame(first, context.getBean("counted"));
            assertEquals(1, CountedBean.constructions);
            assertEquals(1, first.initializations);
        }
    }

    @Test
    void t02RetriesFailedInitializationWithoutCachingFailedTarget() {
        RetryableBean.initializationAttempts = 0;
        RetryableBean.constructions = 0;
        try (var context = new DefaultMiniApplicationContext()) {
            context.register("retryable", RetryableBean.class, ScopeType.SINGLETON);
            context.start();

            assertThrows(BeanException.class, () -> context.getBean("retryable"));
            var recovered = context.getBean(RetryableBean.class);

            assertSame(recovered, context.getBean("retryable"));
            assertEquals(2, RetryableBean.initializationAttempts);
            assertEquals(2, RetryableBean.constructions);
        }
    }

    @Test
    void t03CreatesAndInitializesEachPrototype() {
        try (var context = new DefaultMiniApplicationContext()) {
            context.register("counted", CountedBean.class, ScopeType.PROTOTYPE);
            context.start();

            var first = context.getBean(CountedBean.class);
            var second = assertInstanceOf(CountedBean.class, context.getBean("counted"));
            assertNotSame(first, second);
            assertEquals(1, first.initializations);
            assertEquals(1, second.initializations);
        }
    }

    @Test
    void t04InjectsAndReusesRegisteredSingletonDependency() {
        try (var context = new DefaultMiniApplicationContext()) {
            context.register("primary", PrimaryService.class, ScopeType.SINGLETON);
            context.register("consumer", ServiceConsumer.class, ScopeType.PROTOTYPE);
            context.start();

            var first = context.getBean(ServiceConsumer.class);
            var second = context.getBean(ServiceConsumer.class);
            assertNotSame(first, second);
            assertSame(first.service, second.service);
            assertSame(first.service, context.getBean(Service.class));
        }
    }

    @Test
    void t04ReportsMissingDependencyThroughRegisteredDefinitions() {
        try (var context = new DefaultMiniApplicationContext()) {
            context.register("consumer", NeedsConcreteDependency.class, ScopeType.SINGLETON);
            context.start();

            var missing = assertThrows(BeanNotFoundException.class,
                    () -> context.getBean(NeedsConcreteDependency.class));
            assertTrue(missing.getMessage().contains("PrimaryService"));
        }
    }

    @Test
    void t05ReportsAllAmbiguousCandidatesForLookupAndInjection() {
        try (var context = new DefaultMiniApplicationContext()) {
            context.register("primary", PrimaryService.class, ScopeType.SINGLETON);
            context.register("secondary", SecondaryService.class, ScopeType.SINGLETON);
            context.register("consumer", ServiceConsumer.class, ScopeType.SINGLETON);
            context.start();

            var lookupError = assertThrows(AmbiguousBeanException.class, () -> context.getBean(Service.class));
            var injectionError = assertThrows(AmbiguousBeanException.class, () -> context.getBean("consumer"));
            for (var error : List.of(lookupError, injectionError)) {
                assertTrue(error.getMessage().contains("primary"));
                assertTrue(error.getMessage().contains("secondary"));
            }
        }
    }

    @Test
    void t06ResolvesQualifierAndReportsMissingOrIncompatibleNames() {
        try (var context = new DefaultMiniApplicationContext()) {
            context.register("primary", PrimaryService.class, ScopeType.SINGLETON);
            context.register("secondary", SecondaryService.class, ScopeType.SINGLETON);
            context.register("unrelated", CountedBean.class, ScopeType.SINGLETON);
            context.register("qualified", QualifiedConsumer.class, ScopeType.SINGLETON);
            context.register("unknownName", UnknownQualifierConsumer.class, ScopeType.SINGLETON);
            context.register("wrongType", WrongQualifierConsumer.class, ScopeType.SINGLETON);
            context.start();

            assertSame(context.getBean("secondary"), context.getBean(QualifiedConsumer.class).service);
            var missing = assertThrows(BeanNotFoundException.class, () -> context.getBean("unknownName"));
            assertTrue(missing.getMessage().contains("missing"));
            var incompatible = assertThrows(BeanException.class, () -> context.getBean("wrongType"));
            assertTrue(incompatible.getMessage().contains("unrelated"));
            assertTrue(incompatible.getMessage().contains("Service"));
            assertNotSame(missing.getClass(), incompatible.getClass());
        }
    }

    @Test
    void t07ReportsFullCycleAndClearsCreationPathOnFailure() {
        try (var context = new DefaultMiniApplicationContext()) {
            context.register("A", CycleA.class, ScopeType.SINGLETON);
            context.register("B", CycleB.class, ScopeType.SINGLETON);
            context.register("independent", PrimaryService.class, ScopeType.SINGLETON);
            context.start();

            var first = assertThrows(CircularDependencyException.class, () -> context.getBean("A"));
            assertTrue(first.getMessage().contains("A → B → A"));

            var second = assertThrows(CircularDependencyException.class, () -> context.getBean("B"));
            assertTrue(second.getMessage().contains("B → A → B"));
            assertEquals("primary", context.getBean(Service.class).label());
        }
    }

    @Test
    void e01RejectsDuplicateRegistrationWithoutReplacingDefinition() {
        try (var context = new DefaultMiniApplicationContext()) {
            context.register("service", PrimaryService.class, ScopeType.SINGLETON);

            var duplicate = assertThrows(DuplicateBeanDefinitionException.class,
                    () -> context.register("service", SecondaryService.class, ScopeType.PROTOTYPE));
            assertTrue(duplicate.getMessage().contains("service"));

            context.start();
            assertInstanceOf(PrimaryService.class, context.getBean("service"));
            assertSame(context.getBean("service"), context.getBean("service"));
        }
    }

    @Test
    void e02RejectsBothLookupOverloadsAfterClosing() {
        try (var context = new DefaultMiniApplicationContext()) {
            context.register("service", PrimaryService.class, ScopeType.SINGLETON);
            context.start();
            context.close();

            var named = assertThrows(ContainerStateException.class, () -> context.getBean("service"));
            var typed = assertThrows(ContainerStateException.class, () -> context.getBean(Service.class));
            assertTrue(named.getMessage().contains("service"));
            assertTrue(typed.getMessage().contains("Service"));
            assertTrue(named.getMessage().contains("CLOSED"));
            assertTrue(typed.getMessage().contains("CLOSED"));
        }
    }

    public interface Service {
        String label();
    }

    public static final class PrimaryService implements Service {
        @Override
        public String label() {
            return "primary";
        }
    }

    public static final class SecondaryService implements Service {
        @Override
        public String label() {
            return "secondary";
        }
    }

    public static final class CountedBean {
        static int constructions;
        int initializations;

        public CountedBean() {
            constructions++;
        }

        @Init
        public void initialize() {
            initializations++;
        }
    }

    public static final class RetryableBean {
        static int constructions;
        static int initializationAttempts;

        public RetryableBean() {
            constructions++;
        }

        @Init
        public void initialize() {
            if (++initializationAttempts == 1) {
                throw new IllegalStateException("first initialization fails");
            }
        }
    }

    public static final class ServiceConsumer {
        final Service service;

        public ServiceConsumer(Service service) {
            this.service = service;
        }
    }

    public static final class NeedsConcreteDependency {
        public NeedsConcreteDependency(PrimaryService service) {
        }
    }

    public static final class QualifiedConsumer {
        final Service service;

        public QualifiedConsumer(@Qualifier("secondary") Service service) {
            this.service = service;
        }
    }

    public static final class UnknownQualifierConsumer {
        public UnknownQualifierConsumer(@Qualifier("missing") Service service) {
        }
    }

    public static final class WrongQualifierConsumer {
        public WrongQualifierConsumer(@Qualifier("unrelated") Service service) {
        }
    }

    public static final class CycleA {
        public CycleA(CycleB dependency) {
        }
    }

    public static final class CycleB {
        public CycleB(CycleA dependency) {
        }
    }
}

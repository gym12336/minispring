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

/** 检查容器怎样创建和查找对象、为对象准备依赖，以及遇到错误时如何提示。 */
public class BeanLookupTest {
    /**
     * T01 启动后，按名称 primary 和接口 Service 查找，应拿到同一个对象。
     * 名称区分大小写，改成 Primary 应查找失败。启动前取对象、启动后再注册也应被拒绝。
     */
    @Test
    void t01LooksUpByExactNameAndAssignableInterface() {
        try (var context = new DefaultMiniApplicationContext()) {
            context.register("primary", PrimaryService.class, ScopeType.SINGLETON);

            // assertThrows 表示这里预期会报错，只有抛出指定类型的异常才算通过。
            assertThrows(ContainerStateException.class, () -> context.getBean("primary"));
            context.start();

            // assertSame 检查两次拿到的是否为同一个对象，assertEquals 检查返回的文字是否符合预期。
            assertSame(context.getBean("primary"), context.getBean(Service.class));
            assertEquals("primary", context.getBean(Service.class).label());

            var missing = assertThrows(BeanNotFoundException.class, () -> context.getBean("Primary"));
            assertTrue(missing.getMessage().contains("Primary"));
            assertThrows(ContainerStateException.class,
                    () -> context.register("late", SecondaryService.class, ScopeType.SINGLETON));
        }
    }

    /**
     * T02 注册和启动时都不创建单例。第一次获取时才创建并初始化，
     * 之后换一种方式查找也应拿到原来的对象，创建和初始化次数都保持为 1。
     */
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

    /**
     * T02 故意让单例第一次初始化失败。第二次获取时容器应重新创建对象，
     * 初始化成功后再获取，就应一直拿到第二次创建的对象。
     */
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

    /** T03 连续两次获取原型对象，应拿到两个不同的对象，每个对象都只初始化一次。 */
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

    /**
     * T04 创建两个不同的 ServiceConsumer，检查容器传给它们的 Service。
     * 因为服务注册为单例，两者应共用同一个服务，直接向容器获取也应拿到它。
     */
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

    /** T04 故意漏掉构造方法需要的 PrimaryService，创建对象时应报错并指出缺少哪个类。 */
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

    /**
     * T05 注册两个都符合 Service 接口的服务，故意不指定选哪一个。
     * 无论直接查找服务，还是让容器为构造方法选择服务，报错信息都应列出两个名称。
     */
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

    /**
     * T06 用 {@code @Qualifier} 指定 secondary，容器应把对应的服务传给构造方法。
     * 再分别指定不存在的名字和类型不匹配的对象，检查容器能否区分这两种错误。
     */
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

    /**
     * T07 让 A 和 B 互相依赖。从 A 开始取应提示 A → B → A，从 B 开始取应提示 B → A → B。
     * 每次失败后容器都应清除本次创建记录，其他独立服务仍能正常获取。
     */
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

    /** E01 故意用同一个名字注册另一种服务，应提示重名，原来注册的服务类型和单例设置都应保留。 */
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

    /** E02 关闭容器后再按名称和接口取对象，两次都应被拒绝，错误信息要说明想取什么以及容器已关闭。 */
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

    /** 两种服务共用的接口，便于测试只有一个或同时有多个服务可选的情况。 */
    public interface Service {
        /** 返回服务标识，方便核对实际拿到的是哪一种服务。 */
        String label();
    }

    /** 第一种服务，返回 primary。 */
    public static final class PrimaryService implements Service {
        @Override
        public String label() {
            return "primary";
        }
    }

    /** 第二种服务，返回 secondary，用来测试按名称选择服务。 */
    public static final class SecondaryService implements Service {
        @Override
        public String label() {
            return "secondary";
        }
    }

    /** constructions 统计总共创建了几个对象，initializations 只统计当前对象初始化了几次。 */
    public static final class CountedBean {
        static int constructions;
        int initializations;

        public CountedBean() {
            constructions++;
        }

        /** 每当容器调用初始化方法，就为当前对象记一次。 */
        @Init
        public void initialize() {
            initializations++;
        }
    }

    /** 分别记录创建和初始化的总次数，用来确认失败后容器是否重新创建了对象。 */
    public static final class RetryableBean {
        static int constructions;
        static int initializationAttempts;

        public RetryableBean() {
            constructions++;
        }

        /** 只在第一次尝试初始化时抛出异常，让下一次尝试可以成功。 */
        @Init
        public void initialize() {
            if (++initializationAttempts == 1) {
                throw new IllegalStateException("first initialization fails");
            }
        }
    }

    /** 保存容器传入的服务，让测试能直接比较两个对象是否共用同一个服务。 */
    public static final class ServiceConsumer {
        final Service service;

        public ServiceConsumer(Service service) {
            this.service = service;
        }
    }

    /** 构造方法明确要求 PrimaryService，用来检查容器对未注册依赖的提示。 */
    public static final class NeedsConcreteDependency {
        public NeedsConcreteDependency(PrimaryService service) {
        }
    }

    /** 明确要求名为 secondary 的服务，供测试核对容器是否选对。 */
    public static final class QualifiedConsumer {
        final Service service;

        public QualifiedConsumer(@Qualifier("secondary") Service service) {
            this.service = service;
        }
    }

    /** 故意指定测试中没有注册的名字 missing。 */
    public static final class UnknownQualifierConsumer {
        public UnknownQualifierConsumer(@Qualifier("missing") Service service) {
        }
    }

    /** 故意指定已经注册、却没有实现 Service 接口的 unrelated。 */
    public static final class WrongQualifierConsumer {
        public WrongQualifierConsumer(@Qualifier("unrelated") Service service) {
        }
    }

    /** 创建 A 需要先拿到 B。 */
    public static final class CycleA {
        public CycleA(CycleB dependency) {
        }
    }

    /** 创建 B 又需要先拿到 A，两个构造方法形成循环依赖。 */
    public static final class CycleB {
        public CycleB(CycleA dependency) {
        }
    }
}

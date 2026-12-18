package edu.course.minispring.test;

import edu.course.minispring.DefaultMiniApplicationContext;
import edu.course.minispring.ScopeType;
import edu.course.minispring.annotation.Destroy;
import edu.course.minispring.annotation.Init;
import edu.course.minispring.annotation.Monitored;
import edu.course.minispring.annotation.Qualifier;
import edu.course.minispring.exception.BeanException;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 通过一份按时间排列的记录，检查容器什么时候初始化对象、关闭时按什么顺序清理。 */
public class BeanLifecycleTest {
    /**
     * T08 服务依赖另一个对象，因此先初始化依赖，再初始化服务，关闭时顺序相反。
     * 连续关闭两次也只清理一次。每次获取都新建的原型对象和从未创建的单例都不应被清理。
     */
    @Test
    void t08ClosesInitializedSingletonTargetsInReverseOrderOnlyOnce() {
        try (var context = new DefaultMiniApplicationContext()) {
            context.register("service", LifecycleService.class, ScopeType.SINGLETON);
            context.register("dependency", LifecycleDependency.class, ScopeType.SINGLETON);
            context.register("trace", LifecycleTrace.class, ScopeType.SINGLETON);
            context.register("prototype", LifecyclePrototype.class, ScopeType.PROTOTYPE);
            context.register("unused", LifecycleDependency.class, ScopeType.SINGLETON);
            context.start();

            var trace = context.getBean(LifecycleTrace.class);
            assertTrue(trace.stages.isEmpty());
            var service = context.getBean(LifecycleOperations.class);
            // 即使外部拿到的是代理对象，实际服务的初始化和清理也都应正常执行。
            assertTrue(Proxy.isProxyClass(service.getClass()));
            assertSame(service, context.getBean("service"));
            assertNotSame(context.getBean("prototype"), context.getBean("prototype"));
            assertEquals(List.of("dependency:init", "service:init", "prototype:init", "prototype:init"),
                    trace.stages);

            context.close();
            context.close();
            assertEquals(List.of("dependency:init", "service:init", "prototype:init", "prototype:init",
                    "service:destroy", "dependency:destroy"), trace.stages);
        }
    }

    /**
     * T08 故意让第一个被清理的对象抛出异常。容器应继续清理剩下的对象，并向调用者报告失败。
     * 再次关闭时，清理记录应保持不变。
     */
    @Test
    void t08ContinuesDestroyingRemainingTargetsAfterCallbackFailure() {
        try (var context = new DefaultMiniApplicationContext()) {
            context.register("trace", LifecycleTrace.class, ScopeType.SINGLETON);
            context.register("dependency", LifecycleDependency.class, ScopeType.SINGLETON);
            context.register("failing", FailingDestroy.class, ScopeType.SINGLETON);
            context.start();

            var trace = context.getBean(LifecycleTrace.class);
            context.getBean("dependency");
            context.getBean("failing");

            assertThrows(BeanException.class, context::close);
            assertEquals(List.of("dependency:init", "failing:destroy", "dependency:destroy"), trace.stages);
            context.close();
            assertEquals(List.of("dependency:init", "failing:destroy", "dependency:destroy"), trace.stages);
        }
    }

    /** 所有测试对象共用这份记录，方便核对初始化和清理的先后顺序。 */
    public static final class LifecycleTrace {
        final List<String> stages = new ArrayList<>();
    }

    /** 通过这个接口获取带有方法监控的服务。 */
    public interface LifecycleOperations {
        /** 代表一次业务操作，本组测试只获取服务，不调用这个方法。 */
        void execute();
    }

    /** 服务指定使用名为 dependency 的依赖，确保同类型的 unused 始终没有被使用。 */
    public static final class LifecycleService implements LifecycleOperations {
        private final LifecycleTrace trace;

        public LifecycleService(@Qualifier("dependency") LifecycleDependency dependency) {
            this.trace = dependency.trace;
        }

        /** 记录服务的初始化，预期排在它的依赖之后。 */
        @Init
        public void initialize() {
            trace.stages.add("service:init");
        }

        /** 加上监控标记，让容器为这个服务创建代理对象。 */
        @Override
        @Monitored
        public void execute() {
            trace.stages.add("service:execute");
        }

        /** 记录服务的清理，预期排在它的依赖之前。 */
        @Destroy
        public void destroy() {
            trace.stages.add("service:destroy");
        }
    }

    /** 服务所需的依赖对象，和服务使用同一份记录。 */
    public static final class LifecycleDependency {
        final LifecycleTrace trace;

        public LifecycleDependency(LifecycleTrace trace) {
            this.trace = trace;
        }

        /** 记录容器何时初始化依赖。 */
        @Init
        public void initialize() {
            trace.stages.add("dependency:init");
        }

        /** 即使前一个对象清理失败，这条记录也应出现。 */
        @Destroy
        public void destroy() {
            trace.stages.add("dependency:destroy");
        }
    }

    /** 每次获取都会新建的原型对象，用来和容器统一清理的单例作比较。 */
    public static final class LifecyclePrototype {
        private final LifecycleTrace trace;

        public LifecyclePrototype(LifecycleTrace trace) {
            this.trace = trace;
        }

        /** 获取两次会创建两个对象，因此应看到两条初始化记录。 */
        @Init
        public void initialize() {
            trace.stages.add("prototype:init");
        }

        /** 容器关闭时不会自动清理原型对象，因此这条记录不应出现。 */
        @Destroy
        public void destroy() {
            trace.stages.add("prototype:destroy");
        }
    }

    /** 模拟清理过程中发生故障的单例。 */
    public static final class FailingDestroy {
        private final LifecycleTrace trace;

        public FailingDestroy(LifecycleTrace trace) {
            this.trace = trace;
        }

        /** 先记下本次清理，再抛出异常，方便判断容器是否跳过其他对象或重复清理。 */
        @Destroy
        public void destroy() {
            trace.stages.add("failing:destroy");
            throw new IllegalStateException("destroy failed");
        }
    }
}

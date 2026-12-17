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

public class BeanLifecycleTest {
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

    public static final class LifecycleTrace {
        final List<String> stages = new ArrayList<>();
    }

    public interface LifecycleOperations {
        void execute();
    }

    public static final class LifecycleService implements LifecycleOperations {
        private final LifecycleTrace trace;

        public LifecycleService(@Qualifier("dependency") LifecycleDependency dependency) {
            this.trace = dependency.trace;
        }

        @Init
        public void initialize() {
            trace.stages.add("service:init");
        }

        @Override
        @Monitored
        public void execute() {
            trace.stages.add("service:execute");
        }

        @Destroy
        public void destroy() {
            trace.stages.add("service:destroy");
        }
    }

    public static final class LifecycleDependency {
        final LifecycleTrace trace;

        public LifecycleDependency(LifecycleTrace trace) {
            this.trace = trace;
        }

        @Init
        public void initialize() {
            trace.stages.add("dependency:init");
        }

        @Destroy
        public void destroy() {
            trace.stages.add("dependency:destroy");
        }
    }

    public static final class LifecyclePrototype {
        private final LifecycleTrace trace;

        public LifecyclePrototype(LifecycleTrace trace) {
            this.trace = trace;
        }

        @Init
        public void initialize() {
            trace.stages.add("prototype:init");
        }

        @Destroy
        public void destroy() {
            trace.stages.add("prototype:destroy");
        }
    }

    public static final class FailingDestroy {
        private final LifecycleTrace trace;

        public FailingDestroy(LifecycleTrace trace) {
            this.trace = trace;
        }

        @Destroy
        public void destroy() {
            trace.stages.add("failing:destroy");
            throw new IllegalStateException("destroy failed");
        }
    }
}

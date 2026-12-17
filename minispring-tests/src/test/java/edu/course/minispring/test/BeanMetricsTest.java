package edu.course.minispring.test;

import edu.course.minispring.BeanAccessStats;
import edu.course.minispring.DefaultMiniApplicationContext;
import edu.course.minispring.ScopeType;
import edu.course.minispring.annotation.Monitored;
import edu.course.minispring.exception.BeanNotFoundException;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class BeanMetricsTest {
    @Test
    void t12CountsEachExternalRequestOnceAndKeepsSnapshotsImmutable() {
        try (var context = new DefaultMiniApplicationContext()) {
            context.register("dependency", Dependency.class, ScopeType.SINGLETON);
            context.start();
            assertStats(context.getBeanAccessStats(), 0, 0, 0);

            var first = context.getBean("dependency");
            var failure = assertThrows(BeanNotFoundException.class, () -> context.getBean("missing"));
            assertTrue(failure.getMessage().contains("missing"));
            var intermediate = context.getBeanAccessStats();
            assertStats(intermediate, 2, 1, 1);

            assertSame(first, context.getBean(Dependency.class));
            context.close();
            assertStats(context.getBeanAccessStats(), 3, 2, 1);
            assertStats(intermediate, 2, 1, 1);
        }
    }

    @Test
    void t13ExcludesRecursiveResolutionAndPreservesScopeAndProxy() {
        var stages = new ArrayList<String>();
        try (var context = new DefaultMiniApplicationContext(event -> stages.add(event.stage()))) {
            context.register("pipeline", Pipeline.class, ScopeType.SINGLETON);
            context.register("task", MonitoredTask.class, ScopeType.SINGLETON);
            context.register("dependency", Dependency.class, ScopeType.PROTOTYPE);
            context.start();

            var pipeline = context.getBean(Pipeline.class);
            assertStats(context.getBeanAccessStats(), 1, 1, 0);
            assertTrue(Proxy.isProxyClass(pipeline.task.getClass()));
            assertEquals("executed", pipeline.task.execute());
            assertEquals(List.of("log-enter", "timer-start", "timer-end", "log-exit"), stages);
            assertStats(context.getBeanAccessStats(), 1, 1, 0);

            assertSame(pipeline, context.getBean("pipeline"));
            assertSame(pipeline.task, context.getBean(Task.class));
            assertNotSame(pipeline.dependency, context.getBean(Dependency.class));
            assertStats(context.getBeanAccessStats(), 4, 4, 0);
        }
    }

    private static void assertStats(BeanAccessStats stats, long total, long successful, long failed) {
        assertEquals(total, stats.totalRequests());
        assertEquals(successful, stats.successfulRequests());
        assertEquals(failed, stats.failedRequests());
        assertEquals(stats.totalRequests(), stats.successfulRequests() + stats.failedRequests());
    }

    public interface Task {
        String execute();
    }

    public static final class MonitoredTask implements Task {
        private final Dependency dependency;

        public MonitoredTask(Dependency dependency) {
            this.dependency = dependency;
        }

        @Override
        @Monitored
        public String execute() {
            return dependency.execute();
        }
    }

    public static final class Dependency {
        String execute() {
            return "executed";
        }
    }

    public static final class Pipeline {
        final Task task;
        final Dependency dependency;

        public Pipeline(Task task, Dependency dependency) {
            this.task = task;
            this.dependency = dependency;
        }
    }
}

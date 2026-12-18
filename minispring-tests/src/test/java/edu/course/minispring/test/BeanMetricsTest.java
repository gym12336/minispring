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

/** 检查应用调用 getBean 获取对象时，容器能否正确统计请求总数、成功次数和失败次数。 */
public class BeanMetricsTest {
    /**
     * T12 连续获取三次对象，中间故意查找不存在的 missing，最终应有两次成功、一次失败。
     * 第二次请求后保存的统计结果应保持不变，关闭容器后也能读到最终统计。
     */
    @Test
    void t12CountsEachExternalRequestOnceAndKeepsSnapshotsImmutable() {
        try (var context = new DefaultMiniApplicationContext()) {
            context.register("dependency", Dependency.class, ScopeType.SINGLETON);
            context.start();
            assertStats(context.getBeanAccessStats(), 0, 0, 0);

            var first = context.getBean("dependency");
            // 这里预期查找失败。只有容器确实抛出了“找不到对象”的异常，这项检查才通过。
            var failure = assertThrows(BeanNotFoundException.class, () -> context.getBean("missing"));
            assertTrue(failure.getMessage().contains("missing"));
            var intermediate = context.getBeanAccessStats();
            assertStats(intermediate, 2, 1, 1);

            assertSame(first, context.getBean(Dependency.class));
            context.close();
            assertStats(context.getBeanAccessStats(), 3, 2, 1);
            // 重新查看前两次请求的统计，第三次请求不应改变已经保存的数字。
            assertStats(intermediate, 2, 1, 1);
        }
    }

    /**
     * T13 应用第一次获取 Pipeline 时，容器为它准备其他对象的过程不额外计数。
     * 执行任务会产生日志和计时，但请求数仍为 1。再主动取三次对象，总数才变成 4。
     */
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

            // Pipeline 和 Task 每次都应拿到原来的对象，Dependency 则每次都应拿到新对象。
            assertSame(pipeline, context.getBean("pipeline"));
            assertSame(pipeline.task, context.getBean(Task.class));
            assertNotSame(pipeline.dependency, context.getBean(Dependency.class));
            assertStats(context.getBeanAccessStats(), 4, 4, 0);
        }
    }

    /** 三个数字依次表示总次数、成功次数、失败次数，同时检查成功与失败之和是否等于总数。 */
    private static void assertStats(BeanAccessStats stats, long total, long successful, long failed) {
        assertEquals(total, stats.totalRequests());
        assertEquals(successful, stats.successfulRequests());
        assertEquals(failed, stats.failedRequests());
        assertEquals(stats.totalRequests(), stats.successfulRequests() + stats.failedRequests());
    }

    /** 让 Pipeline 能通过接口执行任务，便于检查框架是否保留了监控功能。 */
    public interface Task {
        /** 执行任务并返回结果，调用本身不增加 getBean 的次数。 */
        String execute();
    }

    /** 任务本身也需要一个 Dependency，用来模拟容器为一个对象逐层准备其他对象。 */
    public static final class MonitoredTask implements Task {
        private final Dependency dependency;

        public MonitoredTask(Dependency dependency) {
            this.dependency = dependency;
        }

        /** 执行一次受监控的任务，观察日志顺序和请求计数。 */
        @Override
        @Monitored
        public String execute() {
            return dependency.execute();
        }
    }

    /** T12 将它注册为单例，多次获取共用一个对象。T13 将它注册为原型，每次获取都新建一个。 */
    public static final class Dependency {
        /** 返回固定结果，让测试确认任务已执行到这里。 */
        String execute() {
            return "executed";
        }
    }

    /** 首次获取 Pipeline 时，构造它需要的 Task 和 Dependency 都由容器自动提供。 */
    public static final class Pipeline {
        final Task task;
        final Dependency dependency;

        public Pipeline(Task task, Dependency dependency) {
            this.task = task;
            this.dependency = dependency;
        }
    }
}

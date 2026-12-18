package edu.course.minispring.test;

import edu.course.minispring.AopEvent;
import edu.course.minispring.DefaultMiniApplicationContext;
import edu.course.minispring.ScopeType;
import edu.course.minispring.annotation.Monitored;
import edu.course.minispring.exception.BeanException;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 检查框架能否在业务方法执行前后自动记录日志和耗时。 */
public class AopProxyTest {
    // target 表示真正执行了业务方法。它应该夹在开始计时和结束计时之间。
    private static final List<String> EXPECTED_TRACE =
            List.of("log-enter", "timer-start", "target", "timer-end", "log-exit");

    /**
     * T09 连续调用两次带有 {@code @Monitored} 的问候方法，每次都应按顺序记录日志和计时，
     * 并且只执行一次问候。再调用没有这个标记的方法，应该能拿到结果，且没有监控记录。
     */
    @Test
    void t09RunsOrderedInterceptorsForEveryMonitoredCall() {
        var stages = new ArrayList<String>();
        var events = new ArrayList<AopEvent>();
        try (var context = new DefaultMiniApplicationContext(event -> {
            events.add(event);
            stages.add(event.stage());
        })) {
            registerOperations(context);
            context.start();
            var recorder = context.getBean(InvocationRecorder.class);
            recorder.trace = stages;
            var operations = context.getBean(Operations.class);
            assertTrue(Proxy.isProxyClass(operations.getClass()));

            assertEquals("hello Ada", operations.greet("Ada"));
            assertEquals(1, recorder.calls);
            assertEquals(EXPECTED_TRACE, stages);
            // events 只收集框架发出的四条记录，业务方法自己写入的 target 只出现在 stages 中。
            // 因此下标 2 对应 timer-end，这里检查它是否带有非负的耗时。
            var elapsed = events.get(2).elapsedNanos();
            assertNotNull(elapsed);
            assertTrue(elapsed >= 0);

            stages.clear();
            assertEquals("hello Lin", operations.greet("Lin"));
            assertEquals(2, recorder.calls);
            assertEquals(EXPECTED_TRACE, stages);

            stages.clear();
            assertEquals("plain", operations.unmonitored());
            assertTrue(stages.isEmpty());
            assertEquals(2, recorder.calls);
        }
    }

    /**
     * T10 故意让业务方法抛出异常。调用者应收到原来的异常，
     * 框架也应照常结束计时、记录退出，不能因为出错就漏掉这两步。
     */
    @Test
    void t10PropagatesOriginalThrowableAndRunsBothCleanupSteps() {
        var stages = new ArrayList<String>();
        try (var context = new DefaultMiniApplicationContext(event -> stages.add(event.stage()))) {
            registerOperations(context);
            context.start();
            var recorder = context.getBean(InvocationRecorder.class);
            recorder.trace = stages;
            var operations = context.getBean(Operations.class);

            var failure = assertThrows(IllegalStateException.class, operations::fail);

            // assertSame 检查两处拿到的是同一个异常对象，连重新创建的同类异常也不能通过。
            assertSame(recorder.failure, failure);
            assertEquals(1, recorder.calls);
            assertEquals(EXPECTED_TRACE, stages);
        }
    }

    /**
     * T11 检查容器交给其他对象的服务，和按接口直接获取的服务是否为同一个代理。
     * 通过它问候时，日志和计时仍应生效。按具体类 OperationsBean 获取时应报错。
     */
    @Test
    void t11InjectsExposedProxyThroughInterfaceAndRejectsConcreteLookup() {
        var stages = new ArrayList<String>();
        try (var context = new DefaultMiniApplicationContext(event -> stages.add(event.stage()))) {
            registerOperations(context);
            context.register("consumer", OperationConsumer.class, ScopeType.SINGLETON);
            context.start();
            var recorder = context.getBean(InvocationRecorder.class);
            recorder.trace = stages;
            var consumer = context.getBean(OperationConsumer.class);

            assertTrue(Proxy.isProxyClass(consumer.operations.getClass()));
            assertSame(context.getBean(Operations.class), consumer.operations);
            assertEquals("hello Lin", consumer.greet("Lin"));
            assertEquals(1, recorder.calls);
            assertEquals(EXPECTED_TRACE, stages);

            // 代理实现了 Operations 接口，但它并没有继承 OperationsBean。
            var incompatible = assertThrows(BeanException.class, () -> context.getBean(OperationsBean.class));
            assertTrue(incompatible.getMessage().contains("OperationsBean"));
        }
    }

    /** 注册示例服务和共用的记录器，让测试能看到业务方法实际执行了几次。 */
    private static void registerOperations(DefaultMiniApplicationContext context) {
        context.register("operations", OperationsBean.class, ScopeType.SINGLETON);
        context.register("recorder", InvocationRecorder.class, ScopeType.SINGLETON);
    }

    /** 用同一个接口对比正常返回、执行出错和不需要监控的三种情况。 */
    public interface Operations {
        /** 用于 T09 和 T11，检查问候成功时的执行顺序。 */
        String greet(String name);
        /** 用于 T10，检查业务出错后能否正常结束计时。 */
        void fail();
        /** 用于 T09，检查未标记的方法会不会被误记日志。 */
        String unmonitored();
    }

    /** 模拟业务服务，只有带 {@code @Monitored} 的方法需要框架自动记日志和计时。 */
    public static final class OperationsBean implements Operations {
        private final InvocationRecorder recorder;

        public OperationsBean(InvocationRecorder recorder) {
            this.recorder = recorder;
        }

        /** 返回问候语，便于核对传入的名字和返回值是否正确。 */
        @Override
        @Monitored
        public String greet(String name) {
            recorder.recordCall();
            return "hello " + name;
        }

        /** 抛出事先准备好的异常，方便测试核对调用者收到的异常。 */
        @Override
        @Monitored
        public void fail() {
            recorder.recordCall();
            throw recorder.failure;
        }

        /** 作为对照，直接返回结果，不触发监控。 */
        @Override
        public String unmonitored() {
            return "plain";
        }
    }

    /** 记录业务方法的调用次数和执行位置，并保存测试用的异常。 */
    public static final class InvocationRecorder {
        final IllegalStateException failure = new IllegalStateException("target failed");
        List<String> trace;
        int calls;

        /** 每次执行 greet 或 fail 时，都在日志和计时记录中插入一个 target 标记。 */
        void recordCall() {
            calls++;
            trace.add("target");
        }
    }

    /** 模拟一个需要使用问候服务的类，由容器在创建它时传入服务。 */
    public static final class OperationConsumer {
        final Operations operations;

        public OperationConsumer(Operations operations) {
            this.operations = operations;
        }

        /** 转交给容器提供的服务，检查间接调用时监控是否仍然生效。 */
        String greet(String name) {
            return operations.greet(name);
        }
    }
}

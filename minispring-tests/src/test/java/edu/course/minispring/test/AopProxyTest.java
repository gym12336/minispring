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

public class AopProxyTest {
    private static final List<String> EXPECTED_TRACE =
            List.of("log-enter", "timer-start", "target", "timer-end", "log-exit");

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

            assertSame(recorder.failure, failure);
            assertEquals(1, recorder.calls);
            assertEquals(EXPECTED_TRACE, stages);
        }
    }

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

            var incompatible = assertThrows(BeanException.class, () -> context.getBean(OperationsBean.class));
            assertTrue(incompatible.getMessage().contains("OperationsBean"));
        }
    }

    private static void registerOperations(DefaultMiniApplicationContext context) {
        context.register("operations", OperationsBean.class, ScopeType.SINGLETON);
        context.register("recorder", InvocationRecorder.class, ScopeType.SINGLETON);
    }

    public interface Operations {
        String greet(String name);
        void fail();
        String unmonitored();
    }

    public static final class OperationsBean implements Operations {
        private final InvocationRecorder recorder;

        public OperationsBean(InvocationRecorder recorder) {
            this.recorder = recorder;
        }

        @Override
        @Monitored
        public String greet(String name) {
            recorder.recordCall();
            return "hello " + name;
        }

        @Override
        @Monitored
        public void fail() {
            recorder.recordCall();
            throw recorder.failure;
        }

        @Override
        public String unmonitored() {
            return "plain";
        }
    }

    public static final class InvocationRecorder {
        final IllegalStateException failure = new IllegalStateException("target failed");
        List<String> trace;
        int calls;

        void recordCall() {
            calls++;
            trace.add("target");
        }
    }

    public static final class OperationConsumer {
        final Operations operations;

        public OperationConsumer(Operations operations) {
            this.operations = operations;
        }

        String greet(String name) {
            return operations.greet(name);
        }
    }
}

package edu.course.minispring;

import java.util.function.Consumer;

final class TimeInterceptor implements MethodInterceptor {
    private final Consumer<AopEvent> events;

    TimeInterceptor(Consumer<AopEvent> events) {
        this.events = events;
    }

    @Override
    public Object invoke(MethodInvocation invocation) throws Throwable {
        events.accept(new AopEvent("timer-start", invocation.methodName(), null));
        long start = System.nanoTime();
        try {
            return invocation.proceed();
        } finally {
            long elapsedNanos = System.nanoTime() - start;
            events.accept(new AopEvent("timer-end", invocation.methodName(), elapsedNanos));
        }
    }
}

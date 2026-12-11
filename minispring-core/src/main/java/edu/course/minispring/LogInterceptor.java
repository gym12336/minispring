package edu.course.minispring;

import java.util.function.Consumer;

final class LogInterceptor implements MethodInterceptor {
    private final Consumer<AopEvent> events;

    LogInterceptor(Consumer<AopEvent> events) {
        this.events = events;
    }

    @Override
    public Object invoke(MethodInvocation invocation) throws Throwable {
        events.accept(new AopEvent("log-enter", invocation.methodName(), null));
        try {
            return invocation.proceed();
        } finally {
            events.accept(new AopEvent("log-exit", invocation.methodName(), null));
        }
    }
}

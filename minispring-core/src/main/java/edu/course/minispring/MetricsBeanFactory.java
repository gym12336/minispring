package edu.course.minispring;

import java.util.function.Supplier;

/** Decorates the external lookup boundary. The delegate resolves its own dependencies. */
final class MetricsBeanFactory implements BeanFactory {
    private final BeanFactory delegate;
    private long successfulRequests;
    private long failedRequests;

    MetricsBeanFactory(BeanFactory delegate) {
        this.delegate = delegate;
    }

    @Override
    public Object getBean(String name) {
        return record(() -> delegate.getBean(name));
    }

    @Override
    public <T> T getBean(Class<T> type) {
        return record(() -> delegate.getBean(type));
    }

    BeanAccessStats snapshot() {
        return new BeanAccessStats(successfulRequests + failedRequests, successfulRequests, failedRequests);
    }

    private <T> T record(Supplier<T> request) {
        boolean succeeded = false;
        try {
            T result = request.get();
            succeeded = true;
            return result;
        } finally {
            if (succeeded) {
                successfulRequests++;
            } else {
                failedRequests++;
            }
        }
    }
}

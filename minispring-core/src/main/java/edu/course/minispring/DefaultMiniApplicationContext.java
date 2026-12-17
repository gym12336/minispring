package edu.course.minispring;

import java.util.Objects;
import java.util.function.Consumer;

public final class DefaultMiniApplicationContext implements MiniApplicationContext {
    private static final System.Logger LOGGER =
            System.getLogger(DefaultMiniApplicationContext.class.getName());

    private final DefaultBeanFactory beanFactory;
    private final MetricsBeanFactory measuredFactory;

    public DefaultMiniApplicationContext() {
        this(DefaultMiniApplicationContext::logEvent);
    }

    public DefaultMiniApplicationContext(Consumer<AopEvent> events) {
        beanFactory = new DefaultBeanFactory(new ProxyFactory(Objects.requireNonNull(events, "events")));
        measuredFactory = new MetricsBeanFactory(beanFactory);
    }

    @Override
    public void register(String name, Class<?> type, ScopeType scope) {
        beanFactory.register(name, type, scope);
    }

    @Override
    public void start() {
        beanFactory.start();
    }

    @Override
    public Object getBean(String name) {
        return measuredFactory.getBean(name);
    }

    @Override
    public <T> T getBean(Class<T> type) {
        return measuredFactory.getBean(type);
    }

    @Override
    public BeanAccessStats getBeanAccessStats() {
        return measuredFactory.snapshot();
    }

    @Override
    public void close() {
        beanFactory.close();
    }

    private static void logEvent(AopEvent event) {
        if (event.elapsedNanos() == null) {
            LOGGER.log(System.Logger.Level.INFO, "{0} {1}", event.stage(), event.method());
        } else {
            LOGGER.log(System.Logger.Level.INFO, "{0} {1} ({2} ns)",
                    event.stage(), event.method(), event.elapsedNanos());
        }
    }
}

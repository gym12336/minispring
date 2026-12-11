package edu.course.minispring;

import edu.course.minispring.annotation.Qualifier;
import edu.course.minispring.exception.BeanTypeMismatchException;
import edu.course.minispring.exception.ContainerStateException;

import java.lang.reflect.Parameter;
import java.util.Map;

final class DefaultBeanFactory implements BeanFactory {
    private enum State {
        NEW,
        RUNNING,
        CLOSED
    }

    private final BeanDefinitionRegistry registry = new BeanDefinitionRegistry();
    private final LifecycleManager lifecycle = new LifecycleManager();
    private final SingletonScope singletonScope = new SingletonScope();
    private final Map<ScopeType, Scope> scopes =
            Map.of(ScopeType.SINGLETON, singletonScope, ScopeType.PROTOTYPE, new PrototypeScope());

    private final BeanCreator beanCreator;
    private final BeanFactory unscopedFactory = new UnscopedBeanFactory();

    private State state = State.NEW;

    DefaultBeanFactory(ProxyFactory proxyFactory) {
        beanCreator = new BeanCreator(this, lifecycle, proxyFactory);
    }

    void register(String name, Class<?> type, ScopeType scope) {
        requireState(State.NEW, "register bean '" + name + "'");
        registry.register(name, type, scope);
    }

    void start() {
        requireState(State.NEW, "start");
        state = State.RUNNING;
    }

    @Override
    public Object getBean(String name) {
        requireState(State.RUNNING, "get bean '" + name + "'");
        return getScopedBean(registry.find(name));
    }

    @Override
    public <T> T getBean(Class<T> type) {
        requireState(State.RUNNING, "get bean of type " + type);
        BeanDefinition definition = registry.find(type);
        return castExposedBean(definition, type, getScopedBean(definition));
    }

    Object resolveDependency(Parameter parameter) {
        Class<?> type = parameter.getType();
        Qualifier qualifier = parameter.getAnnotation(Qualifier.class);
        BeanDefinition definition = qualifier == null ? registry.find(type) : registry.find(qualifier.value());
        if (!type.isAssignableFrom(definition.getType())) {
            throw new BeanTypeMismatchException("@Qualifier('" + qualifier.value() + "') selects "
                    + definition.getType().getTypeName() + ", which cannot be injected as " + type.getTypeName());
        }
        return castExposedBean(definition, type, getScopedBean(definition));
    }

    void close() {
        if (state == State.CLOSED) {
            return;
        }
        state = State.CLOSED;
        try {
            lifecycle.destroySingletons();
        } finally {
            singletonScope.clear();
            registry.clear();
        }
    }

    private Object getScopedBean(BeanDefinition definition) {
        Scope scope = scopes.get(definition.getScope());
        return scope.get(definition, unscopedFactory);
    }

    private <T> T castExposedBean(BeanDefinition definition, Class<T> type, Object bean) {
        if (!type.isInstance(bean)) {
            throw new BeanTypeMismatchException("Bean '" + definition.getName()
                    + "' is exposed as a JDK proxy of its interfaces and cannot be used as "
                    + type.getTypeName() + "; request a business interface");
        }
        return type.cast(bean);
    }

    private void requireState(State required, String operation) {
        if (state != required) {
            throw new ContainerStateException("Cannot " + operation + " in state " + state
                    + "; expected " + required);
        }
    }

    /** Creates the cache misses selected by a scope without reentering scoped lookup. */
    private final class UnscopedBeanFactory implements BeanFactory {
        @Override
        public Object getBean(String name) {
            return beanCreator.create(registry.find(name));
        }

        @Override
        public <T> T getBean(Class<T> type) {
            BeanDefinition definition = registry.find(type);
            return castExposedBean(definition, type, beanCreator.create(definition));
        }
    }
}

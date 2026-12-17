package edu.course.minispring;

import edu.course.minispring.annotation.Monitored;
import edu.course.minispring.exception.ProxyCreationException;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

final class ProxyFactory {
    private final List<MethodInterceptor> interceptors;

    ProxyFactory(Consumer<AopEvent> events) {
        interceptors = List.of(new LogInterceptor(events), new TimeInterceptor(events));
    }

    List<Class<?>> interfacesFor(BeanDefinition definition) {
        Class<?> type = definition.getType();
        boolean needsProxy = Arrays.stream(type.getMethods())
                .anyMatch(method -> !Modifier.isStatic(method.getModifiers())
                        && method.isAnnotationPresent(Monitored.class));
        if (!needsProxy) {
            return List.of();
        }

        Set<Class<?>> interfaces = new LinkedHashSet<>();
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            Collections.addAll(interfaces, current.getInterfaces());
        }
        if (interfaces.isEmpty()) {
            throw new ProxyCreationException("Bean '" + definition.getName()
                    + "' has a @Monitored method but no interface for a JDK proxy");
        }
        return List.copyOf(interfaces);
    }

    Object expose(BeanDefinition definition, Object target, List<Class<?>> interfaces) {
        if (interfaces.isEmpty()) {
            return target;
        }
        try {
            return Proxy.newProxyInstance(definition.getType().getClassLoader(), interfaces.toArray(Class<?>[]::new),
                    (proxy, method, args) -> invoke(proxy, target, method, args));
        } catch (IllegalArgumentException failure) {
            throw new ProxyCreationException("Cannot create a JDK proxy for bean '" + definition.getName() + "'",
                    failure);
        }
    }

    private Object invoke(Object proxy, Object target, Method interfaceMethod, Object[] arguments) throws Throwable {
        if (interfaceMethod.getDeclaringClass() == Object.class) {
            return switch (interfaceMethod.getName()) {
                case "equals" -> proxy == arguments[0];
                case "hashCode" -> System.identityHashCode(proxy);
                case "toString" -> target.toString();
                default -> throw new IllegalStateException("Unexpected Object method: " + interfaceMethod);
            };
        }
        Method implementation = target.getClass().getMethod(interfaceMethod.getName(),
                interfaceMethod.getParameterTypes());
        if (!implementation.isAnnotationPresent(Monitored.class)) {
            return MethodInvocation.invokeTarget(target, implementation, arguments);
        }
        return new MethodInvocation(interceptors, target, implementation, arguments).proceed();
    }
}

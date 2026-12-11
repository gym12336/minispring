package edu.course.minispring;

import edu.course.minispring.exception.BeanException;
import edu.course.minispring.exception.CircularDependencyException;
import edu.course.minispring.exception.InvalidBeanDefinitionException;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Parameter;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

final class BeanCreator {
    private final DefaultBeanFactory beanFactory;
    private final LifecycleManager lifecycle;
    private final ProxyFactory proxyFactory;
    private final Deque<String> creationPath = new ArrayDeque<>();

    BeanCreator(DefaultBeanFactory beanFactory, LifecycleManager lifecycle, ProxyFactory proxyFactory) {
        this.beanFactory = beanFactory;
        this.lifecycle = lifecycle;
        this.proxyFactory = proxyFactory;
    }

    Object create(BeanDefinition definition) {
        String name = definition.getName();
        if (creationPath.contains(name)) {
            String path = String.join(" → ", creationPath) + " → " + name;
            throw new CircularDependencyException("Circular dependency: " + path);
        }
        creationPath.addLast(name);
        try {
            Constructor<?> constructor = onlyPublicConstructor(definition);
            LifecycleManager.Callbacks callbacks = lifecycle.inspect(definition);
            List<Class<?>> proxyInterfaces = proxyFactory.interfacesFor(definition);
            Object target = construct(definition, constructor, resolveArguments(constructor));
            lifecycle.initialize(definition, target, callbacks);
            return proxyFactory.expose(definition, target, proxyInterfaces);
        } finally {
            creationPath.removeLast();
        }
    }

    private Constructor<?> onlyPublicConstructor(BeanDefinition definition) {
        Constructor<?>[] constructors = definition.getType().getConstructors();
        if (constructors.length != 1) {
            throw new InvalidBeanDefinitionException("Bean '" + definition.getName()
                    + "' requires exactly one public constructor; found " + constructors.length);
        }
        return constructors[0];
    }

    private Object[] resolveArguments(Constructor<?> constructor) {
        Parameter[] parameters = constructor.getParameters();
        Object[] arguments = new Object[parameters.length];
        for (int index = 0; index < parameters.length; index++) {
            arguments[index] = beanFactory.resolveDependency(parameters[index]);
        }
        return arguments;
    }

    private Object construct(BeanDefinition definition, Constructor<?> constructor, Object[] arguments) {
        try {
            if (!constructor.canAccess(null) && !constructor.trySetAccessible()) {
                throw new InvalidBeanDefinitionException("Constructor for bean '"
                        + definition.getName() + "' is inaccessible");
            }
            return constructor.newInstance(arguments);
        } catch (InvocationTargetException failure) {
            throw new BeanException("Constructor for bean '" + definition.getName() + "' threw an exception",
                    failure.getCause());
        } catch (ReflectiveOperationException failure) {
            throw new InvalidBeanDefinitionException("Cannot construct bean '" + definition.getName() + "'", failure);
        }
    }
}

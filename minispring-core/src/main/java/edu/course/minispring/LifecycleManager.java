package edu.course.minispring;

import edu.course.minispring.annotation.Destroy;
import edu.course.minispring.annotation.Init;
import edu.course.minispring.exception.BeanException;
import edu.course.minispring.exception.InvalidBeanDefinitionException;

import java.lang.annotation.Annotation;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayDeque;
import java.util.Deque;

final class LifecycleManager {
    record Callbacks(Method init, Method destroy) {
    }

    private record InitializedSingleton(BeanDefinition definition, Object target, Method destroy) {
    }

    private final Deque<InitializedSingleton> initializedSingletons = new ArrayDeque<>();

    Callbacks inspect(BeanDefinition definition) {
        return new Callbacks(findCallback(definition, Init.class), findCallback(definition, Destroy.class));
    }

    void initialize(BeanDefinition definition, Object target, Callbacks callbacks) {
        invokeCallback(definition, target, callbacks.init());
        if (definition.getScope() == ScopeType.SINGLETON) {
            initializedSingletons.addLast(new InitializedSingleton(definition, target, callbacks.destroy()));
        }
    }

    void destroySingletons() {
        BeanException aggregate = null;
        while (!initializedSingletons.isEmpty()) {
            InitializedSingleton singleton = initializedSingletons.removeLast();
            try {
                invokeCallback(singleton.definition(), singleton.target(), singleton.destroy());
            } catch (BeanException failure) {
                if (aggregate == null) {
                    aggregate = new BeanException("Failed to destroy one or more singleton beans");
                }
                aggregate.addSuppressed(failure);
            }
        }
        if (aggregate != null) {
            throw aggregate;
        }
    }

    private Method findCallback(BeanDefinition definition, Class<? extends Annotation> annotation) {
        Class<?> type = definition.getType();
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            for (Method method : current.getDeclaredMethods()) {
                if (hasCallbackAnnotation(method, annotation)) {
                    validateCallback(definition, annotation, method);
                }
            }
        }

        Method callback = null;
        for (Method method : type.getMethods()) {
            if (hasCallbackAnnotation(method, annotation)) {
                validateCallback(definition, annotation, method);
                if (callback != null) {
                    throw new InvalidBeanDefinitionException("Bean '" + definition.getName()
                            + "' has more than one @" + annotation.getSimpleName() + " method");
                }
                callback = method;
            }
        }
        return callback;
    }

    private boolean hasCallbackAnnotation(Method method, Class<? extends Annotation> annotation) {
        return !method.isSynthetic() && method.isAnnotationPresent(annotation);
    }

    private void validateCallback(BeanDefinition definition, Class<? extends Annotation> annotation, Method method) {
        int modifiers = method.getModifiers();
        if (!Modifier.isPublic(modifiers) || Modifier.isStatic(modifiers)
                || method.getParameterCount() != 0 || method.getReturnType() != void.class) {
            throw new InvalidBeanDefinitionException("Bean '" + definition.getName() + "' uses @"
                    + annotation.getSimpleName() + " on " + method.getName()
                    + "; expected a public void instance method with no parameters");
        }
    }

    private void invokeCallback(BeanDefinition definition, Object target, Method method) {
        if (method == null) {
            return;
        }
        String description = "Lifecycle method " + method.getName() + " for bean '" + definition.getName() + "'";
        try {
            if (!method.canAccess(target) && !method.trySetAccessible()) {
                throw new InvalidBeanDefinitionException(description + " is inaccessible");
            }
            method.invoke(target);
        } catch (InvocationTargetException failure) {
            throw new BeanException(description + " threw an exception", failure.getCause());
        } catch (ReflectiveOperationException failure) {
            throw new BeanException("Cannot invoke " + description, failure);
        }
    }
}

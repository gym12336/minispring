package edu.course.minispring;

import edu.course.minispring.exception.BeanException;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.List;

final class MethodInvocation {
    private final List<MethodInterceptor> interceptors;
    private final Object target;
    private final Method method;
    private final Object[] arguments;
    private int nextInterceptor;

    MethodInvocation(List<MethodInterceptor> interceptors, Object target, Method method, Object[] arguments) {
        this.interceptors = interceptors;
        this.target = target;
        this.method = method;
        this.arguments = arguments;
    }

    String methodName() {
        return method.getName();
    }

    Object proceed() throws Throwable {
        if (nextInterceptor < interceptors.size()) {
            return interceptors.get(nextInterceptor++).invoke(this);
        }
        return invokeTarget(target, method, arguments);
    }

    static Object invokeTarget(Object target, Method method, Object[] arguments) throws Throwable {
        try {
            if (!method.canAccess(target) && !method.trySetAccessible()) {
                throw new BeanException("Cannot access target method " + method);
            }
            return method.invoke(target, arguments);
        } catch (InvocationTargetException failure) {
            throw failure.getCause();
        } catch (IllegalAccessException failure) {
            throw new BeanException("Cannot invoke target method " + method, failure);
        }
    }
}

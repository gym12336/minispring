package edu.course.minispring;

interface MethodInterceptor {
    Object invoke(MethodInvocation invocation) throws Throwable;
}

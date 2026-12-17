package edu.course.minispring.exception;

public final class CircularDependencyException extends BeanException {
    public CircularDependencyException(String message) {
        super(message);
    }
}

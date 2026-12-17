package edu.course.minispring.exception;

public final class InvalidBeanDefinitionException extends BeanException {
    public InvalidBeanDefinitionException(String message) {
        super(message);
    }

    public InvalidBeanDefinitionException(String message, Throwable cause) {
        super(message, cause);
    }
}

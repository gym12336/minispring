package edu.course.minispring.exception;

public final class DuplicateBeanDefinitionException extends BeanException {
    public DuplicateBeanDefinitionException(String message) {
        super(message);
    }
}

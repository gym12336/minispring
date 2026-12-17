package edu.course.minispring.exception;

public final class ProxyCreationException extends BeanException {
    public ProxyCreationException(String message) {
        super(message);
    }

    public ProxyCreationException(String message, Throwable cause) {
        super(message, cause);
    }
}

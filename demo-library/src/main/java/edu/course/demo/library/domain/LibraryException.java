package edu.course.demo.library.domain;

/**
 * 领域异常基类。通知失败、图书不存在等都从这里派生，
 * 便于上层统一处理，也便于测试断言异常族。
 */
public class LibraryException extends RuntimeException {

    public LibraryException(String message) {
        super(message);
    }

    public LibraryException(String message, Throwable cause) {
        super(message, cause);
    }
}

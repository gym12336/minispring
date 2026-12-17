package edu.course.demo.library.domain;

/**
 * 一次借阅请求。领域数据对象，由业务代码直接 new，不注册为 Bean。
 */
public record BorrowRequest(String userId, BorrowerRole role, String bookId) {

    public BorrowRequest {
        if (userId == null || userId.isBlank()) {
            throw new IllegalArgumentException("userId 不能为空");
        }
        if (role == null) {
            throw new IllegalArgumentException("role 不能为空");
        }
        if (bookId == null || bookId.isBlank()) {
            throw new IllegalArgumentException("bookId 不能为空");
        }
    }
}

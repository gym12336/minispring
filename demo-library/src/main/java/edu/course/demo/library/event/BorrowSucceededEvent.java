package edu.course.demo.library.event;

/**
 * 借阅成功事件。任务书 B06：每次成功借阅同步发布一次。
 * 失败（被拒绝）不发布事件。
 */
public record BorrowSucceededEvent(String userId, String bookId, int days) {
}

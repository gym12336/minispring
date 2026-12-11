package edu.course.demo.library.event;

/**
 * 借阅成功事件。任务书 B06：每次成功借阅同步发布一次；失败（被拒绝）不发布。
 *
 * @param userId    借阅者标识，也是通知的接收者
 * @param bookId    图书标识
 * @param bookTitle 书名，用于通知文案
 * @param days      借期天数
 */
public record BorrowSucceededEvent(String userId, String bookId, String bookTitle, int days) {
}

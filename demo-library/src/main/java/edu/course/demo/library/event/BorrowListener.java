package edu.course.demo.library.event;

/**
 * 借阅成功监听器（观察者模式）。通知与审计各自实现，互不知道对方存在。
 */
@FunctionalInterface
public interface BorrowListener {

    void onBorrowSucceeded(BorrowSucceededEvent event);
}

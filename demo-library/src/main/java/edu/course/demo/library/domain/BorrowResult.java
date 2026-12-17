package edu.course.demo.library.domain;

/**
 * 借阅/归还的结果。拒绝是一条正常业务结果，不抛异常，
 * 便于调用方同时断言「被拒绝」与「状态、记录数、事件次数均未变化」。
 */
public record BorrowResult(boolean success, int days, String message) {

    public static BorrowResult borrowed(int days) {
        return new BorrowResult(true, days, "借阅成功，借期 " + days + " 天");
    }

    public static BorrowResult returned() {
        return new BorrowResult(true, 0, "归还成功");
    }

    public static BorrowResult rejected(String reason) {
        return new BorrowResult(false, 0, reason);
    }
}

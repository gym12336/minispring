package edu.course.demo.library.state;

import edu.course.demo.library.domain.Book;
import edu.course.demo.library.domain.BookState;

/**
 * 维修中状态：既不能借，也不能还。
 */
public final class MaintenanceState implements BookState {

    @Override
    public String name() {
        return "MAINTENANCE";
    }

    @Override
    public boolean canBorrow() {
        return false;
    }

    @Override
    public boolean canReturn() {
        return false;
    }

    @Override
    public void onBorrow(Book book) {
        throw new IllegalStateException("图书 " + book.id() + " 维修中，不能借阅");
    }

    @Override
    public void onReturn(Book book) {
        throw new IllegalStateException("图书 " + book.id() + " 维修中，不存在可归还的借阅");
    }
}

package edu.course.demo.library.state;

import edu.course.demo.library.domain.Book;
import edu.course.demo.library.domain.BookState;

/**
 * 可借状态：唯一允许借出的状态。
 */
public final class AvailableState implements BookState {

    @Override
    public String name() {
        return "AVAILABLE";
    }

    @Override
    public boolean canBorrow() {
        return true;
    }

    @Override
    public boolean canReturn() {
        return false;
    }

    @Override
    public void onBorrow(Book book) {
        book.changeState(new BorrowedState());
    }

    @Override
    public void onReturn(Book book) {
        throw new IllegalStateException("图书 " + book.id() + " 处于 AVAILABLE，无需归还");
    }
}

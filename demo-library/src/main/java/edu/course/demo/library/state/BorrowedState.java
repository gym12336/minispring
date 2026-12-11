package edu.course.demo.library.state;

import edu.course.demo.library.domain.Book;
import edu.course.demo.library.domain.BookState;

/**
 * 已借出状态：不能再次借出，只能归还。
 */
public final class BorrowedState implements BookState {

    @Override
    public String name() {
        return "BORROWED";
    }

    @Override
    public boolean canBorrow() {
        return false;
    }

    @Override
    public boolean canReturn() {
        return true;
    }

    @Override
    public void onBorrow(Book book) {
        throw new IllegalStateException("图书 " + book.id() + " 已借出，不能重复借阅");
    }

    @Override
    public void onReturn(Book book) {
        book.changeState(new AvailableState());
    }
}

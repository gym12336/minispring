package edu.course.demo.library.domain;

/**
 * 请求的图书不存在。消息必须带 bookId，便于定位。
 */
public class BookNotFoundException extends LibraryException {

    private final String bookId;

    public BookNotFoundException(String bookId) {
        super("图书不存在: " + bookId);
        this.bookId = bookId;
    }

    public String bookId() {
        return bookId;
    }
}

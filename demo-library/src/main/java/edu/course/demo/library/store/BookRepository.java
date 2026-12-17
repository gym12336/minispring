package edu.course.demo.library.store;

import edu.course.demo.library.domain.Book;
import edu.course.demo.library.domain.BookNotFoundException;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 内存图书目录。可注册为 Bean；Book 本身是领域数据对象，由业务代码 new。
 */
public class BookRepository {

    private final Map<String, Book> books = new LinkedHashMap<>();

    public void add(Book book) {
        books.put(book.id(), book);
    }

    public void addAll(List<Book> list) {
        list.forEach(this::add);
    }

    public Book require(String bookId) {
        Book book = books.get(bookId);
        if (book == null) {
            throw new BookNotFoundException(bookId);
        }
        return book;
    }

    public List<Book> all() {
        return List.copyOf(books.values());
    }

    public int size() {
        return books.size();
    }
}

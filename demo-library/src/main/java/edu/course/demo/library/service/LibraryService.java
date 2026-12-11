package edu.course.demo.library.service;

import edu.course.demo.library.domain.Book;
import edu.course.demo.library.domain.BorrowRequest;
import edu.course.demo.library.domain.BorrowResult;
import edu.course.demo.library.domain.BorrowerRole;
import edu.course.demo.library.store.BookRepository;
import edu.course.demo.library.store.BorrowRecordStore;
import edu.course.demo.library.workflow.AbstractBorrowWorkflow;

import java.util.Objects;

/**
 * 图书借阅服务实现，作为 LibraryOperations 的唯一实现。
 *
 * <p>接入 MiniSpring 时：注册为 singleton，构造器参数由容器注入
 * （BookRepository / AbstractBorrowWorkflow / BorrowRecordStore），
 * 并在 borrow / returnBook 上加 @Monitored。</p>
 */
public class LibraryService implements LibraryOperations {

    private final BookRepository books;
    private final AbstractBorrowWorkflow workflow;
    private final BorrowRecordStore records;

    public LibraryService(BookRepository books,
                          AbstractBorrowWorkflow workflow,
                          BorrowRecordStore records) {
        this.books = Objects.requireNonNull(books, "books");
        this.workflow = Objects.requireNonNull(workflow, "workflow");
        this.records = Objects.requireNonNull(records, "records");
    }

    @Override
    public BorrowResult borrow(String userId, BorrowerRole role, String bookId) {
        Book book = books.require(bookId);
        return workflow.borrow(new BorrowRequest(userId, role, bookId), book);
    }

    @Override
    public BorrowResult returnBook(String bookId) {
        return workflow.returnBook(books.require(bookId));
    }

    @Override
    public String bookState(String bookId) {
        return books.require(bookId).stateName();
    }

    @Override
    public int borrowRecordCount() {
        return records.count();
    }
}

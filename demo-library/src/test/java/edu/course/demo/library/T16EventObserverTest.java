package edu.course.demo.library;

import edu.course.demo.library.domain.Book;
import edu.course.demo.library.domain.BorrowResult;
import edu.course.demo.library.domain.BorrowerRole;
import edu.course.demo.library.event.BorrowEventPublisher;
import edu.course.demo.library.policy.BorrowPolicyRouter;
import edu.course.demo.library.policy.StudentPolicy;
import edu.course.demo.library.policy.TeacherPolicy;
import edu.course.demo.library.service.LibraryService;
import edu.course.demo.library.state.AvailableState;
import edu.course.demo.library.store.BookRepository;
import edu.course.demo.library.store.BorrowRecordStore;
import edu.course.demo.library.workflow.LibraryBorrowWorkflow;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * T16：借阅成功事件的观察者语义（对应任务书 B06，L01–L04）。
 *
 * <p>断言重点：成功时两个监听器各一次；失败时各零次；
 * 一次借阅只发布一次事件（不会因为监听了两个就发两次）。</p>
 */
@DisplayName("T16 借阅成功事件与监听器")
class T16EventObserverTest {

    private BookRepository books;
    private BorrowEventPublisher publisher;
    private LibraryService service;
    private CountingListener noticeListener;
    private CountingListener auditListener;

    /** 每个测试都准备一本可借的《重构》，用两个独立的监听器分别统计通知和审计收到的消息。 */
    @BeforeEach
    void setUp() {
        books = new BookRepository();
        BorrowRecordStore records = new BorrowRecordStore();
        publisher = new BorrowEventPublisher();
        noticeListener = new CountingListener();
        auditListener = new CountingListener();
        publisher.addListener(noticeListener);
        publisher.addListener(auditListener);

        BorrowPolicyRouter router = new BorrowPolicyRouter(new StudentPolicy(), new TeacherPolicy());
        LibraryBorrowWorkflow workflow = new LibraryBorrowWorkflow(router, records, publisher);
        service = new LibraryService(books, workflow, records);

        books.add(new Book("B001", "重构", new AvailableState()));
    }

    /** 学生借走一本书后，检查通知和审计两个监听器是否都只收到一条借阅成功的消息。 */
    @Test
    @DisplayName("借阅成功：通知与审计各收到一次")
    void successPublishesOnceToEachListener() {
        service.borrow("U01", BorrowerRole.STUDENT, "B001");

        assertAll(
                () -> assertEquals(1, noticeListener.count()),
                () -> assertEquals(1, auditListener.count())
        );
    }

    /** 第一次借书成功，第二次借同一本书被拒绝。两个监听器的计数都应该停留在 1。 */
    @Test
    @DisplayName("借阅被拒绝：不发布事件")
    void rejectionPublishesNothing() {
        service.borrow("U01", BorrowerRole.STUDENT, "B001");
        // 第二次必然被拒绝
        service.borrow("U02", BorrowerRole.TEACHER, "B001");

        assertAll(
                () -> assertEquals(1, noticeListener.count(), "只有第一次成功借阅应产生事件"),
                () -> assertEquals(1, auditListener.count())
        );
    }

    /** 核对通知监听器收到的消息，确认学生 U01 借的是 B001，借期为 14 天。 */
    @Test
    @DisplayName("事件内容包含借阅者、图书与借期")
    void eventCarriesUserBookAndDays() {
        service.borrow("U01", BorrowerRole.STUDENT, "B001");

        var event = noticeListener.first();
        assertAll(
                () -> assertEquals("U01", event.userId()),
                () -> assertEquals("B001", event.bookId()),
                () -> assertEquals(14, event.days())
        );
    }

    /** 学生和教师各借走一本书后，每个监听器都应收到两条消息，注册的监听器仍只有两个。 */
    @Test
    @DisplayName("两次成功借阅产生两个事件，监听器顺序无关")
    void twoBorrowsPublishTwoEvents() {
        books.add(new Book("B002", "设计模式", new AvailableState()));

        service.borrow("U01", BorrowerRole.STUDENT, "B001");
        service.borrow("U02", BorrowerRole.TEACHER, "B002");

        assertAll(
                () -> assertEquals(2, noticeListener.count()),
                () -> assertEquals(2, auditListener.count()),
                () -> assertEquals(2, publisher.listenerCount())
        );
    }

    /** 借书再还书，检查还书是否成功，以及通知监听器是否只收到借书时的那一条消息。 */
    @Test
    @DisplayName("归还操作不发布借阅成功事件")
    void returnDoesNotPublishEvent() {
        service.borrow("U01", BorrowerRole.STUDENT, "B001");
        BorrowResult returned = service.returnBook("B001");

        assertAll(
                () -> assertEquals(true, returned.success()),
                () -> assertEquals(1, noticeListener.count())
        );
    }
}

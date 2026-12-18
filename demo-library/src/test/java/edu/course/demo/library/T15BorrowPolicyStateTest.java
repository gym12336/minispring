package edu.course.demo.library;

import edu.course.demo.library.domain.Book;
import edu.course.demo.library.domain.BookNotFoundException;
import edu.course.demo.library.domain.BorrowResult;
import edu.course.demo.library.domain.BorrowerRole;
import edu.course.demo.library.event.BorrowEventPublisher;
import edu.course.demo.library.policy.BorrowPolicyRouter;
import edu.course.demo.library.policy.StudentPolicy;
import edu.course.demo.library.policy.TeacherPolicy;
import edu.course.demo.library.service.LibraryService;
import edu.course.demo.library.state.AvailableState;
import edu.course.demo.library.state.MaintenanceState;
import edu.course.demo.library.store.BookRepository;
import edu.course.demo.library.store.BorrowRecordStore;
import edu.course.demo.library.workflow.LibraryBorrowWorkflow;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * T15：借阅规则与图书状态（对应任务书 B01–B05，L01–L05）。
 *
 * <p>全部用手工装配，不依赖 MiniSpring——这是 B 在容器就绪前
 * 能独立推进的关键：业务规则本身可以被完整验证。</p>
 */
@DisplayName("T15 借阅规则与图书状态")
class T15BorrowPolicyStateTest {

    private BookRepository books;
    private BorrowRecordStore records;
    private LibraryBorrowWorkflow workflow;
    private LibraryService service;

    /** 每个测试都从空的借阅记录开始，准备两本可借的书和一本正在维修的书。 */
    @BeforeEach
    void setUp() {
        books = new BookRepository();
        records = new BorrowRecordStore();
        BorrowEventPublisher publisher = new BorrowEventPublisher();
        BorrowPolicyRouter router = new BorrowPolicyRouter(new StudentPolicy(), new TeacherPolicy());
        workflow = new LibraryBorrowWorkflow(router, records, publisher);
        service = new LibraryService(books, workflow, records);

        books.add(new Book("B001", "重构", new AvailableState()));
        books.add(new Book("B002", "领域驱动设计", new MaintenanceState()));
        books.add(new Book("B003", "设计模式", new AvailableState()));
    }

    /** 学生借《重构》应获得 14 天借期。借出后，书的状态应变为“已借出”，并留下一条借阅记录。 */
    @Test
    @DisplayName("L01 学生借可用图书：成功、14 天、转为 BORROWED、记录 +1")
    void studentBorrowsForFourteenDays() {
        BorrowResult result = service.borrow("U01", BorrowerRole.STUDENT, "B001");

        assertAll(
                () -> assertTrue(result.success(), "应当借阅成功"),
                () -> assertEquals(14, result.days(), "学生借期应为 14 天"),
                () -> assertEquals("BORROWED", service.bookState("B001")),
                () -> assertEquals(1, service.borrowRecordCount())
        );
    }

    /** 教师借《设计模式》应按教师规则获得 30 天借期，系统也应更新图书状态并记下一次借阅。 */
    @Test
    @DisplayName("L02 教师借可用图书：成功、30 天")
    void teacherBorrowsForThirtyDays() {
        BorrowResult result = service.borrow("U02", BorrowerRole.TEACHER, "B003");

        assertAll(
                () -> assertTrue(result.success()),
                () -> assertEquals(30, result.days(), "教师借期应为 30 天"),
                () -> assertEquals("BORROWED", service.bookState("B003")),
                () -> assertEquals(1, service.borrowRecordCount())
        );
    }

    /** 学生借走《重构》后，教师再借同一本书应收到“已借出”的提示，原有状态和记录数都应保持不变。 */
    @Test
    @DisplayName("L03 重复借已借出图书：拒绝，状态与记录数不变")
    void borrowedBookIsRejectedWithoutSideEffects() {
        service.borrow("U01", BorrowerRole.STUDENT, "B001");
        int recordsBefore = service.borrowRecordCount();

        BorrowResult second = service.borrow("U02", BorrowerRole.TEACHER, "B001");

        assertAll(
                () -> assertFalse(second.success(), "重复借阅必须被拒绝"),
                () -> assertTrue(second.message().contains("BORROWED"), "拒绝消息应说明当前状态"),
                () -> assertEquals("BORROWED", service.bookState("B001")),
                () -> assertEquals(recordsBefore, service.borrowRecordCount(), "被拒绝不得新增记录")
        );
    }

    /** 尝试借《领域驱动设计》时，系统应提示该书正在维修，保留维修状态，借阅记录仍为零条。 */
    @Test
    @DisplayName("L04 借维修中的图书：拒绝，状态与记录数不变")
    void maintenanceBookIsRejectedWithoutSideEffects() {
        BorrowResult result = service.borrow("U01", BorrowerRole.STUDENT, "B002");

        assertAll(
                () -> assertFalse(result.success()),
                () -> assertTrue(result.message().contains("MAINTENANCE")),
                () -> assertEquals("MAINTENANCE", service.bookState("B002")),
                () -> assertEquals(0, service.borrowRecordCount())
        );
    }

    /** 学生还书后，这本书应恢复可借状态。再次借出后，系统应保留前后两次借阅的记录。 */
    @Test
    @DisplayName("L05 归还原书后恢复 AVAILABLE，并可再次借阅")
    void borrowedBookCanBeReturnedAndBorrowedAgain() {
        service.borrow("U01", BorrowerRole.STUDENT, "B001");

        BorrowResult returned = service.returnBook("B001");
        assertAll(
                () -> assertTrue(returned.success()),
                () -> assertEquals("AVAILABLE", service.bookState("B001"))
        );

        BorrowResult again = service.borrow("U01", BorrowerRole.STUDENT, "B001");
        assertAll(
                () -> assertTrue(again.success()),
                () -> assertEquals("BORROWED", service.bookState("B001")),
                () -> assertEquals(2, service.borrowRecordCount())
        );
    }

    /** 《设计模式》还没借出去，直接还书应被拒绝，书仍然可以借。 */
    @Test
    @DisplayName("可用状态图书不能被归还")
    void availableBookCannotBeReturned() {
        BorrowResult result = service.returnBook("B003");

        assertAll(
                () -> assertFalse(result.success()),
                () -> assertTrue(result.message().contains("AVAILABLE")),
                () -> assertEquals("AVAILABLE", service.bookState("B003"))
        );
    }

    /** 故意借一本没有登记的书，检查系统能否报错，并在异常中保留查不到的编号 B999。 */
    @Test
    @DisplayName("借阅不存在的图书抛 BookNotFoundException")
    void unknownBookIsReported() {
        BookNotFoundException ex = assertThrows(BookNotFoundException.class,
                () -> service.borrow("U01", BorrowerRole.STUDENT, "B999"));
        assertEquals("B999", ex.bookId());
    }

    /** 先后借出两本书，负责记录最近借出书名的 {@code onBorrowed} 应执行两次，最后记下《设计模式》。 */
    @Test
    @DisplayName("模板方法扩展点在每次成功借阅后执行一次")
    void templateMethodHookRunsOncePerBorrow() {
        service.borrow("U01", BorrowerRole.STUDENT, "B001");
        service.borrow("U02", BorrowerRole.TEACHER, "B003");

        assertAll(
                () -> assertEquals(2, workflow.extensionCount(), "扩展点应被执行两次"),
                () -> assertEquals("设计模式", workflow.lastBorrowedBookTitle())
        );
    }

    /** 借维修中的书会被拒绝，此时记录最近借出书名的 {@code onBorrowed} 执行次数应为 0。 */
    @Test
    @DisplayName("被拒绝的借阅不触发模板方法扩展点")
    void rejectedBorrowDoesNotRunHook() {
        service.borrow("U01", BorrowerRole.STUDENT, "B002");

        assertEquals(0, workflow.extensionCount());
    }
}

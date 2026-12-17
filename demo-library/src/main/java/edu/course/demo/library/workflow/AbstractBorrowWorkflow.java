package edu.course.demo.library.workflow;

import edu.course.demo.library.domain.Book;
import edu.course.demo.library.domain.BorrowRecord;
import edu.course.demo.library.domain.BorrowRequest;
import edu.course.demo.library.domain.BorrowResult;
import edu.course.demo.library.event.BorrowEventPublisher;
import edu.course.demo.library.event.BorrowSucceededEvent;
import edu.course.demo.library.policy.BorrowPolicyRouter;
import edu.course.demo.library.store.BorrowRecordStore;

import java.time.Instant;
import java.util.Objects;

/**
 * 借阅工作流模板（模板方法模式）。
 *
 * <p>主流程固定且 final：</p>
 * <pre>
 *   借阅：校验状态 → 选择策略 → 计算借期 → 转移状态 → 写记录 → 扩展点 → 发布事件
 *   归还：校验状态 → 转移状态 → 扩展点
 * </pre>
 *
 * <p>子类只能覆盖 {@link #onBorrowed} / {@link #onReturned} 两个扩展点，
 * 不能改变步骤顺序，也不能跳过状态校验。这正是「模板方法」与
 * 「把流程写在 Service 里的 if-else 编排」的区别。</p>
 */
public abstract class AbstractBorrowWorkflow {

    private final BorrowPolicyRouter policyRouter;
    private final BorrowRecordStore recordStore;
    private final BorrowEventPublisher publisher;

    protected AbstractBorrowWorkflow(BorrowPolicyRouter policyRouter,
                                     BorrowRecordStore recordStore,
                                     BorrowEventPublisher publisher) {
        this.policyRouter = Objects.requireNonNull(policyRouter, "policyRouter");
        this.recordStore = Objects.requireNonNull(recordStore, "recordStore");
        this.publisher = Objects.requireNonNull(publisher, "publisher");
    }

    /**
     * 借阅主流程。final：子类不得覆盖，否则模板方法就退化成普通继承。
     */
    public final BorrowResult borrow(BorrowRequest request, Book book) {
        Objects.requireNonNull(request, "request");
        Objects.requireNonNull(book, "book");

        if (!book.canBorrow()) {
            return BorrowResult.rejected(rejectReason(book));
        }

        int days = policyRouter.daysFor(request.role());
        book.borrow();

        BorrowRecord record = new BorrowRecord(request.userId(), book.id(), days, Instant.now());
        recordStore.add(record);

        onBorrowed(record, book);
        publisher.publish(new BorrowSucceededEvent(record.userId(), record.bookId(), book.title(), days));
        return BorrowResult.borrowed(days);
    }

    /**
     * 归还主流程。final。
     */
    public final BorrowResult returnBook(Book book) {
        Objects.requireNonNull(book, "book");
        if (!book.canReturn()) {
            return BorrowResult.rejected("图书 " + book.id() + " 当前状态为 " + book.stateName() + "，不能归还");
        }
        book.giveBack();
        onReturned(book);
        return BorrowResult.returned();
    }

    /** 拒绝原因可被子类改写文案，但拒绝与否由状态决定，不由子类决定。 */
    protected String rejectReason(Book book) {
        return "图书 " + book.id() + " 当前状态为 " + book.stateName() + "，不可借阅";
    }

    /** 扩展点：借阅成功后、发布事件前的自定义动作。默认空实现。 */
    protected void onBorrowed(BorrowRecord record, Book book) {
        // 默认不做任何事
    }

    /** 扩展点：归还成功后。默认空实现。 */
    protected void onReturned(Book book) {
        // 默认不做任何事
    }
}

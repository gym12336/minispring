package edu.course.demo.library.workflow;

import edu.course.demo.library.domain.Book;
import edu.course.demo.library.domain.BorrowRecord;
import edu.course.demo.library.event.BorrowEventPublisher;
import edu.course.demo.library.policy.BorrowPolicyRouter;
import edu.course.demo.library.store.BorrowRecordStore;

/**
 * 具体借阅工作流。
 *
 * <p>这里覆盖 {@link #onBorrowed} 记录「最近借出的书名」，供装配入口展示或审计使用。
 * 覆盖是真实有效的：去掉它，lastBorrowedBookTitle 将永远为 null，
 * 对应测试会失败——这是「模板方法有真实扩展点」的证据。</p>
 */
public class LibraryBorrowWorkflow extends AbstractBorrowWorkflow {

    private String lastBorrowedBookTitle;
    private int extensionCount;

    public LibraryBorrowWorkflow(BorrowPolicyRouter policyRouter,
                                 BorrowRecordStore recordStore,
                                 BorrowEventPublisher publisher) {
        super(policyRouter, recordStore, publisher);
    }

    @Override
    protected void onBorrowed(BorrowRecord record, Book book) {
        this.lastBorrowedBookTitle = book.title();
        this.extensionCount++;
    }

    public String lastBorrowedBookTitle() {
        return lastBorrowedBookTitle;
    }

    public int extensionCount() {
        return extensionCount;
    }
}

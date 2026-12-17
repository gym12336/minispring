package edu.course.demo.library.app;

import edu.course.demo.library.domain.Book;
import edu.course.demo.library.domain.BorrowResult;
import edu.course.demo.library.domain.BorrowerRole;
import edu.course.demo.library.event.AuditListener;
import edu.course.demo.library.event.BorrowEventPublisher;
import edu.course.demo.library.event.NoticeListener;
import edu.course.demo.library.notice.LegacySmsClient;
import edu.course.demo.library.notice.RecordingNoticeSender;
import edu.course.demo.library.notice.SmsNoticeAdapter;
import edu.course.demo.library.policy.BorrowPolicyRouter;
import edu.course.demo.library.policy.StudentPolicy;
import edu.course.demo.library.policy.TeacherPolicy;
import edu.course.demo.library.service.LibraryOperations;
import edu.course.demo.library.service.LibraryService;
import edu.course.demo.library.state.AvailableState;
import edu.course.demo.library.store.BookRepository;
import edu.course.demo.library.store.BorrowRecordStore;
import edu.course.demo.library.workflow.LibraryBorrowWorkflow;
import edu.course.minispring.DefaultMiniApplicationContext;
import edu.course.minispring.MiniApplicationContext;
import edu.course.minispring.ScopeType;

/**
 * 图书借阅的容器装配入口。
 *
 * <p>提供两套配置，唯一差异是注册到 "noticeSender" 的实现：</p>
 * <ul>
 *   <li>{@link #registerWithEmail}：模拟邮件发送器；</li>
 *   <li>{@link #registerWithSms}：短信适配器，内部组合不可修改的 {@link LegacySmsClient}。</li>
 * </ul>
 * <p>两套配置下 {@link LibraryBorrowWorkflow} 与 {@link NoticeListener} 完全相同。</p>
 */
public final class LibraryAssembly {

    private LibraryAssembly() {
    }

    /** 配置一：模拟邮件通知。 */
    public static void registerWithEmail(MiniApplicationContext context) {
        registerCommon(context);
        context.register("noticeSender", RecordingNoticeSender.class, ScopeType.SINGLETON);
    }

    /** 配置二：第三方短信通知，经适配器接入。 */
    public static void registerWithSms(MiniApplicationContext context) {
        registerCommon(context);
        context.register("legacySms", LegacySmsClient.class, ScopeType.SINGLETON);
        context.register("noticeSender", SmsNoticeAdapter.class, ScopeType.SINGLETON);
    }

    private static void registerCommon(MiniApplicationContext context) {
        context.register("bookRepository", BookRepository.class, ScopeType.SINGLETON);
        context.register("studentPolicy", StudentPolicy.class, ScopeType.SINGLETON);
        context.register("teacherPolicy", TeacherPolicy.class, ScopeType.SINGLETON);
        context.register("policyRouter", BorrowPolicyRouter.class, ScopeType.SINGLETON);
        context.register("recordStore", BorrowRecordStore.class, ScopeType.SINGLETON);
        context.register("eventPublisher", BorrowEventPublisher.class, ScopeType.SINGLETON);
        context.register("borrowWorkflow", LibraryBorrowWorkflow.class, ScopeType.SINGLETON);
        context.register("auditListener", AuditListener.class, ScopeType.SINGLETON);
        context.register("noticeListener", NoticeListener.class, ScopeType.SINGLETON);
        context.register("libraryService", LibraryService.class, ScopeType.SINGLETON);
    }

    /**
     * 启动后挂载监听器。任务书允许在业务装配入口手动 addListener，
     * 不要求框架提供集合注入或事件总线。
     */
    public static void wireListeners(MiniApplicationContext context) {
        BorrowEventPublisher publisher = context.getBean(BorrowEventPublisher.class);
        publisher.addListener(context.getBean(NoticeListener.class));
        publisher.addListener(context.getBean(AuditListener.class));
    }

    /** 演示入口：短信渠道借一本书。 */
    public static void main(String[] args) {
        try (MiniApplicationContext context = new DefaultMiniApplicationContext()) {
            registerWithSms(context);
            context.start();
            wireListeners(context);

            BookRepository books = context.getBean(BookRepository.class);
            books.add(new Book("B001", "重构", new AvailableState()));

            LibraryOperations library = context.getBean(LibraryOperations.class);
            BorrowResult result = library.borrow("U01", BorrowerRole.STUDENT, "B001");

            System.out.println("借阅结果: success=" + result.success() + ", days=" + result.days());
            System.out.println("图书状态: " + library.bookState("B001"));
            System.out.println("借阅记录数: " + library.borrowRecordCount());
        }
    }
}

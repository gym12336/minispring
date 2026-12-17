package edu.course.minispring.integration;

import edu.course.demo.library.app.LibraryAssembly;
import edu.course.demo.library.domain.Book;
import edu.course.demo.library.domain.BorrowResult;
import edu.course.demo.library.domain.BorrowerRole;
import edu.course.demo.library.event.AuditListener;
import edu.course.demo.library.notice.LegacySmsClient;
import edu.course.demo.library.notice.NoticeDeliveryException;
import edu.course.demo.library.service.LibraryOperations;
import edu.course.demo.library.service.LibraryService;
import edu.course.demo.library.state.AvailableState;
import edu.course.demo.library.store.BookRepository;
import edu.course.minispring.AopEvent;
import edu.course.minispring.BeanAccessStats;
import edu.course.minispring.DefaultMiniApplicationContext;
import edu.course.minispring.MiniApplicationContext;
import edu.course.minispring.exception.BeanTypeMismatchException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * T18：不修改 minispring-core 的前提下，用真实容器装配图书借阅与短信适配器（L06、L07、L08）。
 *
 * <p>覆盖三件事：代理增强仍然生效；切换通知渠道不需要改工作流与监听器；
 * 通知失败时异常经代理原样传播且业务状态不回滚。</p>
 */
@DisplayName("T18 图书借阅容器集成")
class T18LibraryIntegrationTest {

    @Test
    @DisplayName("L06 经容器取得业务接口：借阅成功且拦截器轨迹固定")
    void monitoredInterfaceRunsThroughProxy() {
        List<AopEvent> events = new ArrayList<>();
        try (MiniApplicationContext context = new DefaultMiniApplicationContext(events::add)) {
            LibraryAssembly.registerWithEmail(context);
            context.start();
            LibraryAssembly.wireListeners(context);
            seed(context);

            LibraryOperations library = context.getBean(LibraryOperations.class);
            BorrowResult result = library.borrow("U01", BorrowerRole.STUDENT, "B001");

            assertAll(
                    () -> assertTrue(result.success()),
                    () -> assertEquals(14, result.days()),
                    () -> assertEquals("BORROWED", library.bookState("B001")),
                    () -> assertEquals(1, library.borrowRecordCount()),
                    () -> assertEquals(List.of("log-enter", "timer-start", "timer-end", "log-exit"),
                            stagesOf(events, "borrow"))
            );
        }
    }

    @Test
    @DisplayName("L07 切换到短信适配器：工作流与监听器不变，pushText 恰好一次")
    void smsAdapterIsInjectedWithoutChangingWorkflow() {
        try (MiniApplicationContext context = new DefaultMiniApplicationContext()) {
            LibraryAssembly.registerWithSms(context);
            context.start();
            LibraryAssembly.wireListeners(context);
            seed(context);

            LibraryOperations library = context.getBean(LibraryOperations.class);
            BorrowResult result = library.borrow("U01", BorrowerRole.STUDENT, "B001");

            LegacySmsClient sms = context.getBean(LegacySmsClient.class);
            AuditListener audit = context.getBean(AuditListener.class);

            assertAll(
                    () -> assertTrue(result.success()),
                    () -> assertEquals(1, sms.callCount(), "短信只应调用一次"),
                    () -> assertEquals("U01", sms.lastPhone()),
                    () -> assertTrue(sms.lastText().contains("重构"), "短信正文应包含书名"),
                    () -> assertTrue(sms.lastText().contains("14"), "短信正文应包含借期"),
                    () -> assertEquals(1, audit.count(), "审计监听器各收到一次")
            );
        }
    }

    @Test
    @DisplayName("L08 短信网关返回 false：适配器抛异常，状态与记录不回滚")
    void smsFailurePropagatesAndDoesNotRollBack() {
        try (MiniApplicationContext context = new DefaultMiniApplicationContext()) {
            LibraryAssembly.registerWithSms(context);
            context.start();
            LibraryAssembly.wireListeners(context);
            seed(context);

            context.getBean(LegacySmsClient.class).setNextResult(false);
            LibraryOperations library = context.getBean(LibraryOperations.class);

            assertThrows(NoticeDeliveryException.class,
                    () -> library.borrow("U01", BorrowerRole.STUDENT, "B001"));

            assertAll(
                    () -> assertEquals("BORROWED", library.bookState("B001")),
                    () -> assertEquals(1, library.borrowRecordCount())
            );
        }
    }

    @Test
    @DisplayName("按实现类获取已增强的 Bean 时给出明确类型错误")
    void concreteLookupOfProxiedBeanIsRejected() {
        try (MiniApplicationContext context = new DefaultMiniApplicationContext()) {
            LibraryAssembly.registerWithEmail(context);
            context.start();

            BeanTypeMismatchException failure = assertThrows(BeanTypeMismatchException.class,
                    () -> context.getBean(LibraryService.class));
            assertTrue(failure.getMessage().contains("request a business interface"),
                    "错误消息应提示改用业务接口: " + failure.getMessage());
        }
    }

    @Test
    @DisplayName("两套配置产生相同的业务结果，差异只在通知渠道")
    void bothConfigurationsShareTheSameBusinessOutcome() {
        BorrowResult byEmail;
        try (MiniApplicationContext context = new DefaultMiniApplicationContext()) {
            LibraryAssembly.registerWithEmail(context);
            context.start();
            LibraryAssembly.wireListeners(context);
            seed(context);
            byEmail = context.getBean(LibraryOperations.class).borrow("U01", BorrowerRole.TEACHER, "B001");
        }

        BorrowResult bySms;
        try (MiniApplicationContext context = new DefaultMiniApplicationContext()) {
            LibraryAssembly.registerWithSms(context);
            context.start();
            LibraryAssembly.wireListeners(context);
            seed(context);
            bySms = context.getBean(LibraryOperations.class).borrow("U01", BorrowerRole.TEACHER, "B001");
        }

        assertAll(
                () -> assertEquals(byEmail.success(), bySms.success()),
                () -> assertEquals(byEmail.days(), bySms.days()),
                () -> assertEquals(30, bySms.days())
        );
    }

    @Test
    @DisplayName("外部 getBean 统计满足 total = success + failed")
    void accessStatsStayConsistent() {
        try (MiniApplicationContext context = new DefaultMiniApplicationContext()) {
            LibraryAssembly.registerWithEmail(context);
            context.start();
            LibraryAssembly.wireListeners(context);
            seed(context);

            context.getBean(LibraryOperations.class);
            assertThrows(Exception.class, () -> context.getBean("missingBean"));

            BeanAccessStats stats = context.getBeanAccessStats();
            assertAll(
                    () -> assertEquals(stats.totalRequests(),
                            stats.successfulRequests() + stats.failedRequests()),
                    () -> assertEquals(1, stats.failedRequests())
            );
        }
    }

    private static void seed(MiniApplicationContext context) {
        context.getBean(BookRepository.class).add(new Book("B001", "重构", new AvailableState()));
    }

    private static List<String> stagesOf(List<AopEvent> events, String methodName) {
        return events.stream()
                .filter(event -> methodName.equals(event.method()))
                .map(AopEvent::stage)
                .toList();
    }
}

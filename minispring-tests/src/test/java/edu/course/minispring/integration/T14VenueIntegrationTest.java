package edu.course.minispring.integration;

import edu.course.demo.venue.CampusNoticeSender;
import edu.course.demo.venue.EmailNoticeSender;
import edu.course.demo.venue.NoticeSender;
import edu.course.demo.venue.RecordingNoticeSender.SentNotice;
import edu.course.demo.venue.VenueApplication;
import edu.course.demo.venue.VenueOperations;
import edu.course.demo.venue.VenueStore;
import edu.course.minispring.AopEvent;
import edu.course.minispring.DefaultMiniApplicationContext;
import edu.course.minispring.MiniApplicationContext;
import edu.course.minispring.ScopeType;
import edu.course.minispring.exception.AmbiguousBeanException;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** T14 用实际的场地登记服务检查容器能否选对通知渠道，并自动记录登记过程。 */
public class T14VenueIntegrationTest {
    /**
     * 小林为活动 A-801 登记教学楼 201 后，登记总数应从 0 变成 1。
     * 保存的记录和回执应与登记内容一致，小林只收到一条模拟邮件，校园通知渠道应为空。
     */
    @Test
    void registersVenueAndNotifiesLeaderThroughMonitoredSingleton() {
        List<AopEvent> trace = new ArrayList<>();
        try (MiniApplicationContext context = new DefaultMiniApplicationContext(trace::add)) {
            VenueApplication.registerBeans(context);
            context.start();

            VenueOperations venue = context.getBean(VenueOperations.class);
            // 先确认服务带有自动监控功能，重复获取时拿到的也是同一个服务对象。
            assertTrue(Proxy.isProxyClass(venue.getClass()));
            assertSame(venue, context.getBean(VenueOperations.class));
            assertEquals(0, venue.getRegisteredCount());

            String receipt = venue.reserve("A-801", "教学楼 201", "小林");

            assertEquals("场地已登记:A-801:教学楼 201", receipt);
            assertEquals(1, venue.getRegisteredCount());
            assertEquals(List.of("A-801:教学楼 201"), context.getBean(VenueStore.class).records());
            assertEquals(List.of(new SentNotice("小林", receipt)),
                    context.getBean(EmailNoticeSender.class).sentNotices());
            assertTrue(context.getBean(CampusNoticeSender.class).sentNotices().isEmpty());
            // 登记一次、查询两次总数，只有登记需要监控，因此只应出现一组日志和计时记录。
            assertEquals(List.of("log-enter", "timer-start", "timer-end", "log-exit"),
                    trace.stream().map(AopEvent::stage).toList());
        }
    }

    /**
     * 同时注册邮件和校园通知，故意让服务不指定要用哪一种。
     * 容器应拒绝创建这个服务，并在错误信息中列出两个可选的通知渠道。
     */
    @Test
    void requiresQualifierWhenBothNoticeChannelsAreRegistered() {
        try (MiniApplicationContext context = new DefaultMiniApplicationContext()) {
            VenueApplication.registerBeans(context);
            context.register("unqualifiedService", UnqualifiedVenueService.class, ScopeType.SINGLETON);
            context.start();

            AmbiguousBeanException failure = assertThrows(AmbiguousBeanException.class,
                    () -> context.getBean(UnqualifiedVenueService.class));
            assertTrue(failure.getMessage().contains("emailNotice"));
            assertTrue(failure.getMessage().contains("campusNotice"));
        }
    }

    /** 模拟漏写 {@code @Qualifier} 的服务，让容器无法从两个 NoticeSender 中选出唯一一个。 */
    public static final class UnqualifiedVenueService {
        public UnqualifiedVenueService(VenueStore store, NoticeSender noticeSender) {
        }
    }
}

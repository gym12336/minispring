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

public class T14VenueIntegrationTest {
    @Test
    void registersVenueAndNotifiesLeaderThroughMonitoredSingleton() {
        List<AopEvent> trace = new ArrayList<>();
        try (MiniApplicationContext context = new DefaultMiniApplicationContext(trace::add)) {
            VenueApplication.registerBeans(context);
            context.start();

            VenueOperations venue = context.getBean(VenueOperations.class);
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
            assertEquals(List.of("log-enter", "timer-start", "timer-end", "log-exit"),
                    trace.stream().map(AopEvent::stage).toList());
        }
    }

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

    public static final class UnqualifiedVenueService {
        public UnqualifiedVenueService(VenueStore store, NoticeSender noticeSender) {
        }
    }
}

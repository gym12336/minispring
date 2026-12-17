package edu.course.demo.venue;

import edu.course.minispring.DefaultMiniApplicationContext;
import edu.course.minispring.MiniApplicationContext;
import edu.course.minispring.ScopeType;

public final class VenueApplication {
    private VenueApplication() {
    }

    public static void registerBeans(MiniApplicationContext context) {
        context.register("venueStore", VenueStore.class, ScopeType.SINGLETON);
        context.register("emailNotice", EmailNoticeSender.class, ScopeType.SINGLETON);
        context.register("campusNotice", CampusNoticeSender.class, ScopeType.SINGLETON);
        context.register("venueService", VenueService.class, ScopeType.SINGLETON);
    }

    public static void main(String[] args) {
        try (MiniApplicationContext context = new DefaultMiniApplicationContext()) {
            registerBeans(context);
            context.start();

            VenueOperations venue = context.getBean(VenueOperations.class);
            System.out.println(venue.reserve("A-801", "教学楼 201", "小林"));
            System.out.println("登记总数 " + venue.getRegisteredCount());

            EmailNoticeSender email = context.getBean(EmailNoticeSender.class);
            for (RecordingNoticeSender.SentNotice notice : email.sentNotices()) {
                System.out.println("模拟邮件发送给 " + notice.recipient() + "，内容为 " + notice.message());
            }
        }
    }
}

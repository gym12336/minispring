package edu.course.demo.venue;

import java.util.ArrayList;
import java.util.List;

/** Simulates delivery by recording each notice in memory. */
public abstract class RecordingNoticeSender implements NoticeSender {
    private final List<SentNotice> sentNotices = new ArrayList<>();

    @Override
    public final void send(String recipient, String message) {
        sentNotices.add(new SentNotice(recipient, message));
    }

    public final List<SentNotice> sentNotices() {
        return List.copyOf(sentNotices);
    }

    public record SentNotice(String recipient, String message) {
    }
}

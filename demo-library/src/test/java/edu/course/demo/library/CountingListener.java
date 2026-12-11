package edu.course.demo.library;

import edu.course.demo.library.event.BorrowListener;
import edu.course.demo.library.event.BorrowSucceededEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * 测试用监听器：记录收到的每一次事件，用于断言「各收到一次」。
 */
final class CountingListener implements BorrowListener {

    private final List<BorrowSucceededEvent> events = new ArrayList<>();

    @Override
    public void onBorrowSucceeded(BorrowSucceededEvent event) {
        events.add(event);
    }

    int count() {
        return events.size();
    }

    BorrowSucceededEvent first() {
        return events.get(0);
    }

    List<BorrowSucceededEvent> events() {
        return List.copyOf(events);
    }
}

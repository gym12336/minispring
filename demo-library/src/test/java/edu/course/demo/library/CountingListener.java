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

    /** 每收到一次借阅成功的消息就保存一份，重复收到也会记下来。 */
    @Override
    public void onBorrowSucceeded(BorrowSucceededEvent event) {
        events.add(event);
    }

    /** 返回已收到的消息总数，用来检查有没有漏发或重复发送。 */
    int count() {
        return events.size();
    }

    /** 取出第一条消息，方便核对借书人、图书编号和借期。 */
    BorrowSucceededEvent first() {
        return events.get(0);
    }

    /** 按接收顺序返回全部消息的只读副本。 */
    List<BorrowSucceededEvent> events() {
        return List.copyOf(events);
    }
}

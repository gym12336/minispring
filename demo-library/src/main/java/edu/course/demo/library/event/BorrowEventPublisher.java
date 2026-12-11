package edu.course.demo.library.event;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 同步事件发布器。只依赖 {@link BorrowListener} 接口，不认识任何具体监听器。
 *
 * <p>任务书允许在业务装配入口手动 {@code publisher.addListener(...)}，
 * 因此这里不要求 MiniSpring 提供集合注入或框架级事件总线。</p>
 */
public class BorrowEventPublisher {

    private final List<BorrowListener> listeners = new ArrayList<>();

    public void addListener(BorrowListener listener) {
        listeners.add(Objects.requireNonNull(listener, "listener"));
    }

    public void publish(BorrowSucceededEvent event) {
        for (BorrowListener listener : listeners) {
            listener.onBorrowSucceeded(event);
        }
    }

    public int listenerCount() {
        return listeners.size();
    }
}

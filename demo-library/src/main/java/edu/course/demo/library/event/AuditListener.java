package edu.course.demo.library.event;

import java.util.ArrayList;
import java.util.List;

/**
 * 审计监听器：把每一次借阅成功事件记入内存列表，供测试或演示查询。
 */
public class AuditListener implements BorrowListener {

    private final List<BorrowSucceededEvent> recorded = new ArrayList<>();

    @Override
    public void onBorrowSucceeded(BorrowSucceededEvent event) {
        recorded.add(event);
    }

    public int count() {
        return recorded.size();
    }

    public List<BorrowSucceededEvent> recorded() {
        return List.copyOf(recorded);
    }
}

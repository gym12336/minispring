package edu.course.demo.library.store;

import edu.course.demo.library.domain.BorrowRecord;

import java.util.ArrayList;
import java.util.List;

/**
 * 内存借阅记录表。任务书 B03/B04：成功借阅才新增记录，被拒绝时记录数不变。
 */
public class BorrowRecordStore {

    private final List<BorrowRecord> records = new ArrayList<>();

    public void add(BorrowRecord record) {
        records.add(record);
    }

    public int count() {
        return records.size();
    }

    public List<BorrowRecord> findByBook(String bookId) {
        return records.stream().filter(r -> r.bookId().equals(bookId)).toList();
    }

    public List<BorrowRecord> all() {
        return List.copyOf(records);
    }
}

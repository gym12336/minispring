package edu.course.demo.library.domain;

import java.time.Instant;

/**
 * 一条借阅记录（内存对象）。任务书 B03：成功借阅后新增一条含用户、图书、借期的记录。
 */
public record BorrowRecord(String userId, String bookId, int days, Instant borrowedAt) {
}

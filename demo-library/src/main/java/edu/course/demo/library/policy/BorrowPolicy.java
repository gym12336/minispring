package edu.course.demo.library.policy;

import edu.course.demo.library.domain.BorrowerRole;

/**
 * 借阅天数策略（策略模式）。新增身份类型 = 新增一个实现，不改 Router。
 */
public interface BorrowPolicy {

    BorrowerRole role();

    int days();
}

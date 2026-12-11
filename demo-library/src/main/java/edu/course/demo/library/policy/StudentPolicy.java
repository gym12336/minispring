package edu.course.demo.library.policy;

import edu.course.demo.library.domain.BorrowerRole;

/**
 * 学生借期 14 天（B01）。
 */
public final class StudentPolicy implements BorrowPolicy {

    @Override
    public BorrowerRole role() {
        return BorrowerRole.STUDENT;
    }

    @Override
    public int days() {
        return 14;
    }
}

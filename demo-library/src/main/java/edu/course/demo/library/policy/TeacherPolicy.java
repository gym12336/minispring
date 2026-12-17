package edu.course.demo.library.policy;

import edu.course.demo.library.domain.BorrowerRole;

/**
 * 教师借期 30 天（B01）。
 */
public final class TeacherPolicy implements BorrowPolicy {

    @Override
    public BorrowerRole role() {
        return BorrowerRole.TEACHER;
    }

    @Override
    public int days() {
        return 30;
    }
}

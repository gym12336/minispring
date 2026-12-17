package edu.course.demo.library.service;

import edu.course.demo.library.domain.BorrowResult;
import edu.course.demo.library.domain.BorrowerRole;

/**
 * 图书借阅对外接口（任务书 B07）。
 *
 * <p>该接口将作为 MiniSpring 的 Bean 接口类型对外提供；
 * 实现类的 borrow/returnBook 方法后续标注 @Monitored，
 * 使调用经 JDK 动态代理进入日志 + 计时拦截器链。</p>
 *
 * <p>注意：接口里刻意保留 bookState / borrowRecordCount，
 * 让集成测试能「只通过容器拿到的接口对象」断言状态与记录数，
 * 不需要绕过代理去访问实现类。</p>
 */
public interface LibraryOperations {

    BorrowResult borrow(String userId, BorrowerRole role, String bookId);

    BorrowResult returnBook(String bookId);

    String bookState(String bookId);

    int borrowRecordCount();
}

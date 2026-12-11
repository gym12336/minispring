package edu.course.demo.library.domain;

/**
 * 图书状态抽象。状态相关行为委托给实现类，Book 自身不写 switch/if 判断。
 *
 * <p>设计要点：状态实现类只回答「能不能」以及「转移时做什么」，
 * 是否拒绝由调用方（工作流）决定并转成 {@link BorrowResult}，
 * 这样状态类不需要依赖业务异常，也不承担消息拼装职责。</p>
 *
 * <p>本接口放在 domain 包而不是 state 包，是为了让 domain 不反向依赖 state：
 * 接口是稳定的领域概念，三个实现是可替换的细节。</p>
 */
public interface BookState {

    /** 状态名，对外可观察（AVAILABLE / BORROWED / MAINTENANCE）。 */
    String name();

    boolean canBorrow();

    boolean canReturn();

    /** 借出时的状态转移；不允许借出时抛 IllegalStateException。 */
    void onBorrow(Book book);

    /** 归还时的状态转移；不允许归还时抛 IllegalStateException。 */
    void onReturn(Book book);
}

package edu.course.demo.library.domain;

import java.util.Objects;

/**
 * 图书。状态相关行为全部委托给 {@link BookState}。
 *
 * <p>任务书 B02/B04：只有 AVAILABLE 可借；BORROWED、MAINTENANCE 借阅必须拒绝。</p>
 */
public class Book {

    private final String id;
    private final String title;
    private BookState state;

    public Book(String id, String title, BookState initialState) {
        this.id = Objects.requireNonNull(id, "id");
        this.title = Objects.requireNonNull(title, "title");
        this.state = Objects.requireNonNull(initialState, "initialState");
    }

    public String id() {
        return id;
    }

    public String title() {
        return title;
    }

    public String stateName() {
        return state.name();
    }

    public boolean canBorrow() {
        return state.canBorrow();
    }

    public boolean canReturn() {
        return state.canReturn();
    }

    /** 借出：状态实现负责转移到 BORROWED。 */
    public void borrow() {
        state.onBorrow(this);
    }

    /** 归还：状态实现负责转移回 AVAILABLE。 */
    public void giveBack() {
        state.onReturn(this);
    }

    /**
     * 供 {@link BookState} 实现做状态转移使用，业务代码不要直接调用。
     * 保持 public 是为了让 state 包下的实现类可以访问（跨包）。
     */
    public void changeState(BookState next) {
        this.state = Objects.requireNonNull(next, "next");
    }
}

package edu.course.demo.library.policy;

import edu.course.demo.library.domain.BorrowerRole;
import edu.course.demo.library.domain.LibraryException;

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

/**
 * 按身份选择借阅策略（策略模式的上下文）。
 *
 * <p>构造器写成两个具体参数而不是 List/Map，是因为 MiniSpring 只支持
 * 「单构造器 + 按类型/Qualifier 注入」；集合注入不在框架范围内。
 * 接入容器时给两个参数加 @Qualifier("studentPolicy") / @Qualifier("teacherPolicy")。</p>
 */
public final class BorrowPolicyRouter {

    private final Map<BorrowerRole, BorrowPolicy> policies = new EnumMap<>(BorrowerRole.class);

    public BorrowPolicyRouter(BorrowPolicy studentPolicy, BorrowPolicy teacherPolicy) {
        register(studentPolicy);
        register(teacherPolicy);
    }

    private void register(BorrowPolicy policy) {
        Objects.requireNonNull(policy, "policy");
        BorrowPolicy previous = policies.put(policy.role(), policy);
        if (previous != null) {
            throw new IllegalArgumentException("角色 " + policy.role() + " 的借阅策略重复注册");
        }
    }

    public int daysFor(BorrowerRole role) {
        BorrowPolicy policy = policies.get(role);
        if (policy == null) {
            throw new LibraryException("没有为角色 " + role + " 配置借阅策略");
        }
        return policy.days();
    }
}

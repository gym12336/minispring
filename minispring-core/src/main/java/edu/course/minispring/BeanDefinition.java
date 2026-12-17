package edu.course.minispring;

import java.util.Objects;

/** Registration metadata. The definition never stores a bean instance. */
public final class BeanDefinition {
    private final String name;
    private final Class<?> type;
    private final ScopeType scope;

    public BeanDefinition(String name, Class<?> type, ScopeType scope) {
        this.name = Objects.requireNonNull(name, "name");
        this.type = Objects.requireNonNull(type, "type");
        this.scope = Objects.requireNonNull(scope, "scope");
    }

    public String getName() {
        return name;
    }

    public Class<?> getType() {
        return type;
    }

    public ScopeType getScope() {
        return scope;
    }
}

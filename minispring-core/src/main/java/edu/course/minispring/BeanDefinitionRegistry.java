package edu.course.minispring;

import edu.course.minispring.exception.AmbiguousBeanException;
import edu.course.minispring.exception.BeanNotFoundException;
import edu.course.minispring.exception.DuplicateBeanDefinitionException;
import edu.course.minispring.exception.InvalidBeanDefinitionException;

import java.lang.reflect.Modifier;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class BeanDefinitionRegistry {
    private final Map<String, BeanDefinition> definitions = new LinkedHashMap<>();

    void register(String name, Class<?> type, ScopeType scope) {
        if (name == null || name.isBlank()) {
            throw new InvalidBeanDefinitionException("Bean name must not be blank");
        }
        if (definitions.containsKey(name)) {
            throw new DuplicateBeanDefinitionException("Bean '" + name + "' is already registered");
        }
        if (type == null || type.isPrimitive() || type.isArray() || type.isEnum()
                || type.isInterface() || Modifier.isAbstract(type.getModifiers())) {
            throw new InvalidBeanDefinitionException("Bean '" + name + "' must use a concrete class: " + type);
        }
        if (scope == null) {
            throw new InvalidBeanDefinitionException("Bean '" + name + "' needs a scope");
        }
        definitions.put(name, new BeanDefinition(name, type, scope));
    }

    BeanDefinition find(String name) {
        BeanDefinition definition = definitions.get(name);
        if (definition == null) {
            throw new BeanNotFoundException("No bean named '" + name + "' is registered");
        }
        return definition;
    }

    BeanDefinition find(Class<?> type) {
        if (type == null) {
            throw new BeanNotFoundException("No bean type was requested");
        }
        List<BeanDefinition> candidates = definitions.values().stream()
                .filter(definition -> type.isAssignableFrom(definition.getType()))
                .toList();
        if (candidates.isEmpty()) {
            throw new BeanNotFoundException("No bean matches type " + type.getTypeName());
        }
        if (candidates.size() > 1) {
            List<String> names = candidates.stream().map(BeanDefinition::getName).toList();
            throw new AmbiguousBeanException("Multiple beans match type " + type.getTypeName() + ": " + names);
        }
        return candidates.getFirst();
    }

    void clear() {
        definitions.clear();
    }
}

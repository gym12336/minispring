package edu.course.minispring;

/** Chooses whether to reuse an exposed bean or ask the supplied factory to create one. */
public interface Scope {
    Object get(BeanDefinition definition, BeanFactory creator);
}

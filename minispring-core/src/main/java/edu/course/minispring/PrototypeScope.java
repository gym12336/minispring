package edu.course.minispring;

final class PrototypeScope implements Scope {
    @Override
    public Object get(BeanDefinition definition, BeanFactory creator) {
        return creator.getBean(definition.getName());
    }
}

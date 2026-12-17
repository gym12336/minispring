package edu.course.minispring;

import java.util.HashMap;
import java.util.Map;

final class SingletonScope implements Scope {
    // Exposed instances may be proxies. LifecycleManager retains their original targets.
    private final Map<String, Object> exposedBeans = new HashMap<>();

    @Override
    public Object get(BeanDefinition definition, BeanFactory creator) {
        String name = definition.getName();
        Object bean = exposedBeans.get(name);
        if (bean == null) {
            bean = creator.getBean(name);
            exposedBeans.put(name, bean);
        }
        return bean;
    }

    void clear() {
        exposedBeans.clear();
    }
}

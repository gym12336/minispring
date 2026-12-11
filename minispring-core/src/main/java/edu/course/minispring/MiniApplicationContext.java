package edu.course.minispring;

/** The application's entry point for registering and retrieving beans. */
public interface MiniApplicationContext extends AutoCloseable {
    void register(String name, Class<?> type, ScopeType scope);

    void start();

    Object getBean(String name);

    <T> T getBean(Class<T> type);

    BeanAccessStats getBeanAccessStats();

    @Override
    void close();
}

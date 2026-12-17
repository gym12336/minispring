# MiniSpring 接口契约 v1.0

两个业务模块依赖 `minispring-core`，通过 `edu.course.minispring` 中的公开入口装配。修改已约定的签名需双方确认，并更新本文版本。

```java
import edu.course.minispring.DefaultMiniApplicationContext;
import edu.course.minispring.MiniApplicationContext;
import edu.course.minispring.ScopeType;

try (MiniApplicationContext context = new DefaultMiniApplicationContext()) {
    context.register("service", ServiceImpl.class, ScopeType.SINGLETON);
    context.start();
    Service service = context.getBean(Service.class);
}
```

| API | 行为 |
| --- | --- |
| `register(String, Class<?>, ScopeType)` | 仅在 `NEW` 状态登记唯一名称和具体类，保存 `BeanDefinition`，延迟实例化。 |
| `start()` | 从 `NEW` 进入 `RUNNING`。 |
| `getBean(String)` | 在 `RUNNING` 按精确名称获取实例或代理。 |
| `<T> T getBean(Class<T>)` | 在 `RUNNING` 按实现类可赋值关系选择唯一候选。增强后的对象使用业务接口类型获取和注入。 |
| `getBeanAccessStats()` | 返回不可变的 `BeanAccessStats`，含总请求数、成功数和失败数。统计只涵盖外部 `getBean` 请求，包含查找和状态检查失败。 |
| `close()` | 进入 `CLOSED`，按成功初始化的逆序尝试销毁单例。可以重复关闭。 |

每个 Bean 需要恰好一个 `public` 构造器。参数按类型解析，可用 `@Qualifier("name")` 精确指定兼容候选。缺失、歧义和循环依赖均抛出 `edu.course.minispring.exception` 下的异常。注解位于 `edu.course.minispring.annotation`，均保留到运行期。生命周期回调为公开的无参 `void` 方法。单例复用同一个对外对象，原型按次创建和初始化。

`@Monitored` 写在公开实现方法上。接口调用通过 JDK 动态代理执行日志外层、计时内层的拦截器链。`DefaultMiniApplicationContext(Consumer<AopEvent>)` 可记录 `log-enter → timer-start → timer-end → log-exit`，其中 `timer-end` 含纳秒耗时。业务运行时异常原样传播。

框架扩展契约包括 `BeanFactory` 的两个 `getBean` 方法，以及 `Scope.get(BeanDefinition, BeanFactory)`。业务装配只需通过 Context API 使用容器。

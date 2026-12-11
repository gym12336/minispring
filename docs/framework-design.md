# MiniSpring 框架设计

## 问题模型与实现边界

业务代码在入口声明有哪些服务和依赖，由容器负责构造、复用、初始化和销毁。业务接口还能在调用时统一获得日志和计时。场地登记模块保留登记规则和通知内容，容器只处理通用对象管理。

| 项目 | 实现口径 |
| --- | --- |
| 定义来源 | 应用显式登记具体类、唯一名称和作用域。当前实现为手工注册。 |
| 构造器注入 | 实现类恰好有一个公开构造器。依赖按类型或 `@Qualifier` 解析。支持已注册组件，不提供字段、Setter、配置值、可选参数或集合注入。 |
| 作用域与生命周期 | 单线程容器。单例按名称复用，原型按次构造。初始化和销毁各支持一个公开、无参、返回 `void` 的实例回调。 |
| AOP | 使用 JDK 接口代理。增强范围为接口调用映射到的 `@Monitored` 实现方法。 |
| 统计 | 统计 Context 发起的外部获取请求，返回不可变快照。 |

## 结构模型

**图 2　框架核心结构**

```mermaid
flowchart TD
    App["业务装配入口"] --> Context["MiniApplicationContext<br/>DefaultMiniApplicationContext"]
    Context -->|"外部 getBean"| Metrics["MetricsBeanFactory"]
    Context -->|"注册、启动、关闭"| Default["DefaultBeanFactory"]
    Metrics -.->|"实现"| Factory["BeanFactory"]
    Default -.->|"实现"| Factory
    Metrics -->|"包装并委托"| Default
    Default --> Registry["BeanDefinitionRegistry"]
    Default --> Scope["Scope"]
    Singleton["SingletonScope<br/>保存对外对象"] -.->|"实现"| Scope
    Prototype["PrototypeScope"] -.->|"实现"| Scope
    Default --> Creator["BeanCreator<br/>构造与创建路径"]
    Creator -->|"参数解析"| Default
    Creator --> Lifecycle["LifecycleManager<br/>初始化与单例目标销毁"]
    Creator --> Proxy["ProxyFactory"]
    Default -->|"关闭"| Lifecycle
    Proxy --> Chain["MethodInvocation<br/>日志、计时、目标"]
```

`BeanDefinitionRegistry` 管理定义。`DefaultBeanFactory` 按名称或类型选定义，委托作用域，并为构造器参数递归取对象。`SingletonScope` 保存对外对象，`LifecycleManager` 按实际初始化顺序保存原始目标以执行销毁。代理可能只暴露业务接口，生命周期回调需要直接调用原始目标。

业务模块向下依赖 `minispring-core` 的公开接口和注解。两个业务无需感知作用域策略、缓存或代理工厂等内部实现，框架也可独立用最小测试类验证。若增加目录扫描，扫描器负责发现具体类并构造定义，然后交给同一注册表。定义进入注册表后，后续创建流程与显式注册共用。

## 计算模型案例一　获取 Bean

输入包括容器状态、请求名称或类型，以及注册表、单例缓存和当前创建路径。输出为对外对象或明确的异常。

| 条件 | 结果 | 验证 |
| --- | --- | --- |
| 容器处于 `RUNNING`，名称唯一匹配，或按类型找到唯一可赋值的实现 | 得到对应定义。按类型返回时验证对外对象的实际类型 | T01、T11、E02 |
| 候选为零或多于一个 | 分别报缺失或歧义。构造器参数带 `@Qualifier` 时精确按名选择，并验证类型兼容 | T05、T06 |
| 单例缓存命中 | 返回同一个对外引用，增强时复用同一代理 | T02、T13、T14 |
| 未创建的单例或一次原型获取 | 解析构造器参数、实例化、初始化并按需增强。仅成功创建的单例写入对外对象缓存 | T02、T03、T04 |
| 当前创建路径已存在待创建名称 | 报告完整循环路径。创建结束后恢复路径，失败的对象不能进入对外缓存 | T07 |
| 完成一次外部查找 | 总数和成功数或失败数各增 1，内部依赖解析不增加计数 | T12、T13 |

## 执行模型

**图 3　以场地服务为例的 Bean 创建与注入**

```mermaid
sequenceDiagram
    participant App as 场地装配入口
    participant C as MiniApplicationContext
    participant M as MetricsBeanFactory
    participant F as DefaultBeanFactory
    participant R as BeanDefinitionRegistry
    participant S as SingletonScope
    participant B as BeanCreator
    participant L as LifecycleManager
    participant P as ProxyFactory
    App->>C: register 四个定义
    C->>F: register
    F->>R: 保存 BeanDefinition
    App->>C: start()
    C->>F: 进入 RUNNING
    App->>C: getBean(VenueOperations.class)
    C->>M: 获取并记录一次请求
    M->>F: 按接口查找
    F->>R: 匹配 venueService
    F->>S: 查找单例
    alt 首次获取，缓存未命中
        S->>B: 通过内部工厂创建
        B->>F: 解析 VenueStore、@Qualifier("emailNotice")
        F->>R: 按类型与名称定位定义
        F->>S: 递归获取依赖
        S-->>F: 依赖对象，无外部计数
        F-->>B: 构造器参数
        B->>B: 构造 VenueService 目标
        B->>L: 初始化目标并登记单例清理顺序
        B->>P: 生成 VenueOperations 代理
        P-->>B: 对外代理
        B-->>S: 缓存并返回代理
    else 再次获取，缓存命中
        S->>S: 复用同一代理
    end
    S-->>F: 对外对象
    F-->>M: 返回代理
    M-->>C: 记录成功
    C-->>App: 业务接口
```

**普通获取。** Context 将调用交给统计装饰器。工厂查到定义后，作用域在已存在的单例和按需创建之间作出选择。第二次获取同一单例直接复用引用，两次外部调用分别计数。

**构造器注入。** `BeanCreator` 读取公开构造器，工厂逐个定位依赖并递归创建。场地登记中，两种通知组件都实现 `NoticeSender`，由 `@Qualifier("emailNotice")` 选中邮件。创建链再次出现已有名称即抛异常，并在退出时移除该调用的路径标记。

**关闭。** 容器先进入关闭状态，再按初始化逆序调用单例目标的销毁方法。单个回调出错后继续清理，最终集中报告错误。原型由获取者使用和管理。

## 框架设计决策

访问统计采用 `MetricsBeanFactory` 装饰器。被放弃的做法是直接在默认工厂中计数，同一个部件既服务外部调用又处理内部依赖，容易在名称与类型委托或递归解析时误计。装饰器增加一个委托层，但把统计位置固定在 Context 的外部获取边界。`T12` 检查成功与失败计数，`T13` 验证递归创建一次只计一个外部请求。

场地登记的 `@Qualifier` 有实际约束。`T14` 同时登记邮件和校园通知实现，验证邮件收件人与回执一致，并通过去掉限定符的测试类复现两个候选导致的歧义。

## A 侧验收记录

2026 年 12 月 11 日，从提交 `7b6b579` 导出源码 ZIP，在新目录解压。环境为 Windows 11、JDK 21.0.8、Maven 3.9.9。运行 `mvn clean verify` 的结果摘录如下。

```text
[INFO] Tests run: 20, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```

| 范围 | 结果 |
| --- | --- |
| T01–T07、E01、E02 | `BeanLookupTest` 共 11 个测试方法通过 |
| T08 | `BeanLifecycleTest` 共 2 个测试方法通过 |
| T09–T11 | `AopProxyTest` 共 3 个测试方法通过 |
| T12–T13 | `BeanMetricsTest` 共 2 个测试方法通过 |
| T14、V01–V02 | `T14VenueIntegrationTest` 共 2 个测试方法通过 |
| 图书借阅 | 当前仅构建模块骨架，T15–T18 和 E03–E04 待 B 侧集成 |

执行 `rg -ni "\b(Spring|Guice|demo|venue|library|Book)\b" minispring-core` 未发现匹配。逐项测试报告可从 `minispring-tests/target/surefire-reports` 查看。

本阶段使用 Codex 辅助实现和整理设计说明。核对时按任务书逐项检查获取语义，通过 T12、T13 实测外部请求的成功和失败计数，以及内部递归的计数边界。

# MiniSpring 框架设计模式矩阵

| 模式或思想 | 要解决的问题 | 关键类与方法 | 设计理由与可观察证据 | 替代方案及代价 |
| --- | --- | --- | --- | --- |
| 工厂思想 | 登记的具体类在编写框架时未知 | `DefaultBeanFactory.getBean`、`BeanCreator.create` | 统一通过反射构造并装配。T01、T04 使用独立测试类型，T14 使用同一框架创建场地服务 | 为业务逐个写工厂，需要因新增业务类修改框架 |
| 策略 | 单例与原型的获取规则不同 | `Scope.get`、`SingletonScope`、`PrototypeScope` | 按作用域选择策略，缓存职责单独维护。T02、T03 断言对外对象身份和初始化次数 | 在工厂加入缓存分支，类数量较少，作用域变化会进入创建主流程 |
| 外观 | 装配者需要统一操作注册、启动、查找与关闭 | `MiniApplicationContext`、`DefaultMiniApplicationContext` | 业务在一个入口完成装配和关闭。T14 通过真实 Context 运行 V01、V02 | 由 Demo 自己操作注册表、工厂和生命周期组件，调用方需要复制协调规则 |
| 代理 | 给业务调用加横切逻辑 | `ProxyFactory.expose`、JDK `Proxy` | 保持业务接口，按实现方法注解增强。T11 验证注入后经过代理，T14 验证代理身份和轨迹 | 在业务实现中直接写日志计时，场地和图书需要重复维护横切逻辑 |
| 责任链 | 两种增强有嵌套顺序，异常时仍需执行退出逻辑 | `MethodInterceptor`、`MethodInvocation.proceed`、`LogInterceptor`、`TimeInterceptor` | 每次调用单独推进拦截器链。T09 断言固定顺序与目标一次，T10 断言原异常和两个退出动作 | 在代理处理器写死两重包装，少几类，但新增增强需要修改处理器 |
| 装饰器 | 只统计外部获取请求 | `BeanFactory.getBean`、`MetricsBeanFactory.snapshot` | 包装同一获取接口，保持查找、作用域和代理语义。T12 断言三项统计，T13 验证递归不计数 | 在默认工厂内添加计数，外部和递归入口需要额外区分，统计与对象解析耦合 |

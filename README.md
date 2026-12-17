# MiniSpring

课程项目，使用 Java 21 实现精简的 IoC 容器和基于 JDK 动态代理的 AOP。场地登记和图书借阅用来验证业务类可以通过统一 API 装配和运行。

| 模块 | 职责 |
| --- | --- |
| `minispring-core` | 显式注册、构造器注入、作用域、生命周期、接口代理、访问统计 |
| `demo-venue` | 内存场地登记、模拟邮件通知、容器装配演示 |
| `demo-library` | 图书借阅模块。本分支包含 Maven 接入骨架，业务代码和测试由 B 同学集成 |
| `minispring-tests` | 框架单元测试与使用真实容器的集成测试 |

[接口契约](API.md) · [框架设计说明](docs/framework-design.md) · [框架设计模式矩阵](docs/patterns.md)

## 构建与验证

安装 JDK 21 和 Maven 3.9，在仓库根目录执行。确认 `mvn -version` 显示 Maven 正在使用 Java 21。

```sh
mvn -version
mvn clean verify
```

场地登记集成测试覆盖 V01、V02 和两种通知实现的消歧。

```sh
mvn -pl minispring-tests -am "-Dtest=T14VenueIntegrationTest" "-Dsurefire.failIfNoSpecifiedTests=false" test
```

执行 `mvn clean verify` 后可直接启动场地登记。Windows PowerShell 使用以下命令。

```powershell
[Console]::OutputEncoding = [Text.UTF8Encoding]::new($false)
java "-Dstdout.encoding=UTF-8" "-Dstderr.encoding=UTF-8" -cp "demo-venue/target/classes;minispring-core/target/classes" edu.course.demo.venue.VenueApplication
```

演示会打印 `场地已登记:A-801:教学楼 201`、登记总数和模拟邮件记录，并输出代理调用的日志和计时。通知仅保存在内存中。

图书借阅的业务测试入口如下。A 分支目前只有模块骨架，当前运行该命令只能验证构建接入。图书借阅端到端验收待 T15–T18 集成。

```sh
mvn -pl demo-library -am test
```

## 实现范围

- 通过 `register()` 显式登记 Bean，启动后按需创建。支持唯一公开构造器注入、`singleton`、`prototype` 和生命周期回调。
- 接口上的调用可由 JDK 代理转发到带 `@Monitored` 的实现方法。增强包括固定顺序的日志与计时。
- 框架面向单线程运行。字段、Setter、集合和配置值注入、类代理、组件扫描、命令队列均在当前实现范围之外。

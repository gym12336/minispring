# demo-library（图书借阅）

B 的主责模块。业务代码已完成并接入 MiniSpring 容器：协作对象由容器创建与注入，
`LibraryService#borrow` / `#returnBook` 标注 `@Monitored`，对外暴露的是 JDK 接口代理。

## 运行

在**仓库根目录**执行（本模块依赖 `minispring-core`，不能单独构建）：

```bash
mvn -pl demo-library -am test          # 只跑本模块的 17 个业务单测
mvn test                               # 全量：core + venue + library + tests
```

要求 JDK 21+（本机可用 JDK 25 配 `maven.compiler.release=21` 编译）。
> 注意：本分支基于 A 的骨架提交，`minispring-core` 尚无源码。
> 需要先合入 `feat/core` 才能编译——`@Monitored` 与 `@Qualifier` 来自 core。

## 已覆盖的任务书条目

| 条目 | 实现位置 | 测试 |
|---|---|---|
| B01 学生 14 天 / 教师 30 天 | `policy/StudentPolicy`、`TeacherPolicy`、`BorrowPolicyRouter` | T15 |
| B02 三状态，仅 AVAILABLE 可借 | `state/AvailableState`、`BorrowedState`、`MaintenanceState` | T15 |
| B03 成功转 BORROWED + 新增记录 | `workflow/AbstractBorrowWorkflow#borrow`、`store/BorrowRecordStore` | T15 |
| B04 BORROWED/MAINTENANCE 借阅被拒且无副作用 | 同上（`canBorrow()` 前置校验） | T15 |
| B05 仅 BORROWED 可归还 | `AbstractBorrowWorkflow#returnBook` | T15 |
| B06 成功发布一次事件，通知与审计各一次 | `event/BorrowEventPublisher`、`NoticeListener`、`AuditListener` | T16 |
| B07 `LibraryOperations` 对外接口，容器创建注入并增强 | `service/LibraryService` + `@Monitored` | T18 / L06 |
| L07/L08 短信适配 | `notice/SmsNoticeAdapter`、`LegacySmsClient` | T17、T18 |

测试数量：本模块 17 个（T15 ×9、T16 ×5、T17 ×3）；集成测试 T18 ×6 位于 `minispring-tests`。
在上层合并 `feat/core` 的临时环境中已跑通 **43 个测试**（20 框架 + 17 业务 + 6 集成）。

## 目录结构

```
src/main/java/edu/course/demo/library/
├── app/        LibraryAssembly：两套容器配置 + 演示入口
├── domain/     Book、BookState、BorrowRequest/Record/Result、异常
├── state/      AvailableState、BorrowedState、MaintenanceState
├── policy/     BorrowPolicy、StudentPolicy、TeacherPolicy、BorrowPolicyRouter
├── store/      BookRepository、BorrowRecordStore
├── event/      BorrowSucceededEvent、BorrowListener、BorrowEventPublisher、
│               NoticeListener、AuditListener
├── notice/     NoticeSender、RecordingNoticeSender、LegacySmsClient、SmsNoticeAdapter
├── workflow/   AbstractBorrowWorkflow（模板方法）、LibraryBorrowWorkflow
└── service/    LibraryOperations、LibraryService
```

## 容器接入点

| 接入点 | 位置 | 说明 |
|---|---|---|
| `@Monitored` | `LibraryService#borrow`、`#returnBook` | 只有这两个方法进拦截器链；`bookState` / `borrowRecordCount` 不增强 |
| `@Qualifier` | `BorrowPolicyRouter` 构造器两个参数 | 两个 `BorrowPolicy` 候选，必须按名限定 |
| 装配入口 | `app/LibraryAssembly` | `registerWithEmail` / `registerWithSms` 两套配置 |
| 监听器挂载 | `LibraryAssembly#wireListeners` | 启动后 `publisher.addListener(...)`，不使用框架级事件总线 |

```java
try (MiniApplicationContext ctx = new DefaultMiniApplicationContext()) {
    LibraryAssembly.registerWithSms(ctx);   // 或 registerWithEmail
    ctx.start();
    LibraryAssembly.wireListeners(ctx);

    ctx.getBean(BookRepository.class).add(new Book("B001", "重构", new AvailableState()));
    LibraryOperations library = ctx.getBean(LibraryOperations.class);
    library.borrow("U01", BorrowerRole.STUDENT, "B001");
}
```

两套配置的唯一差异是注册到 `noticeSender` 的实现（`RecordingNoticeSender` 或 `SmsNoticeAdapter`），
`AbstractBorrowWorkflow` 与 `NoticeListener` 完全相同——这是 L07 的证据。

## 设计约束（答辩会被问）

1. **`Book` 里没有 switch**：状态判断全部委托给 `BookState`；接口放 `domain`、实现放 `state`，
   保证 `domain` 不反向依赖 `state`。
2. **拒绝返回 `BorrowResult.rejected(...)` 而不是抛异常**：测试要同时断言
   "被拒绝 + 状态未变 + 记录未增 + 事件未发"四件事。
3. **模板方法主流程 `final`**：`LibraryBorrowWorkflow` 只能覆盖 `onBorrowed`，
   测试用 `extensionCount()` 证明扩展点确实执行。
4. **适配器只做接口转换**：`LegacySmsClient` 一字未改；`false` 在适配层转成
   `NoticeDeliveryException`，不向业务层泄漏。

## 遗留与待办

- 图 1、图 4 与第 6 章草稿在 `大作业/docs/`，尚未并入最终 DOCX。
- 第 7 章模式矩阵的业务 5 行待写。
- 合并 `feat/core` 后需重新执行一次全量 `mvn clean verify` 作为最终证据。

# demo-library（图书借阅）

B 的主责模块。**当前处于"不依赖 minispring-core 的独立开发期"**：A 的容器尚未交付，
本模块先用最朴素的构造器装配跑通全部业务规则，等 core 落地后再换成容器装配。

## 运行

```bash
# 在 demo-library 目录下
mvn -o test
```

要求 JDK 21+（本机当前是 JDK 25，`pom.xml` 用 `maven.compiler.release=21` 编译，
产物兼容 JDK 21）。最终验收前请在 JDK 21 环境再跑一遍。

## 已覆盖的任务书条目

| 条目 | 实现位置 | 测试 |
|---|---|---|
| B01 学生 14 天 / 教师 30 天 | `policy/StudentPolicy`、`policy/TeacherPolicy`、`policy/BorrowPolicyRouter` | T15 |
| B02 三状态，仅 AVAILABLE 可借 | `state/AvailableState`、`BorrowedState`、`MaintenanceState` | T15 |
| B03 成功转 BORROWED + 新增记录 | `workflow/AbstractBorrowWorkflow#borrow`、`store/BorrowRecordStore` | T15 |
| B04 BORROWED/MAINTENANCE 借阅被拒且无副作用 | 同上（`canBorrow()` 前置校验） | T15 |
| B05 仅 BORROWED 可归还 | `AbstractBorrowWorkflow#returnBook` | T15 |
| B06 成功发布一次事件，失败不发 | `event/BorrowEventPublisher` | T16 |
| B07 `LibraryOperations` 对外接口 | `service/LibraryOperations`、`LibraryService` | 待 T18（需容器） |
| L07/L08 短信适配 | `notice/SmsNoticeAdapter`、`LegacySmsClient` | T17 |

当前测试数：**17 个，全部通过**（T15 ×9、T16 ×5、T17 ×3）。

## 目录结构

```
src/main/java/edu/course/demo/library/
├── domain/    Book、BookState、BorrowRequest/Record/Result、异常
├── state/     AvailableState、BorrowedState、MaintenanceState
├── policy/    BorrowPolicy、StudentPolicy、TeacherPolicy、BorrowPolicyRouter
├── store/     BookRepository、BorrowRecordStore
├── event/     BorrowSucceededEvent、BorrowListener、BorrowEventPublisher
├── notice/    NoticeSender、RecordingNoticeSender、LegacySmsClient、SmsNoticeAdapter
├── workflow/  AbstractBorrowWorkflow（模板方法）、LibraryBorrowWorkflow
└── service/   LibraryOperations、LibraryService
```

## 设计约束（答辩会被问）

1. **`Book` 里没有 switch**：状态判断全部委托给 `BookState`；`BookState` 接口放在 `domain`，
   实现放 `state`，保证 `domain` 不反向依赖 `state`。
2. **拒绝不抛异常而是返回 `BorrowResult.rejected(...)`**：这样测试能同时断言
   "被拒绝"+"状态未变"+"记录未增"+"事件未发"四件事。
3. **模板方法的主流程是 `final`**：`LibraryBorrowWorkflow` 只能覆盖 `onBorrowed`，
   测试用 `extensionCount()` 证明扩展点确实被执行。
4. **适配器只做接口转换**：`LegacySmsClient` 一字未改；`false` 在适配层转成
   `NoticeDeliveryException`，不往业务层泄漏。

## 等 A 交付后要补的四件事

1. 给 `LibraryService#borrow`、`returnBook` 加 `@Monitored`（A 的注解在 `edu.course.minispring.annotation`）。
2. 给 `BorrowPolicyRouter` 构造器参数加 `@Qualifier("studentPolicy")` / `@Qualifier("teacherPolicy")`。
3. 新增 `app/LibraryAssembly`：`register(...)` 全部协作对象 → `start()` → `getBean(LibraryOperations.class)`。
4. 写 `T18LibraryIntegrationTest`（放 `minispring-tests`），并补两套配置
   （`EmailLibraryConfig` / `SmsLibraryConfig`）验证"换渠道不改主流程"。

## 接入父工程

A 建好 `minispring/pom.xml` 后：

1. 在 `pom.xml` 顶部加 `<parent>`（`../pom.xml`）指向父工程；
2. 删除本 pom 中与父 pom 重复的 `properties` 与 `build` 片段；
3. 在父 pom 的 `<modules>` 里加入 `demo-library`。

# 工程化基线（ZenKit Calendar）

更新于 2027-01-01。记录本仓 CI、测试、覆盖率与静态检查的现状。

构建环境：Gradle `9.8.2`、AGP `9.4.1`、Kotlin `2.4.21`、JVM `17`。

## CI（CNB）

`.cnb.yml` 在 `main.push` 下包含 `build-and-test`、`calendar-skeleton-check` 与 `sync-to-github`，在 `main.pull_request` 下包含 `pull-request-check` 与 `calendar-pr-skeleton-check`：

- `main.push`：`build-and-test` 运行单测、构建 debug APK、ktlint 检查、Kover XML 报告与覆盖率门槛验证；全部通过后由 `sync-to-github` 同步到 GitHub 同名仓库（`sync-to-github` 只在 `main.push` 执行）。
- `main.pull_request`：PR 创建、重新打开或源分支推送时触发 `pull-request-check`，运行同样的单测、构建、ktlint 与覆盖率检查；不引用密钥仓库、不同步 GitHub。
- `calendar-skeleton-check`（push）与 `calendar-pr-skeleton-check`（PR）两项脚手架校验作业保持不变。
- 构建环境：`ci/android.Dockerfile`（`eclipse-temurin:17-jdk-jammy` + Android cmdline-tools + `platforms;android-36`、`build-tools;36.0.0`、`platform-tools`），由 CNB 的 `docker.build` 构建并缓存。
- 公共库：通过 JitPack 坐标 `com.github.h1s97x:common:v0.1.0` 解析（首次需要联网），`settings.gradle.kts` 将 JitPack 仓库放在首位，避免其他镜像源抢先解析 `com.github.h1s97x` 坐标；流水线不克隆 `zenkit-common`。本地如需源码联调，仍可通过 `-PzenkitCommonPath=<zenkit-common 目录>` 走 composite build。
- 命令（`build-and-test` 与 `pull-request-check` 相同）：

  ```bash
  chmod +x ./gradlew
  ./gradlew :app:testDebugUnitTest :app:assembleDebug :app:ktlintCheck \
    :app:koverXmlReportDebug :app:koverVerifyDebug \
    --no-daemon --console=plain
  ```

- Gradle 缓存：声明 `gradle:/root/.gradle:copy-on-write` 数据卷。
- CNB 实跑（2027-01-01）：推送 `main`（`e6e48f6`）触发流水线 `cnb-04a-1kb6l20a2`，`build-and-test`（含 `koverXmlReportDebug` / `koverVerifyDebug`）、`calendar-skeleton-check`、`sync-to-github` 三条作业全部成功；`pull-request-check` 尚无 PR 触发，未实跑。

## 本地基线（2027-01-01，0.0.7）

- `:app:testDebugUnitTest`：33 个测试文件、281 项单元测试全部通过（0 失败 / 0 错误 / 0 跳过）。
- `:app:assembleDebug`：构建成功，产物 `app/build/outputs/apk/debug/app-debug.apk`（11,701,113 字节，versionCode `7` / versionName `0.0.7`）。
- `:app:ktlintCheck`：主源码、单测源码与 Kotlin 脚本均通过，0 项告警。
- `:app:koverXmlReportDebug` + `:app:koverVerifyDebug`：报告生成成功，行覆盖率 28.13% 通过不低于 24% 的门槛校验。
- 本地命令：`./gradlew :app:testDebugUnitTest :app:assembleDebug :app:ktlintCheck :app:koverXmlReportDebug :app:koverVerifyDebug -PzenkitCommonPath=<zenkit-common 路径>`（未运行 `gradlew --stop`）。

## 覆盖率（Kover）

- 已接入 Kover Gradle 插件 `0.9.11`（`org.jetbrains.kotlinx.kover`，Apache-2.0）：版本写在 `gradle/libs.versions.toml`，根 `build.gradle.kts` 声明 `apply false`，`app/build.gradle.kts` 应用插件；未新增运行时依赖。
- 首次解析需要联网，之后可复用 Gradle 缓存；已验证与当前 Gradle `9.8.2` / Kotlin `2.4.21` / AGP `9.4.1` 兼容。
- 最低门槛：`app/build.gradle.kts` 中为 `debug` 变体配置 Kover `verify` 规则 `minBound(24)`（默认 `CoverageUnit.LINE`、`AggregationType.COVERED_PERCENTAGE`），即 `:app` debug 变体行覆盖率不得低于 24%；低于门槛时 `:app:koverVerifyDebug` 失败。已本地验证：把门槛临时调到 99 时任务报 `Rule violated: lines covered percentage is 28.132600, but expected minimum is 99` 并失败，恢复 24 后通过；该任务已纳入 CNB 的 `main.push` 与 `main.pull_request` 流水线。
- 门槛取值：先用 `:app:koverXmlReportDebug` 测得当前行覆盖率 28.13%，向下留约 4 个百分点余量取 24%，用于防止覆盖率回退。
- 生成报告：

  ```bash
  ./gradlew :app:koverHtmlReportDebug :app:koverXmlReportDebug
  ```

  报告位置：`app/build/reports/kover/htmlDebug/index.html`、`app/build/reports/kover/reportDebug.xml`（JaCoCo 兼容格式）。报告与验证任务会自动触发该构建变体的单元测试。
- 基线（2027-01-01，0.0.7，`:app` debug 变体，281 项 JVM 单元测试）：

  | 指标 | 已覆盖 / 总数 | 覆盖率 |
  | --- | --- | --- |
  | 行（LINE） | 2326 / 8268 | 28.13% |
  | 指令（INSTRUCTION） | 17597 / 70642 | 24.91% |
  | 分支（BRANCH） | 1251 / 3975 | 31.47% |
  | 方法（METHOD） | 413 / 1109 | 37.24% |
  | 类（CLASS） | 133 / 232 | 57.33% |

- 历史基线：2026-12-30（199 项单测）行 27.67%（1697 / 6132）、指令 24.39%（12617 / 51728）、分支 28.92%（798 / 2759）、方法 38.12%（321 / 842）、类 54.44%（98 / 180）；该轮新增 `CalendarViewModelTest`（27 项纯 JVM 单测，覆盖月/周/日/年视图切换、日期导航、搜索、编辑器新建/编辑/校验/保存、重复事件作用域、删除作用域、待办流转、设置与 ICS / 节假日导入导出），并补充 coroutines-test 与 mockito-core 测试依赖，未改动生产代码。
- 说明：当前只统计本地 JVM 单元测试（不含 `androidTest` / 真机插桩测试），统计范围包含 Compose UI、Room/KSP 生成代码与 `BuildConfig` 等；剩余未覆盖行主要集中在 Compose 界面、依赖 `Context` / `ContentResolver` / `SharedPreferences` 的 ViewModel 与仓库实现，以及 `BroadcastReceiver` 与桌面小组件，纯 JVM 单测无法触达，如需继续提升需引入 Robolectric 或仪器化测试。

## 静态检查（ktlint）

- 已接入 ktlint Gradle 插件 `15.0.1`（`org.jlleitschuh.gradle.ktlint`，使用插件默认 ktlint `1.5.0`）：版本写在 `gradle/libs.versions.toml`，根 `build.gradle.kts` 声明 `apply false`，`app/build.gradle.kts` 应用插件；未额外接入 detekt。
- 配置（根 `.editorconfig`）：采用 `ktlint_code_style = intellij_idea` 对齐现有写法；`ktlint_function_naming_ignore_when_annotated_with = Composable` 允许 Compose 组件首字母大写；关闭当前代码未遵循的规则：`argument-list-wrapping`、`class-signature`、`comment-wrapping`、`condition-wrapping`、`function-signature`、`multiline-if-else`、`statement-wrapping`、`trailing-comma-on-declaration-site`、`property-naming`、`filename`。`property-naming` 因现有 Compose 动画/网格常量采用 camelCase 命名而关闭，`filename` 因 `Pickers.kt` 内含 `DateTimePickerActions` 而关闭；其余规则全部启用。
- 为通过检查只做了不改变语义的格式化修正：主源码：`LunarJavaProvider.kt` 改为表达式函数体，`MainActivity.kt`、`CalendarViewModel.kt`、`Motion.kt` 调整 import 排序，移除 3 个未使用 import，`Motion.kt` 翻页转场拆为局部变量以符合换行规则。
- 当前基线：`./gradlew :app:ktlintCheck` **0 项告警**；已纳入 CNB 的 `build-and-test` 与 `pull-request-check` 流水线。
- 后续可逐步开启上述关闭的规则并在 CI 中收紧，不建议使用 `ignoreFailures` 掩盖新告警。

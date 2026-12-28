# ZenKit Calendar（日历）

Android 原生、全中文、离线可用的日历与待办应用：月/周/日/年四种视图叠加农历、节气、法定节假日与调休标记，日程与待办仅保存在本机 Room 数据库，提醒完全本地化，不依赖 GMS / Google 服务 / Firebase / 广告 / 统计，也不需要任何付费数据源或联网权限。

## 功能

### 视图与导航

- 月视图
  - 周一开头的 6×7 网格，显示公历日期与农历/节气/节日文字（优先级：农历节日 > 节气 > 农历初一显示月名 > 农历日名）
  - 法定节假日角标「休」（红）与调休上班角标「班」（灰），数据来自内置的 holiday-cn 年度 JSON
  - 有日程的日期显示圆点；周末日期使用柔和红色；非本月日期淡化显示
  - 顶部显示公历月份与「农历丙午(马)年」副标题；下方显示选中日期的详情与当日日程列表
- 周视图
  - 一周周条（周一到周日，公历/农历/有日程圆点/选中高亮）；下方按天列出该周日程，点击日期可切换选中
- 日视图（今日安排）
  - 一周周条 + 当天详情 + 24 小时时间轴；全天日程单独置顶展示，时间轴每个整点一行，日程落在对应时段
- 年视图
  - 一年 12 个月迷你月历（两列排布），含农历文字、今天高亮、选中高亮、有日程圆点；点击月份标题进入该月月视图，点击日期跳转到该日月视图
- 通用导航
  - 视图切换入口（月 / 周 / 日 / 年）；上一页 / 下一页；「今天」一键回到今天
  - 「跳转」打开系统日期选择器跳转到指定日期（年视图中跳转后自动进入月视图；点击年视图月份标题进入该月）
  - 「搜索」按标题、备注、地点模糊搜索日程，结果可点击进入编辑

### 日程管理

- 新建 / 编辑 / 删除日程
  - 标题、开始与结束日期时间（24 小时制）、备注
  - 全天事件（按整天存储，日期范围右开，支持跨多天）
  - 重复规则：不重复 / 每天 / 每周 / 每月 / 每年 / 自定义（间隔 1–99 天/周/月/年，可设置截止日期或永久）；编辑重复日程时修改应用于整个系列
  - 多个提醒可同时勾选（准时 / 提前 5、15、30 分钟 / 1 小时 / 1 天），重复日程每次发生前都会提醒
  - 分类/颜色（默认、工作、生活、学习、重要、其他），日程卡片与分类标签使用对应颜色
  - 地点
  - 日期、时间使用系统原生单选对话框；跨天日程在覆盖的每一天都会显示
  - 保存前做输入校验：标题不能为空、结束时间必须晚于开始时间、提醒分钟数不能为负、重复间隔必须大于 0 且截止日期不早于开始日期
- 本地持久化
  - 日程与待办存储在 Room 数据库（`zenkit-calendar.db`，版本 2），无网络权限
  - 从 v1 升级自动迁移（`MIGRATION_1_2`）：保留原日程并补齐新字段，新增待办表

### 待办体系

- 新建页可在「日程 / 待办」之间切换（编辑已有条目时类型固定）
- 待办字段：标题、截止日期（可空，支持「今天 / 明天」快捷设置与清除）、优先级（无 / 低 / 中 / 高）、备注
- 列表能力
  - 筛选：全部 / 进行中 / 已过期 / 今天 / 最近 7 天
  - 完成勾选（圆形复选框，已完成标题加删除线并置底）
  - 优先级标记（彩色标签）
  - 隐藏已完成（独立开关，可叠加在任意筛选之上）
  - 排序：按时间（日期分组：已过期 / 今天 / 明天 / 以后 / 无截止日期 / 已完成）或按优先级（高 → 低，已完成置后）
  - 点击条目进入编辑，底部可删除

### 本地提醒

- AlarmManager + 通知渠道（`calendar_reminders`）到点提醒；Android 13+ 在开启提醒时申请 `POST_NOTIFICATIONS` 权限
- 每个日程只登记最近一次待触发提醒，触发后自动续排下一次（重复日程会持续顺延）
- 设备重启、系统时间或时区变化后自动重新登记未来事件的提醒
- 没有精确闹钟权限时自动退化为非精确提醒（`setAndAllowWhileIdle`）

### 数据源抽象

- 农历/节气：`LunarProvider` 接口，当前实现 `LunarJavaProvider` 封装 `cn.6tail:lunar`（纯离线 Java 算法，MIT）
- 法定节假日/调休：`HolidayDataSource` / `HolidayRepository` 接口，`HolidayRepositoryImpl` 按来源顺序叠加（应用私有目录覆盖文件 > 内置 assets），按年缓存，查询时同时探测相邻年份以兼容跨年公告
- 本地更新机制：`HolidayStore.importYearJson(json)` 校验并写入 `filesDir/holidays/YYYY.json` 覆盖内置数据、即时失效缓存；损坏的覆盖文件会自动回退到内置数据
- 日程/待办：`EventRepository` / `TodoRepository` 接口，当前实现为 Room；纯逻辑（重复展开、提醒计划、待办筛选排序分组、搜索转义、周/年网格）与数据层解耦，便于单测

## 技术栈

- Kotlin 2.4.21 + Jetpack Compose（Material3）+ AGP 9.4.1（内置 Kotlin）+ Gradle 9.8.2 + KSP 2.3.12 + Room 2.8.5
- minSdk 26 / compileSdk 36 / targetSdk 36 / JVM 17
- 共享设计库：`com.zenkit:common`（通过 `-PzenkitCommonPath=...` 以 composite build 方式引用，提供 `ZenKitTheme` 与配色、圆角规范）
- 界面默认简体中文（`res/values/strings.xml`），无其他语言资源

## 构建与验证

需要 Android SDK 与本机 JDK 17，且本机存在 `zenkit-common` 仓库：

```bash
# 单元测试（必须通过）
./gradlew :app:testDebugUnitTest -PzenkitCommonPath=F:/code/h1s97x/zenkit-common

# 构建 Debug APK
./gradlew :app:assembleDebug -PzenkitCommonPath=F:/code/h1s97x/zenkit-common
```

Debug APK 输出在 `app/build/outputs/apk/debug/app-debug.apk`。

当前验证结果：

- `:app:testDebugUnitTest`：13 个测试类、96 个用例全部通过
- `:app:assembleDebug`：构建成功

## 单元测试覆盖

| 测试类 | 覆盖内容 |
| --- | --- |
| `LunarJavaProviderTest` | 春节/闰月/节气/主要农历节日转换、白名单过滤、普通日期、非法日期容错 |
| `MonthGridTest` | 周一开头网格起点、固定 42 格、今天标记、相邻月归属、闰年各月天数 |
| `WeekGridTest` | 周起始（周一起）、周结束、7 天连续构建、今天标记与跨周判断 |
| `YearGridTest` | 12 个月顺序、每月 42 格、今天只落在所属月份、相邻月补位、闰年 2 月 29 日 |
| `CalendarLabelResolverTest` | 节日 > 节气 > 初一月名 > 农历日名 的文字优先级、休/班角标、农历详情与年份文案、农历数据缺失时的降级 |
| `HolidayJsonParserTest` | holiday-cn 格式解析、字段缺失/类型错误/日期非法时的中文报错、内置 JSON 解析器转义与异常 |
| `BundledHolidayDataTest` | 校验 `assets/holidays` 中 2025/2026/2027 真实数据的年份、天数、唯一性、休/班示例 |
| `HolidayRepositoryTest` | 多来源优先级、损坏覆盖回退、按年缓存与失效、跨年探测 |
| `EventValidatorAndReminderTest` | 日程校验规则（标题/时间/提醒/重复）、提醒预设、多提醒取最早触发、重复日程下一次提醒、提醒编解码去重 |
| `RecurrenceExpanderTest` | 非重复边界、每天/每周/自定义间隔、月末钳制（1/31 → 2/28）、闰年 2/29、截止日期含当天、跨天全天/定时跨度、远期起始跳过、数量上限 |
| `ReminderCodecSearchTest` | 提醒列表编码/解码/往返、搜索关键字 LIKE 转义（`%` `_` `\`）、空白裁剪 |
| `EventTimeTest` | 日起止边界、默认开始时间、重叠/跨天日期展开、全天文案、日期/周范围中文文案、24 小时制与不受系统 Locale 影响 |
| `TodoRulesTest` | 待办校验、各筛选项边界、隐藏已完成、按时间/按优先级排序、日期分组归类与固定组序 |

## 目录结构

```text
app/src/main/kotlin/com/zenkit/calendar/
  MainActivity.kt              入口 Activity（页面路由：日历 / 待办 / 编辑 / 搜索）
  CalendarApplication.kt       依赖容器（数据库、农历、节假日、提醒调度）
  domain/lunar/                农历/节气模型与 LunarProvider 抽象、lunar-java 实现
  domain/holiday/              节假日模型、零依赖 JSON 解析器、多来源仓库
  domain/event/                日程模型、时间计算、重复规则与展开、提醒计划与编解码、搜索转义、校验
  domain/todo/                 待办模型、筛选/排序/分组规则、校验
  domain/calendar/             月/周/年网格、格子文字/角标解析
  data/local/                  Room 实体、DAO、数据库单例与迁移
  data/                        RoomEventRepository、RoomTodoRepository、HolidayStore（assets + filesDir 覆盖）
  data/holiday/
  reminder/                    AlarmManager 调度、通知渠道、提醒/开机广播接收器
  ui/                          Compose 界面（月/周/日/年视图、待办、搜索、编辑页、日期时间选择）、ViewModel
app/src/main/assets/holidays/  内置年度节假日 JSON：2025.json / 2026.json / 2027.json
app/schemas/                   Room 导出的数据库 schema（v2）
app/src/test/java/...          JVM 单元测试
licenses/                      第三方许可全文
THIRD_PARTY_NOTICES.md         第三方组件与数据来源说明
```

## 权限说明

- `POST_NOTIFICATIONS`：Android 13+ 发送日程提醒通知
- `SCHEDULE_EXACT_ALARM`：尽量准点提醒；未授予时退化为非精确提醒
- `RECEIVE_BOOT_COMPLETED`：重启后重新登记提醒
- 不申请 `INTERNET`，应用完全离线运行

## 已知限制与未完成项

- 本轮未做（用户明确放到下一轮）：订阅内容（黄历、历史上的今天、天气卡）、ICS 导入导出、CalDAV 同步
- 重复日程的编辑与删除作用于整个系列，暂不支持「仅此次」例外
- 提醒采用单闹钟串行续排：同一日程的多次提醒按最早未触发的先后触发，适合离线本地场景，不保证精确到秒
- 内置节假日数据仅覆盖 2025–2027 年；2028 年及之后需要随版本补充 `assets/holidays/YYYY.json`，或在运行时通过 `HolidayStore.importYearJson` 导入（尚未提供 UI 入口）
- 仅针对竖屏布局；尚未在真机/模拟器上进行 UI 人工验收（当前仅完成单元测试与 APK 构建验证）
- 桌面小组件、待办提醒/重复待办尚未实现

## 第三方许可

- `cn.6tail:lunar:1.8.1`（lunar-java）— MIT，见 `licenses/lunar-java-LICENSE.txt`
- holiday-cn 节假日数据（NateScarlet）— MIT，见 `licenses/holiday-cn-LICENSE.txt`
- 内置数据年份：2025、2026、2027

详见 `THIRD_PARTY_NOTICES.md`。

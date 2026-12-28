# ZenKit Calendar（日历）

Android 原生、全中文、离线可用的日历应用：月视图叠加农历、节气、法定节假日与调休标记，日程仅保存在本机 Room 数据库，提醒完全本地化，不依赖 GMS / Google 服务 / Firebase / 广告 / 统计，也不需要任何付费数据源或联网权限。

## 功能（MVP）

- 月视图
  - 周一开头的 6×7 网格，显示公历日期与农历/节气/节日文字（优先级：农历节日 > 节气 > 农历初一显示月名 > 农历日名）
  - 法定节假日角标「休」（红）与调休上班角标「班」（灰），数据来自内置的 holiday-cn 年度 JSON
  - 有日程的日期显示圆点；周末日期使用柔和红色；非本月日期淡化显示
  - 顶部显示公历月份与「农历丙午(马)年」副标题；「今天」按钮一键回到今天
- 日程管理
  - 新建 / 编辑 / 删除日程：标题、开始与结束日期时间（24 小时制）、备注、可选提醒（不提醒 / 准时 / 提前 5、15、30 分钟 / 1 小时 / 1 天）
  - 日期、时间使用系统原生单选对话框；跨天日程在覆盖的每一天都会显示
  - 选中某天后在下方列表查看当日日程，点击日程卡片进入编辑；删除前有二次确认
  - 保存前做输入校验：标题不能为空、结束时间必须晚于开始时间、提醒分钟数不能为负
- 本地持久化
  - 日程存储在 Room 数据库（`zenkit-calendar.db`），无网络权限
- 本地提醒
  - AlarmManager + 通知渠道（`calendar_reminders`）到点提醒；Android 13+ 在开启提醒时申请 `POST_NOTIFICATIONS` 权限
  - 设备重启、系统时间或时区变化后自动重新登记未来事件的提醒
  - 没有精确闹钟权限时自动退化为非精确提醒（`setAndAllowWhileIdle`）
- 数据源抽象
  - 农历/节气：`LunarProvider` 接口，当前实现 `LunarJavaProvider` 封装 `cn.6tail:lunar`（纯离线 Java 算法，MIT）
  - 法定节假日/调休：`HolidayDataSource` / `HolidayRepository` 接口，`HolidayRepositoryImpl` 按来源顺序叠加（应用私有目录覆盖文件 > 内置 assets），按年缓存，查询时同时探测相邻年份以兼容跨年公告
  - 本地更新机制：`HolidayStore.importYearJson(json)` 校验并写入 `filesDir/holidays/YYYY.json` 覆盖内置数据、即时失效缓存；损坏的覆盖文件会自动回退到内置数据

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

- `:app:testDebugUnitTest`：8 个测试类、49 个用例全部通过
- `:app:assembleDebug`：构建成功

## 单元测试覆盖

| 测试类 | 覆盖内容 |
| --- | --- |
| `LunarJavaProviderTest` | 春节/闰月/节气/主要农历节日转换、白名单过滤、普通日期、非法日期容错 |
| `MonthGridTest` | 周一开头网格起点、固定 42 格、今天标记、相邻月归属、闰年各月天数 |
| `CalendarLabelResolverTest` | 节日 > 节气 > 初一月名 > 农历日名 的文字优先级、休/班角标、农历详情与年份文案、农历数据缺失时的降级 |
| `HolidayJsonParserTest` | holiday-cn 格式解析、字段缺失/类型错误/日期非法时的中文报错、内置 JSON 解析器转义与异常 |
| `BundledHolidayDataTest` | 校验 `assets/holidays` 中 2025/2026/2027 真实数据的年份、天数、唯一性、休/班示例 |
| `HolidayRepositoryTest` | 多来源优先级、损坏覆盖回退、按年缓存与失效、跨年探测 |
| `EventValidatorAndReminderTest` | 日程校验规则、提醒预设、提醒触发时间与是否需要调度 |
| `EventTimeTest` | 日起止边界、默认开始时间、重叠/跨天日期展开、24 小时制与中文文案、不受系统 Locale 影响 |

## 目录结构

```text
app/src/main/kotlin/com/zenkit/calendar/
  MainActivity.kt              入口 Activity（Compose 宿主、通知点击跳转）
  CalendarApplication.kt       依赖容器（数据库、农历、节假日、提醒调度）
  domain/lunar/                农历/节气模型与 LunarProvider 抽象、lunar-java 实现
  domain/holiday/              节假日模型、零依赖 JSON 解析器、多来源仓库
  domain/event/                日程模型、校验、提醒计划、时间计算与 24 小时制文案
  domain/calendar/             月视图网格、格子文字/角标解析
  data/local/                  Room 实体、DAO、数据库单例
  data/                        RoomEventRepository、HolidayStore（assets + filesDir 覆盖）
  data/holiday/
  reminder/                    AlarmManager 调度、通知渠道、提醒/开机广播接收器
  ui/                          Compose 界面（月视图、当日日程、编辑页）、原生日期时间选择、ViewModel
app/src/main/assets/holidays/  内置年度节假日 JSON：2025.json / 2026.json / 2027.json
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

- 仅实现月视图；暂无周/日视图、日程搜索、重复日程、日历导入导出、桌面小组件
- 内置节假日数据仅覆盖 2025–2027 年；2028 年及之后需要随版本补充 `assets/holidays/YYYY.json`，或在运行时通过 `HolidayStore.importYearJson` 导入（尚未提供 UI 入口）
- 提醒依赖系统 AlarmManager 与通知权限，受厂商省电策略影响不保证精确到秒
- 仅针对竖屏布局；尚未在真机/模拟器上进行 UI 人工验收（当前仅完成单元测试与 APK 构建验证）

## 第三方许可

- `cn.6tail:lunar:1.8.1`（lunar-java）— MIT，见 `licenses/lunar-java-LICENSE.txt`
- holiday-cn 节假日数据（NateScarlet）— MIT，见 `licenses/holiday-cn-LICENSE.txt`
- 内置数据年份：2025、2026、2027

详见 `THIRD_PARTY_NOTICES.md`。

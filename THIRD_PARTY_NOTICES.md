# Third-Party Notices

ZenKit Calendar 使用或打包了以下第三方组件与数据，许可证均与本项目兼容：

| 组件 | 版本/范围 | 用途 | 许可证 | 许可全文 |
| --- | --- | --- | --- | --- |
| [cn.6tail:lunar](https://github.com/6tail/lunar-java)（lunar-java） | 1.8.1 | 离线农历、节气、干支与农历节日计算 | MIT | `licenses/lunar-java-LICENSE.txt` |
| [holiday-cn](https://github.com/NateScarlet/holiday-cn)（NateScarlet） | 2025、2026、2027 年度 JSON | 中国法定节假日与调休上班日数据（打包于 `app/src/main/assets/holidays/`） | MIT | `licenses/holiday-cn-LICENSE.txt` |

其他间接依赖：

- Kotlin 标准库、AndroidX（Compose、Room、Lifecycle、Activity）等均为 Apache License 2.0，通过 Maven 依赖引入，未修改源码。
- 应用不包含 GMS / Google 服务 / Firebase / 广告 / 统计 SDK，不依赖任何付费数据源。

## 数据更新说明

holiday-cn 数据按年发布，仅包含已公布的年度安排。本项目在 `app/src/main/assets/holidays/` 内置了 2025–2027 年数据；后续年份可：

1. 从 holiday-cn 项目获取对应年份的 `YYYY.json` 并放入 `app/src/main/assets/holidays/` 后发版；
2. 或在运行时通过 `HolidayStore.importYearJson(json)` 写入应用私有目录 `filesDir/holidays/YYYY.json` 覆盖内置数据（文件需保持 holiday-cn 的 JSON 格式，许可证仍为 MIT）。

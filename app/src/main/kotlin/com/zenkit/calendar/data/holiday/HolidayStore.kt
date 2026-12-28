package com.zenkit.calendar.data.holiday

import android.content.Context
import android.content.res.AssetManager
import com.zenkit.calendar.domain.holiday.HolidayDataSource
import com.zenkit.calendar.domain.holiday.HolidayJsonParser
import com.zenkit.calendar.domain.holiday.HolidayRepository
import com.zenkit.calendar.domain.holiday.HolidayRepositoryImpl
import com.zenkit.calendar.domain.holiday.HolidayYear
import java.io.File

/** 内置在 assets/holidays 下的年度数据（随版本打包）。 */
class AssetHolidayDataSource(
    private val assets: AssetManager,
    private val dir: String = "holidays",
) : HolidayDataSource {
    override fun readYear(year: Int): String? = runCatching {
        assets.open("$dir/$year.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
    }.getOrNull()
}

/** 应用私有目录下的覆盖文件（filesDir/holidays/YYYY.json），用于后续本地更新节假日数据。 */
class FileHolidayDataSource(private val dir: File) : HolidayDataSource {
    override fun readYear(year: Int): String? {
        val file = File(dir, "$year.json")
        if (!file.isFile) return null
        return runCatching { file.readText(Charsets.UTF_8) }.getOrNull()
    }
}

class HolidayStore(context: Context) {

    private val overrideDir = File(context.filesDir, "holidays").apply { mkdirs() }
    private val repositoryImpl = HolidayRepositoryImpl(
        listOf(
            FileHolidayDataSource(overrideDir),
            AssetHolidayDataSource(context.applicationContext.assets),
        ),
    )

    val repository: HolidayRepository = repositoryImpl

    /**
     * 导入一份年度 JSON（holiday-cn 格式）到本地覆盖目录，并让缓存失效。
     * 后续可接到“从本地文件 / 自有静态服务更新”的入口。
     */
    fun importYearJson(json: String): Result<HolidayYear> = runCatching {
        val parsed = HolidayJsonParser.parse(json)
        File(overrideDir, "${parsed.year}.json").writeText(json, Charsets.UTF_8)
        repositoryImpl.invalidateCache(parsed.year)
        parsed
    }
}

package com.zenkit.calendar.domain.holiday

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HolidayJsonParserTest {

    @Test
    fun `parses holiday-cn document`() {
        val json = """
            {
              "${'$'}schema": "https://example.invalid/schema.json",
              "year": 2026,
              "papers": ["https://example.invalid/notice.html"],
              "days": [
                {"name": "元旦", "date": "2026-01-01", "isOffDay": true},
                {"name": "元旦", "date": "2026-01-04", "isOffDay": false}
              ]
            }
        """.trimIndent()
        val year = HolidayJsonParser.parse(json)
        assertEquals(2026, year.year)
        assertEquals(listOf("https://example.invalid/notice.html"), year.papers)
        assertEquals(
            listOf(
                HolidayDay(LocalDate.of(2026, 1, 1), "元旦", true),
                HolidayDay(LocalDate.of(2026, 1, 4), "元旦", false),
            ),
            year.days,
        )
    }

    @Test
    fun `papers is optional`() {
        val year = HolidayJsonParser.parse("""{"year": 2026, "days": []}""")
        assertEquals(2026, year.year)
        assertTrue(year.days.isEmpty())
        assertTrue(year.papers.isEmpty())
    }

    @Test
    fun `rejects missing or malformed fields with clear messages`() {
        val cases = mapOf(
            "[]" to "根节点",
            """{"days": []}""" to "year",
            """{"year": 2026}""" to "days",
            """{"year": 2026, "days": [1]}""" to "days[0]",
            """{"year": 2026, "days": [{"date": "2026-01-01", "isOffDay": true}]}""" to "name",
            """{"year": 2026, "days": [{"name": "元旦", "isOffDay": true}]}""" to "date",
            """{"year": 2026, "days": [{"name": "元旦", "date": "2026/01/01", "isOffDay": true}]}""" to "日期格式",
            """{"year": 2026, "days": [{"name": "元旦", "date": "2026-01-01"}]}""" to "isOffDay",
            """{"year": 2026, "days": [{"name": "元旦", "date": "2026-01-01", "isOffDay": "yes"}]}""" to "isOffDay",
        )
        cases.forEach { (json, expectedFragment) ->
            val error = assertFailsWith<IllegalArgumentException>("应拒绝: $json") {
                HolidayJsonParser.parse(json)
            }
            assertTrue(
                error.message?.contains(expectedFragment) == true,
                "错误信息应包含「$expectedFragment」，实际为「${error.message}」",
            )
        }
    }

    @Test
    fun `mini json handles escapes unicode numbers and literals`() {
        val value = MiniJson.parse(
            """{"s": "a\"b\\c\n\u5143\u65e6", "i": -42, "d": 2.5, "e": 1e3, "t": true, "f": false, "n": null, "arr": [1, "x"]}""",
        ) as Map<*, *>
        assertEquals("a\"b\\c\n元旦", value["s"])
        assertEquals(-42L, value["i"])
        assertEquals(2.5, value["d"])
        assertEquals(1000.0, value["e"])
        assertEquals(true, value["t"])
        assertEquals(false, value["f"])
        assertTrue(value.containsKey("n"))
        assertNull(value["n"])
        assertEquals(listOf(1L, "x"), value["arr"])
    }

    @Test
    fun `mini json rejects malformed documents`() {
        assertFailsWith<IllegalArgumentException> { MiniJson.parse("{") }
        assertFailsWith<IllegalArgumentException> { MiniJson.parse("""{"a": 1} extra""") }
        assertFailsWith<IllegalArgumentException> { MiniJson.parse("""{"a" 1}""") }
        assertFailsWith<IllegalArgumentException> { MiniJson.parse("\"unterminated") }
        assertFailsWith<IllegalArgumentException> { MiniJson.parse("[1,]") }
        assertFailsWith<IllegalArgumentException> { MiniJson.parse("") }
    }
}

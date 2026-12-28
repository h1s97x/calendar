package com.zenkit.calendar.domain.holiday

/**
 * 够用即可的 JSON 解析器：只解析节假日 JSON 用到的 JSON 子集，零第三方依赖，
 * 保证 JVM 单元测试与 Android 运行时行为一致。
 */
internal object MiniJson {

    fun parse(text: String): Any? {
        val parser = Parser(text)
        val value = parser.readValue()
        parser.skipWhitespace()
        if (!parser.isAtEnd()) parser.fail("JSON 末尾存在多余内容")
        return value
    }

    private class Parser(private val src: String) {
        private var pos = 0

        fun isAtEnd() = pos >= src.length

        fun fail(message: String): Nothing = throw IllegalArgumentException("$message（位置 $pos）")

        fun skipWhitespace() {
            while (!isAtEnd() && src[pos].let { it == ' ' || it == '\n' || it == '\r' || it == '\t' }) pos++
        }

        fun readValue(): Any? {
            skipWhitespace()
            if (isAtEnd()) fail("JSON 意外结束")
            return when (val c = src[pos]) {
                '{' -> readObject()
                '[' -> readArray()
                '"' -> readString()
                't' -> readLiteral("true", true)
                'f' -> readLiteral("false", false)
                'n' -> readLiteral("null", null)
                '-', in '0'..'9' -> readNumber()
                else -> fail("非法字符 '$c'")
            }
        }

        private fun readObject(): Map<String, Any?> {
            pos++ // {
            val result = LinkedHashMap<String, Any?>()
            skipWhitespace()
            if (peek() == '}') { pos++; return result }
            while (true) {
                skipWhitespace()
                if (peek() != '"') fail("对象的键必须是字符串")
                val key = readString()
                skipWhitespace()
                expect(':')
                result[key] = readValue()
                skipWhitespace()
                when (peek()) {
                    ',' -> pos++
                    '}' -> { pos++; return result }
                    else -> fail("对象中缺少 ',' 或 '}'")
                }
            }
        }

        private fun readArray(): List<Any?> {
            pos++ // [
            val result = ArrayList<Any?>()
            skipWhitespace()
            if (peek() == ']') { pos++; return result }
            while (true) {
                result.add(readValue())
                skipWhitespace()
                when (peek()) {
                    ',' -> pos++
                    ']' -> { pos++; return result }
                    else -> fail("数组中缺少 ',' 或 ']'")
                }
            }
        }

        private fun readString(): String {
            pos++ // opening quote
            val sb = StringBuilder()
            while (true) {
                if (isAtEnd()) fail("字符串未闭合")
                when (val c = src[pos++]) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (isAtEnd()) fail("转义序列未完成")
                        when (val esc = src[pos++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (pos + 4 > src.length) fail("\\u 转义长度不足")
                                val hex = src.substring(pos, pos + 4)
                                val code = hex.toIntOrNull(16) ?: fail("非法 \\u 转义: $hex")
                                sb.append(code.toChar())
                                pos += 4
                            }
                            else -> fail("不支持的转义 '\\$esc'")
                        }
                    }
                    else -> sb.append(c)
                }
            }
        }

        private fun readNumber(): Number {
            val start = pos
            if (peek() == '-') pos++
            while (!isAtEnd() && src[pos].isDigit()) pos++
            var isFloat = false
            if (peek() == '.') {
                isFloat = true
                pos++
                while (!isAtEnd() && src[pos].isDigit()) pos++
            }
            if (peek() == 'e' || peek() == 'E') {
                isFloat = true
                pos++
                if (peek() == '+' || peek() == '-') pos++
                while (!isAtEnd() && src[pos].isDigit()) pos++
            }
            val raw = src.substring(start, pos)
            return if (isFloat) raw.toDoubleOrNull() ?: fail("非法数字 $raw")
            else raw.toLongOrNull() ?: fail("非法数字 $raw")
        }

        private fun readLiteral(word: String, value: Any?): Any? {
            if (!src.startsWith(word, pos)) fail("非法字面量")
            pos += word.length
            return value
        }

        private fun expect(c: Char) {
            if (peek() != c) fail("缺少 '$c'")
            pos++
        }

        private fun peek(): Char? = if (isAtEnd()) null else src[pos]
    }
}

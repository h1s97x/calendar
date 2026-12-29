package com.zenkit.calendar.ui

import kotlin.test.Test
import kotlin.test.assertEquals

class UiMetricsTest {

    @Test
    fun defaultFontScaleKeepsBaseHeight() {
        assertEquals(42, scaledHeightDp(42, 1f))
        assertEquals(56, scaledHeightDp(56, 1f))
        assertEquals(64, scaledHeightDp(64, 1f))
    }

    @Test
    fun smallerFontScaleNeverShrinksFixedHeight() {
        // 字体调小时容器不缩小，保证触控热区不退化
        assertEquals(42, scaledHeightDp(42, 0.85f))
        assertEquals(56, scaledHeightDp(56, 0.5f))
    }

    @Test
    fun largerFontScaleExpandsHeightAndRoundsUp() {
        assertEquals(55, scaledHeightDp(42, 1.3f))
        assertEquals(73, scaledHeightDp(56, 1.3f))
        assertEquals(84, scaledHeightDp(64, 1.3f))
        // 向上取整，避免小数像素把最后一行文字裁掉
        assertEquals(130, scaledHeightDp(100, 1.295f))
    }

    @Test
    fun expansionIsCappedAtOneAndHalf() {
        assertEquals(63, scaledHeightDp(42, 2f))
        assertEquals(84, scaledHeightDp(56, 2f))
        assertEquals(96, scaledHeightDp(64, 3f))
    }

    @Test
    fun nonPositiveBaseHeightStaysZero() {
        assertEquals(0, scaledHeightDp(0, 1.3f))
        assertEquals(0, scaledHeightDp(-10, 1.3f))
    }
}

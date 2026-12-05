package com.octopmobile.app.ui.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class ContentSettingsFormattingTest {

    @Test
    fun formatsTokenCountsInWanAndYi() {
        assertEquals("3,609", formatTokenCount(3_609))
        assertEquals("25.7万", formatTokenCount(256_893))
        assertEquals("2776万", formatTokenCount(27_757_788))
        assertEquals("1.08亿", formatTokenCount(108_000_000))
    }

    @Test
    fun formatsUsagePercentages() {
        assertEquals("<1%", formatPercent(1, 1_000))
        assertEquals("73%", formatPercent(73, 100))
        assertEquals("100%", formatPercent(100, 100))
        assertEquals("0%", formatPercent(0, 100))
    }

    @Test
    fun formatsKnowledgeByteSizes() {
        assertEquals("1.5 KB", formatByteSize(1_536))
        assertEquals("1.0 MB", formatByteSize(1_048_576))
    }
}

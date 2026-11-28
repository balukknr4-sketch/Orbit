package com.example

import com.example.model.SearchEngine
import com.example.util.UrlUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlUtilsTest {

    @Test
    fun `resolveInputToUrl preserves explicit https url`() {
        val resolved = UrlUtils.resolveInputToUrl("https://example.com/docs", SearchEngine.GOOGLE)
        assertEquals("https://example.com/docs", resolved)
    }

    @Test
    fun `resolveInputToUrl prepends https to bare domain`() {
        val resolved = UrlUtils.resolveInputToUrl("wikipedia.org", SearchEngine.DUCKDUCKGO)
        assertEquals("https://wikipedia.org", resolved)
    }

    @Test
    fun `resolveInputToUrl converts search query using active engine`() {
        val resolved = UrlUtils.resolveInputToUrl("kotlin compose browser", SearchEngine.DUCKDUCKGO)
        assertEquals("https://duckduckgo.com/?q=kotlin+compose+browser", resolved)
    }

    @Test
    fun `extractDisplayHost strips www prefix`() {
        assertEquals("bbc.com", UrlUtils.extractDisplayHost("https://www.bbc.com/news"))
    }

    @Test
    fun `isSecureUrl distinguishes https and http`() {
        assertTrue(UrlUtils.isSecureUrl("https://github.com"))
        assertFalse(UrlUtils.isSecureUrl("http://neverssl.com"))
    }
}

package com.aven.core.network.supabase

import org.junit.Assert.assertEquals
import org.junit.Test

class SupabaseSearchEscapeTest {

    @Test
    fun `plain term is unchanged`() {
        assertEquals("tikhi", escapeLikePattern("tikhi"))
    }

    @Test
    fun `percent wildcard is escaped`() {
        assertEquals("100\\%", escapeLikePattern("100%"))
    }

    @Test
    fun `underscore wildcard is escaped`() {
        assertEquals("a\\_b", escapeLikePattern("a_b"))
    }

    @Test
    fun `backslash is escaped first`() {
        assertEquals("a\\\\b", escapeLikePattern("a\\b"))
        assertEquals("\\\\\\%", escapeLikePattern("\\%"))
    }

    @Test
    fun `combined wildcards are all escaped`() {
        assertEquals("\\%\\_\\\\", escapeLikePattern("%_\\"))
    }
}

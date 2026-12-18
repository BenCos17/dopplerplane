package com.jarvisdiscordbot.dopplerplane

import com.jarvisdiscordbot.dopplerplane.data.AdsbRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdsbRepositoryTest {

    @Test
    fun testUpdateBaseUrlDoesNotCrashOnInvalidOrEmptyStrings() {
        val repo = AdsbRepository("http://10.0.2.2:8000/")

        // Partial keystrokes or empty input should not throw an exception
        assertFalse(repo.updateBaseUrl(""))
        assertEquals("http://10.0.2.2:8000/", repo.getBaseUrl())

        assertFalse(repo.updateBaseUrl("http://"))
        assertEquals("http://10.0.2.2:8000/", repo.getBaseUrl())

        assertFalse(repo.updateBaseUrl("8000http:"))
        assertEquals("http://10.0.2.2:8000/", repo.getBaseUrl())

        // Valid localhost URL should map to 10.0.2.2 for Android emulator
        assertTrue(repo.updateBaseUrl("http://localhost:8000"))
        assertEquals("http://10.0.2.2:8000/", repo.getBaseUrl())
    }
}

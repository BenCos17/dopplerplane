package com.jarvisdiscordbot.dopplerplane

import com.jarvisdiscordbot.dopplerplane.data.isVersionNewer
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseVersionTest {

    @Test
    fun installedVersionMatchesReleaseTag() {
        assertFalse(isVersionNewer("1.0.17", "v1.0.17"))
    }

    @Test
    fun olderInstalledVersionIsBehindRelease() {
        assertTrue(isVersionNewer("1.0.16", "v1.0.17"))
    }

    @Test
    fun newerInstalledVersionIsNotBehindRelease() {
        assertFalse(isVersionNewer("1.0.18", "v1.0.17"))
    }

    @Test
    fun missingPatchVersionIsTreatedAsZero() {
        assertTrue(isVersionNewer("1.0", "v1.0.1"))
    }

    @Test
    fun acceptsPrefixedAndSuffixedVersionNames() {
        assertFalse(isVersionNewer("DopplerPlane v1.0.19 (19)", "v1.0.19"))
        assertTrue(isVersionNewer("DopplerPlane-v1.0.18-debug", "v1.0.19"))
    }
}

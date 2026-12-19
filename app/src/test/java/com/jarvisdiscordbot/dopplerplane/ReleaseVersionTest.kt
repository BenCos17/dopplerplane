package com.jarvisdiscordbot.dopplerplane

import com.jarvisdiscordbot.dopplerplane.data.isVersionNewer
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseVersionTest {

    @Test
    fun installedVersionMatchesReleaseTag() {
        assertFalse(isVersionNewer("1.0.17", "v1.0.17") == true)
    }

    @Test
    fun olderInstalledVersionIsBehindRelease() {
        assertTrue(isVersionNewer("1.0.16", "v1.0.17") == true)
    }

    @Test
    fun newerInstalledVersionIsNotBehindRelease() {
        assertFalse(isVersionNewer("1.0.18", "v1.0.17") == true)
    }

    @Test
    fun missingPatchVersionIsTreatedAsZero() {
        assertTrue(isVersionNewer("1.0", "v1.0.1") == true)
    }

    @Test
    fun acceptsPrefixedAndSuffixedVersionNames() {
        assertFalse(isVersionNewer("DopplerPlane release v1.0.19 (19)", "v1.0.19") == true)
        assertTrue(isVersionNewer("DopplerPlane-v1.0.18-debug (18)", "1.0.19") == true)
    }

    @Test
    fun releaseTagMustUseThreeNumericComponents() {
        assertNull(isVersionNewer("1.0.18", "release-1.0.19"))
        assertNull(isVersionNewer("1.0.18", "v1.0"))
    }
}

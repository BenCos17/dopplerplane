package com.jarvisdiscordbot.dopplerplane.data

private val INSTALLED_VERSION_PATTERN =
    Regex("""(?<![\d.])v?(\d+(?:\.\d+){1,2})(?![\d.])""", RegexOption.IGNORE_CASE)
private val RELEASE_TAG_PATTERN = Regex("""^v?(\d+)\.(\d+)\.(\d+)$""", RegexOption.IGNORE_CASE)

internal fun isVersionNewer(installedVersion: String, releaseTag: String): Boolean? {
    val installed = parseInstalledVersion(installedVersion) ?: return null
    val release = parseReleaseTag(releaseTag) ?: return null
    for (index in installed.indices) {
        if (release[index] != installed[index]) {
            return release[index] > installed[index]
        }
    }
    return false
}

private fun parseInstalledVersion(version: String): List<Int>? {
    val versionNumber = INSTALLED_VERSION_PATTERN.find(version)?.groupValues?.get(1) ?: return null
    val parts = versionNumber.split('.').map { it.toIntOrNull() ?: return null }
    return (parts + listOf(0, 0)).take(3)
}

private fun parseReleaseTag(tag: String): List<Int>? {
    val match = RELEASE_TAG_PATTERN.matchEntire(tag.trim()) ?: return null
    return (1..3).map { index -> match.groupValues[index].toIntOrNull() ?: return null }
}

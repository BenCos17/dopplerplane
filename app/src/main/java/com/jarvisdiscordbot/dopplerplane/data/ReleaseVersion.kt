package com.jarvisdiscordbot.dopplerplane.data

private val VERSION_PATTERN = Regex(
    """^\s*(?:[A-Za-z][A-Za-z0-9 _-]*?[\s:_-]+)?v?(\d+)(?:\.(\d+))?(?:\.(\d+))?(?:[-+_][A-Za-z0-9.+_-]+|\s+\([^)]*\))?\s*$""",
    RegexOption.IGNORE_CASE
)

internal fun isVersionNewer(installedVersion: String, releaseTag: String): Boolean {
    val installed = parseVersion(installedVersion)
    val release = parseVersion(releaseTag)
    for (index in installed.indices) {
        if (release[index] != installed[index]) {
            return release[index] > installed[index]
        }
    }
    return false
}

private fun parseVersion(version: String): List<Int> {
    val match = VERSION_PATTERN.matchEntire(version)
        ?: throw IllegalArgumentException("Unsupported version format: $version")
    return (1..3).map { index ->
        match.groups[index]?.value?.toIntOrNull() ?: 0
    }
}

package com.metrolist.shared.update

data class ReleaseVersion(
    val major: Int,
    val minor: Int,
    val patch: Int,
    val prerelease: List<String>,
) : Comparable<ReleaseVersion> {
    val isStable: Boolean get() = prerelease.isEmpty()
    val isPreRelease: Boolean get() = prerelease.isNotEmpty()

    override fun compareTo(other: ReleaseVersion): Int {
        major.compareTo(other.major).takeIf { it != 0 }?.let { return it }
        minor.compareTo(other.minor).takeIf { it != 0 }?.let { return it }
        patch.compareTo(other.patch).takeIf { it != 0 }?.let { return it }
        if (prerelease.isEmpty() && other.prerelease.isNotEmpty()) return 1
        if (prerelease.isNotEmpty() && other.prerelease.isEmpty()) return -1
        repeat(maxOf(prerelease.size, other.prerelease.size)) { index ->
            val left = prerelease.getOrNull(index) ?: return -1
            val right = other.prerelease.getOrNull(index) ?: return 1
            val leftNumber = left.toIntOrNull()
            val rightNumber = right.toIntOrNull()
            val comparison =
                when {
                    leftNumber != null && rightNumber != null -> leftNumber.compareTo(rightNumber)
                    leftNumber != null -> -1
                    rightNumber != null -> 1
                    else -> left.compareTo(right, ignoreCase = true)
                }
            if (comparison != 0) return comparison
        }
        return 0
    }

    companion object {
        private val pattern =
            Regex("^[vV]?(0|[1-9]\\d*)\\.(0|[1-9]\\d*)\\.(0|[1-9]\\d*)(?:-([0-9A-Za-z.-]+))?(?:\\+[0-9A-Za-z.-]+)?$")
        private val compactPreReleasePattern = Regex("(?i)^(alpha|beta|rc)[._-]?([0-9]+)(?=[.-]|$)")
        private val preReleaseTagMarkers = listOf("-rc", "-beta", "-alpha")

        fun hasPreReleaseTagMarker(tagName: String): Boolean =
            preReleaseTagMarkers.any { marker -> tagName.contains(marker, ignoreCase = true) }

        fun parse(value: String): ReleaseVersion? {
            val trimmed = value.trim()
            val match = pattern.matchEntire(trimmed) ?: return null
            val rawPreRelease = match.groupValues[4]
            val parsedPreRelease =
                if (rawPreRelease.isEmpty()) {
                    emptyList()
                } else {
                    val normalized =
                        rawPreRelease
                            .replace(compactPreReleasePattern, "$1.$2")
                            .split('.')
                    if (normalized.any(String::isEmpty)) return null
                    normalized.map(String::lowercase)
                }
            return ReleaseVersion(
                major = match.groupValues[1].toIntOrNull() ?: return null,
                minor = match.groupValues[2].toIntOrNull() ?: return null,
                patch = match.groupValues[3].toIntOrNull() ?: return null,
                prerelease = parsedPreRelease,
            )
        }

        fun compare(
            left: String,
            right: String,
        ): Int? {
            val parsedLeft = parse(left) ?: return null
            val parsedRight = parse(right) ?: return null
            return parsedLeft.compareTo(parsedRight)
        }
    }
}

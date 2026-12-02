package com.yajana.odu.update

data class SemanticVersion(
    val major: Int,
    val minor: Int,
    val patch: Int,
) : Comparable<SemanticVersion> {
    override fun compareTo(other: SemanticVersion): Int {
        if (major != other.major) return major.compareTo(other.major)
        if (minor != other.minor) return minor.compareTo(other.minor)
        return patch.compareTo(other.patch)
    }

    override fun toString(): String = "$major.$minor.$patch"

    fun versionCode(): Int = major * 10_000 + minor * 100 + patch

    companion object {
        private val pattern = Regex("""^[vV]?(\d+)\.(\d+)\.(\d+)$""")

        fun parse(raw: String): SemanticVersion? {
            val match = pattern.matchEntire(raw.trim()) ?: return null
            return SemanticVersion(
                major = match.groupValues[1].toInt(),
                minor = match.groupValues[2].toInt(),
                patch = match.groupValues[3].toInt(),
            )
        }
    }
}

fun isNewerRelease(remoteTag: String, installed: String): Boolean {
    val remote = SemanticVersion.parse(remoteTag) ?: return false
    val local = SemanticVersion.parse(installed) ?: return false
    return remote > local
}

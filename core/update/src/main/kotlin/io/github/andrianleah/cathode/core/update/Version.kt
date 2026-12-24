package io.github.andrianleah.cathode.core.update

/**
 * A release version, from a plain `vX.Y.Z` tag. Its [code] is the APK's version code, `X*10000 + Y*100 + Z`, the same
 * formula the release build uses (build-logic's `versionCodeOf`), so a newer tag is always a higher code.
 */
data class Version(val major: Int, val minor: Int, val patch: Int) : Comparable<Version> {
    val code: Int get() = major * 10_000 + minor * 100 + patch

    /** As people read it: "1.0" for 1.0.0, and "1.0.1". */
    val shown: String get() = if (patch == 0) "$major.$minor" else toString()

    override fun compareTo(other: Version): Int = code.compareTo(other.code)

    override fun toString(): String = "$major.$minor.$patch"

    companion object {
        private val PLAIN = Regex("""v?(\d+)\.(\d+)\.(\d+)""")

        /** Android takes no version code above 2,100,000,000. */
        private const val MAJORS = 200_000

        /** `vX.Y.Z` or `X.Y.Z` with minor and patch below 100; anything else, pre-releases included, is null. */
        fun parse(text: String): Version? {
            val numbers = PLAIN.matchEntire(text.trim())?.groupValues?.drop(1)?.map { it.toIntOrNull() ?: return null }
                ?: return null
            val (major, minor, patch) = numbers
            return Version(major, minor, patch).takeIf { major < MAJORS && minor < 100 && patch < 100 }
        }
    }
}

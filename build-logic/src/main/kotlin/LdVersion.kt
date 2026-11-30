/**
 * Version numbers every packager compares, derived from the catalog `lib` entry.
 * Stage: alphaN = N, betaN = 30 + N, rcN = 60 + N (N in 1..29), final = 99.
 */
data class LdVersion private constructor(val major: Int, val minor: Int, val patch: Int, val stage: Int) {
    val marketing: String get() = "$major.$minor.$patch"
    val code: Int get() = major * 1_000_000 + minor * 10_000 + patch * 100 + stage
    val build: String get() = "$major.$minor.${patch * 100 + stage}"

    companion object {
        private val shape = Regex("""^(0|[1-9]\d*)\.(0|[1-9]\d*)\.(0|[1-9]\d*)(?:-(alpha|beta|rc)([1-9]\d*))?$""")
        private const val FINAL_STAGE = 99
        private const val MAX_PRE_RELEASE = 29
        private const val MAX_MAJOR = 255

        fun parse(lib: String): LdVersion {
            val m = requireNotNull(shape.matchEntire(lib)) { "Not a release version: '$lib'" }
            val (majorText, minorText, patchText, kind, number) = m.destructured
            val major = majorText.toIntOrNull()
            val minor = minorText.toIntOrNull()
            val patch = patchText.toIntOrNull()
            require(major != null && major in 1..MAX_MAJOR) { "Major must be 1..$MAX_MAJOR: '$lib'" }
            require(minor != null && minor in 0..99) { "Minor must be 0..99: '$lib'" }
            require(patch != null && patch in 0..99) { "Patch must be 0..99: '$lib'" }
            val stage = if (kind.isEmpty()) {
                FINAL_STAGE
            } else {
                val n = number.toIntOrNull()
                require(n != null && n in 1..MAX_PRE_RELEASE) { "Pre-release number must be 1..$MAX_PRE_RELEASE: '$lib'" }
                n + when (kind) {
                    "alpha" -> 0
                    "beta" -> 30
                    else -> 60
                }
            }
            return LdVersion(major, minor, patch, stage)
        }
    }
}

package dev.rugved.updora.core

/**
 * Full Semantic Versioning 2.0.0 representation with parsing, comparison,
 * bumping, and Conventional Commit classification.
 *
 * Examples:
 * - `SemVer.parse("v1.2.3")`
 * - `SemVer.parse("2.0.0-beta.1+build.42")`
 * - `SemVer.classifyCommit("feat(ui): add wavy progress ring")` -> [SemVerBump.MINOR]
 */
data class SemVer(
    val major: Int,
    val minor: Int,
    val patch: Int,
    val prerelease: String? = null,
    val buildMetadata: String? = null
) : Comparable<SemVer> {

    init {
        require(major >= 0 && minor >= 0 && patch >= 0) {
            "Version numbers must be non-negative: $major.$minor.$patch"
        }
    }

    /** True for alpha/beta/rc builds; ignores Android build-type suffixes like `-debug`. */
    val isPrerelease: Boolean
        get() {
            val tag = prerelease?.lowercase() ?: return false
            return tag.isNotBlank() && tag != "debug" && tag != "release"
        }

    /** Returns the version without any leading `v` or build metadata. */
    fun normalized(): String = buildString {
        append(major).append('.').append(minor).append('.').append(patch)
        if (!prerelease.isNullOrBlank()) append('-').append(prerelease)
    }

    override fun toString(): String = buildString {
        append(normalized())
        if (!buildMetadata.isNullOrBlank()) append('+').append(buildMetadata)
    }

    /** Bumps this version according to [bump] and clears prerelease/build tags. */
    fun bump(bump: SemVerBump): SemVer = when (bump) {
        SemVerBump.MAJOR -> SemVer(major + 1, 0, 0)
        SemVerBump.MINOR -> SemVer(major, minor + 1, 0)
        SemVerBump.PATCH -> SemVer(major, minor, patch + 1)
        SemVerBump.NONE -> this
    }

    /** Returns a copy tagged with the given prerelease label (e.g. `"beta.1"`). */
    fun withPrerelease(label: String?): SemVer = copy(prerelease = label?.takeIf { it.isNotBlank() })

    override fun compareTo(other: SemVer): Int {
        if (major != other.major) return major.compareTo(other.major)
        if (minor != other.minor) return minor.compareTo(other.minor)
        if (patch != other.patch) return patch.compareTo(other.patch)

        val leftPre = prerelease?.takeIf { isPrerelease }
        val rightPre = other.prerelease?.takeIf { other.isPrerelease }

        // Per SemVer 2.0.0 §11.3, a normal release has higher precedence than a prerelease.
        if (leftPre == null && rightPre == null) return 0
        if (leftPre == null) return 1
        if (rightPre == null) return -1

        val leftParts = leftPre.split('.')
        val rightParts = rightPre.split('.')
        val count = maxOf(leftParts.size, rightParts.size)
        for (i in 0 until count) {
            val l = leftParts.getOrNull(i) ?: return -1
            val r = rightParts.getOrNull(i) ?: return 1
            val ln = l.toIntOrNull()
            val rn = r.toIntOrNull()
            val cmp = when {
                ln != null && rn != null -> ln.compareTo(rn)
                ln != null -> -1 // numeric identifiers always rank lower than alphanumeric
                rn != null -> 1
                else -> l.compareTo(r, ignoreCase = true)
            }
            if (cmp != 0) return cmp
        }
        return 0
    }

    companion object {
        private val SEMVER_REGEX = Regex(
            """^[vV]?(\d+)(?:\.(\d+))?(?:\.(\d+))?(?:-([0-9A-Za-z.-]+))?(?:\+([0-9A-Za-z.-]+))?$"""
        )

        private val BREAKING_HEADER = Regex("""^[a-z]+(\([^)]+\))?!:""")
        private val MINOR_HEADER = Regex("""^feat(\([^)]+\))?:""")
        private val PATCH_HEADER = Regex("""^(fix|perf|refactor|revert)(\([^)]+\))?:""")

        /** Parses a SemVer string, throwing [IllegalArgumentException] on invalid input. */
        fun parse(raw: String): SemVer =
            tryParse(raw) ?: throw IllegalArgumentException("Invalid SemVer string: '$raw'")

        /** Parses a SemVer string leniently (also accepts `1.2` or `v1.2.3-beta.1`), or null. */
        fun tryParse(raw: String): SemVer? {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return null
            val match = SEMVER_REGEX.matchEntire(trimmed) ?: return null
            val major = match.groupValues[1].toIntOrNull() ?: return null
            val minor = match.groupValues[2].toIntOrNull() ?: 0
            val patch = match.groupValues[3].toIntOrNull() ?: 0
            val pre = match.groupValues[4].takeIf { it.isNotBlank() }
            val build = match.groupValues[5].takeIf { it.isNotBlank() }
            return SemVer(major, minor, patch, pre, build)
        }

        /**
         * Determines the SemVer bump implied by a Conventional Commit message.
         *
         * - `BREAKING CHANGE:` footer or `type!:` header -> [SemVerBump.MAJOR]
         * - `feat:` / `feat(scope):` -> [SemVerBump.MINOR]
         * - `fix:` / `perf:` / `refactor:` / `revert:` -> [SemVerBump.PATCH]
         * - `docs:` / `chore:` / `test:` / `ci:` / `style:` -> [SemVerBump.NONE]
         */
        fun classifyCommit(commitMessage: String): SemVerBump {
            val trimmed = commitMessage.trim()
            if (trimmed.isEmpty()) return SemVerBump.NONE
            val header = trimmed.lineSequence().first().trim()
            if (trimmed.contains("BREAKING CHANGE:") || BREAKING_HEADER.containsMatchIn(header)) {
                return SemVerBump.MAJOR
            }
            if (MINOR_HEADER.containsMatchIn(header)) return SemVerBump.MINOR
            if (PATCH_HEADER.containsMatchIn(header)) return SemVerBump.PATCH
            return SemVerBump.NONE
        }

        /** Picks the highest bump required across a list of commit messages and applies it. */
        fun nextVersionFromCommits(current: SemVer, commitMessages: List<String>): SemVer {
            val highest = commitMessages
                .map(::classifyCommit)
                .maxByOrNull { it.priority }
                ?: SemVerBump.NONE
            return current.bump(highest)
        }
    }
}

/** Semantic version bump level ordered by precedence. */
enum class SemVerBump(val priority: Int) {
    NONE(0),
    PATCH(1),
    MINOR(2),
    MAJOR(3)
}

/** Extension interface so apps can swap in custom versioning schemes (e.g. calendar versions). */
interface VersionComparator {
    fun normalize(raw: String): String
    fun compare(first: String, second: String): Int
    fun isNewer(candidate: String, installed: String): Boolean = compare(candidate, installed) > 0
    fun isPrerelease(version: String): Boolean = version.contains('-')
}

/** Default [VersionComparator] backed by [SemVer] (SemVer 2.0.0). */
object SemVerComparator : VersionComparator {
    override fun normalize(raw: String): String {
        val parsed = SemVer.tryParse(raw)
        return parsed?.normalized() ?: raw.trim().removePrefix("v").removePrefix("V").substringBefore('+')
    }

    override fun compare(first: String, second: String): Int {
        val left = SemVer.tryParse(first)
        val right = SemVer.tryParse(second)
        if (left != null && right != null) return left.compareTo(right)
        return normalize(first).compareTo(normalize(second), ignoreCase = true)
    }

    override fun isPrerelease(version: String): Boolean =
        SemVer.tryParse(version)?.isPrerelease ?: false
}

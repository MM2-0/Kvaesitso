package de.mm20.launcher2.search

import de.mm20.launcher2.nativebridge.NativeAccel
import de.mm20.launcher2.search.fuzzy.FzfMatcher

/**
 * How well a search result matches a query, between 0 and 1. Higher is better. Any score of at
 * least [MatchThreshold] is a match.
 */
@JvmInline
value class ResultScore(val score: Float) : Comparable<ResultScore> {

    override fun compareTo(other: ResultScore): Int {
        return score.compareTo(other.score)
    }

    companion object {
        fun from(
            query: String,
            primaryField: String,
        ): ResultScore {
            if (query.isEmpty()) return ResultScore(1f)
            val maxScore = FzfMatcher.maxScoreFor(query)
            return ResultScore(scoreField(query, primaryField, maxScore))
        }

        fun from(
            query: String,
            primaryFields: Iterable<String> = emptyList(),
            secondaryFields: Iterable<String> = emptyList(),
        ): ResultScore {
            // An empty query is a prefix of everything.
            if (query.isEmpty()) return ResultScore(1f)

            val maxScore = FzfMatcher.maxScoreFor(query)
            var bestPrimary = 0f
            for (field in primaryFields) {
                val s = scoreField(query, field, maxScore)
                if (s > bestPrimary) bestPrimary = s
                if (bestPrimary >= 1f) return ResultScore(1f)
            }
            var bestSecondary = 0f
            for (field in secondaryFields) {
                val s = scoreField(query, field, maxScore) * SecondaryFieldFactor
                if (s > bestSecondary) bestSecondary = s
            }
            return ResultScore(maxOf(bestPrimary, bestSecondary))
        }

        /**
         * Fast batch scoring of many primary single-field labels against one normalized [query].
         * Uses a single JNI call into the Zig native engine on Android.
         */
        fun batchScorePrimary(query: String, terms: Array<String>): FloatArray {
            val out = FloatArray(terms.size)
            if (terms.isEmpty()) return out
            if (query.isEmpty()) {
                out.fill(1f)
                return out
            }
            val maxScore = FzfMatcher.maxScoreFor(query)
            if (NativeAccel.batchScoreFields(query, terms, maxScore, out)) {
                return out
            }
            for (i in terms.indices) {
                out[i] = scoreField(query, terms[i], maxScore)
            }
            return out
        }

        fun scoreField(query: String, term: String, maxScore: Int): Float {
            NativeAccel.scoreField(query, term, maxScore)?.let { return it }

            val literal = FzfMatcher.normalizedScore(query, term, maxScore)
            if (literal > 0f) {
                return if (literal >= StrongLiteralThreshold) {
                    lerp(
                        StrongLiteralBand,
                        1f,
                        (literal - StrongLiteralThreshold) / (1f - StrongLiteralThreshold)
                    )
                } else {
                    lerp(WeakLiteralBand, StrongLiteralBand, literal / StrongLiteralThreshold)
                }
            }

            // With only one or two characters, there is nothing to base a correction on.
            if (query.length < MinTypoQueryLength) return 0f

            val similarity = NativeAccel.jaroWinklerFallback(query, term)
            if (similarity < MatchThreshold) return 0f
            // Similarity is only 1 for identical strings, which the literal path has already
            // caught, so this stays below WeakLiteralBand.
            return lerp(
                TypoBand,
                WeakLiteralBand,
                (similarity - MatchThreshold) / (1f - MatchThreshold)
            )
        }

        private fun lerp(start: Float, end: Float, fraction: Float): Float {
            return start + (end - start) * fraction.coerceIn(0f, 1f)
        }

        /**
         * The lowest score that counts as a match.
         */
        internal const val MatchThreshold = 0.8f

        /**
         * Normalized fzf score from which a literal match is considered strong.
         */
        private const val StrongLiteralThreshold = 0.5f

        private const val StrongLiteralBand = 0.95f
        private const val WeakLiteralBand = 0.9f
        private const val TypoBand = MatchThreshold

        private const val MinTypoQueryLength = 3

        /**
         * How much a match on a secondary field is worth relative to the same match on a primary
         * field.
         */
        private const val SecondaryFieldFactor = 0.8f

        val Zero = ResultScore(0f)

        /**
         * No score has been computed yet. Results that carry this are scored lazily when they are
         * ranked, since not every repository scores its own results.
         */
        val Unspecified = ResultScore(Float.NaN)
    }
}

inline val ResultScore.isUnspecified: Boolean
    get() = score.isNaN()

package org.ghumighumi.app

/**
 * Constructs a bounded, literal-only FTS5 query. This is a search prototype, not a
 * relevance threshold, safety classifier, or permission to feed results to a model.
 */
internal object RegionPackQuery {
    const val MAX_INPUT_LENGTH = 128
    private const val MAX_TERMS = 8
    private val word = Regex("[\\p{L}\\p{N}\\p{M}]+")

    fun literalMatch(input: String): String? {
        if (input.length > MAX_INPUT_LENGTH || '\u0000' in input) return null
        val terms = word.findAll(input).map { it.value }.toList()
        if (terms.isEmpty() || terms.size > MAX_TERMS) return null
        // Only Unicode letters, numbers and combining marks can reach these quotes.
        return terms.joinToString(" AND ") { "\"$it\"" }
    }
}

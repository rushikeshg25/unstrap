package org.openstrap.app.data



internal object RunBlocks {
    private val work = 5L..3600L
    private val rest = 0L..1800L
    private const val LIMIT = 30

    /** Last work period may be a cooldown. A trailing rest would be ignored by Phases, so reject it. */
    fun parse(text: String, warm: Boolean): Structure.Reps? {
        val parts = text.split(',', limit = LIMIT + 1)
        if (parts.size !in 2..LIMIT) return null
        val blocks = parts.mapNotNull { row ->
            val a = row.substringBefore('/').trim().toLongOrNull()
            val b = row.substringAfter('/', "").trim().toLongOrNull()
            val valid = a != null && b != null
            if (valid && a in work && b in rest) a to b else null
        }
        return if (blocks.size == parts.size && blocks.last().second == 0L) {
            Structure.Reps(null, blocks.first().first, blocks.first().second, blocks.size, warm, blocks)
        } else null
    }
}

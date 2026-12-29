package org.openstrap.app.device

/** Immutable snapshots for readers on other threads. Share completed pages, copying at most one tail per fix. */
internal class RecordingList<T> private constructor(
    private val pages: List<List<T>>,
    private val tail: List<T>,
) : AbstractList<T>(), RandomAccess {
    override val size = pages.size * PAGE + tail.size

    override fun get(index: Int): T {
        if (index !in indices) throw IndexOutOfBoundsException(index.toString())
        val page = index / PAGE
        return (if (page == pages.size) tail else pages[page])[index % PAGE]
    }

    fun append(value: T): RecordingList<T> = if (tail.size == PAGE) {
        RecordingList(pages + listOf(tail), listOf(value))
    } else RecordingList(pages, tail + value)

    companion object {
        private const val PAGE = 64

        fun <T> from(source: List<T> = emptyList()): RecordingList<T> {
            val boundary = source.size / PAGE * PAGE
            return RecordingList(source.subList(0, boundary).chunked(PAGE), source.subList(boundary, source.size).toList())
        }
    }
}

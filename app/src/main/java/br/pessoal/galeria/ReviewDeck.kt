package br.pessoal.galeria

internal enum class Shortcut {
    WEEK, ALL;

    fun includes(added:Long, week:LongRange, reviewed:Boolean, order:Long?, baseline:Long):Boolean {
        // Keep only new decisions in this session's progress and undo history.
        return (this==ALL || added in week) && (!reviewed || (order!=null && order>baseline))
    }
}

/** Only items still accessible in the selected filter enter either queue. */
internal class ReviewDeck<T : Any>(
    items: List<T>,
    decision: (T) -> Boolean?,
    sequence: (T) -> Long?
) {
    private val upcoming = ArrayDeque<T>()
    private val reviewed = ArrayDeque<T>()

    init {
        val ordered = mutableListOf<Pair<Long, T>>()
        for (item in items) {
            if (decision(item) == null) upcoming.addLast(item)
            else sequence(item)?.let { ordered.add(it to item) }
        }
        ordered.sortBy { it.first }
        for ((_, item) in ordered) reviewed.addLast(item)
    }

    val remaining get() = upcoming.size
    val canUndo get() = reviewed.isNotEmpty()
    fun peek(index: Int = 0) = upcoming.getOrNull(index)

    fun accept(item: T): Boolean {
        if (item != peek()) return false
        reviewed.addLast(upcoming.removeFirst())
        return true
    }

    fun undo(): T? {
        val item = reviewed.removeLastOrNull() ?: return null
        upcoming.addFirst(item)
        return item
    }
}

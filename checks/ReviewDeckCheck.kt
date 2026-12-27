package br.pessoal.galeria

fun main() {
    val week=100L until 200L
    val added=listOf(99L,100L,101L,150L,199L,200L)
    val seen=mapOf(2 to 7L,3 to 9L)
    for(mode in Shortcut.values()){
        val scope=added.indices.filter { mode.includes(added[it],week,it in seen,seen[it],8L) }
        val queue=ReviewDeck(scope,{if(it in seen) false else null},seen::get)
        val expected=if(mode==Shortcut.WEEK) listOf(1,4) else listOf(0,1,4,5)
        check((0 until queue.remaining).map { queue.peek(it) }==expected)
        check(queue.undo()==3 && queue.undo()==null)
        check(!mode.includes(100L,week,true,null,8L))
    }
    println("OK: week boundaries, global pending, session undo")
    val items = (1..500).toList()
    val actions = mutableMapOf<Int,Boolean>()
    val sequence = mutableMapOf<Int,Long>()
    fun open(filter:List<Int>) = ReviewDeck(filter,actions::get,sequence::get)
    val deck = open(items)
    for (i in items) {
        check(deck.accept(i))
        check(!deck.accept(i))
        actions[i] = i%2==0
        sequence[i] = i.toLong()
    }
    check(deck.remaining == 0 && deck.canUndo)
    val restored = open(items.reversed())
    for(i in items.reversed()) {
        check(restored.undo()==i && restored.peek()==i)
    }
    check(restored.undo()==null && restored.remaining==500)
    check(restored.accept(1) && restored.accept(2))
    check(restored.undo()==2 && restored.accept(2))
    check(restored.undo()==2 && restored.undo()==1 && restored.peek(2)==3)
    sequence.remove(5) // legacy or moved
    actions.remove(4) // removed from selection
    val scoped = open(listOf(5,1,4,3))
    check(scoped.undo()==3 && scoped.undo()==1 && scoped.undo()==null)
    check(scoped.peek(2)==4)
    println("OK: repeated undo, re-review, duplicate input, reload, filters, legacy and unavailable entries")
}

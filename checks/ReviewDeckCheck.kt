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
    val queue=ReviewDeck(listOf(1,2,3,4),{null},{null})
    check(queue.bringForward(3) && queue.peek()==3 && queue.peek(1)==1)
    check(!queue.bringForward(3) && !queue.bringForward(9))
    check(queue.skip(3) && queue.skippedCount==1 && queue.peek()==1)
    check(queue.accept(1) && queue.skip(2) && queue.accept(4))
    check(queue.remaining==0 && queue.skippedCount==2)
    check(queue.undo()==4 && queue.undo()==2 && queue.skippedCount==1)
    check(queue.undo()==1 && queue.undo()==3 && queue.skippedCount==0)
    check(queue.remaining==4 && queue.peek()==3 && !queue.canUndo)
    val resumed=ReviewDeck(items,{null},{null},{it==3})
    check(resumed.remaining==499 && resumed.skippedCount==1 && resumed.peek(2)==4)
    println("OK: select thumbnail, skip, undo, session recovery")
    println("OK: repeated undo, re-review, duplicate input, reload, filters, legacy and unavailable entries")
}

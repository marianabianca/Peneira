package br.pessoal.galeria

import java.time.YearMonth

fun main(){
    val none=summarize(emptyMap<String,Any>(),emptyMap<String,Any>())
    check(none.total==0L && none.perHour==null && none.best==null && none.percent==0)
    val choices=mutableMapOf<String,Any>("_asked" to true,"content:a" to false,"content:b" to false,
        "moved:content:b" to true,"content:c" to true,"order:content:a" to 1L,
        "sessions:2026-10" to 4L,"sessions:2026-11" to 2L,"_samples" to 5L,"_millis" to 15000L)
    val storage=mutableMapOf("content:d" to 500L,"removed" to 1L,"total" to 900L,
        "freed:2026-10" to 100L,"freed:2026-11" to 600L)
    val stats=summarize(choices,storage)
    check(stats.total==5L && stats.kept==1L && stats.moved==1L && stats.marked==1L)
    check(stats.discarded==2L && stats.percent==40 && stats.perHour==1200)
    check(stats.best?.month==YearMonth.of(2026,11) && stats.sessions==6L && stats.recovered==900L)
    choices.remove("content:c")
    choices["_samples"]=4L
    check(summarize(choices,storage).let { it.marked==0L && it.total==4L && it.perHour==null })
    storage.remove("content:d")
    check(summarize(choices,storage).let { it.total==3L && it.awaiting==0L && it.recovered==900L })
    check(summarize(choices,emptyMap<String,Any>()).best?.month==YearMonth.of(2026,10))
    val clock=ReviewClock()
    clock.start(100)
    check(clock.take(2200)==2100L && clock.take(70000)==0L)
    clock.pause()
    check(clock.take(71000)==0L)
    println("OK: empty state, totals, moves, undo, restoration, profile, speed, idle time, best month")
}

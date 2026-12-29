package br.pessoal.galeria

import java.time.YearMonth
import kotlin.math.roundToInt

internal data class MonthResult(val month:YearMonth, val sessions:Long, val bytes:Long)

internal data class ReviewStats(
    val kept:Long, val moved:Long, val marked:Long, val awaiting:Long, val removed:Long,
    val recovered:Long, val samples:Long, val millis:Long, val months:List<MonthResult>
){
    val discarded=awaiting+removed
    val total=kept+moved+marked+discarded
    val sessions=months.sumOf { it.sessions }
    val perHour=if(samples>=5 && millis>0) (samples*3_600_000.0/millis).roundToInt() else null
    val percent=if(total>0) (100.0*discarded/total).roundToInt() else 0
    val best=months.maxWithOrNull(compareBy<MonthResult> { it.bytes }.thenBy { it.sessions }.thenBy { it.month })
}

internal fun summarize(choices:Map<String,*>, storage:Map<String,*>):ReviewStats {
    fun Map<String,*>.number(key:String)=(get(key) as? Long) ?: 0L
    var kept=0L
    var moved=0L
    var marked=0L
    for((key,value) in choices){
        if(!key.startsWith("content:") || value !is Boolean) continue
        when {
            value -> marked++
            choices["moved:$key"]==true -> moved++
            else -> kept++
        }
    }
    val awaiting=storage.keys.count { it.startsWith("content:") && it !in choices }.toLong()
    val months=(choices.keys.filter { it.startsWith("sessions:") }+
        storage.keys.filter { it.startsWith("freed:") })
        .map { it.substringAfter(':') }.distinct().map {
            MonthResult(YearMonth.parse(it),choices.number("sessions:$it"),storage.number("freed:$it"))
        }
    return ReviewStats(kept,moved,marked,awaiting,storage.number("removed"),storage.number("total"),
        choices.number("_samples"),choices.number("_millis"),months)
}

// A long pause is not evidence of sustained review time.
internal class ReviewClock {
    private var previous:Long?=null
    fun start(now:Long){ previous=now }
    fun pause(){ previous=null }
    fun take(now:Long):Long {
        val elapsed=previous?.let { now-it } ?: 0L
        previous=now
        return if(elapsed in 1L..60_000L) elapsed else 0L
    }
}

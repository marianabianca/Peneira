package br.pessoal.galeria

import android.content.ContentResolver
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.provider.MediaStore.MediaColumns.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.YearMonth

// Only a previously observed trash entry can contribute to the estimate.
internal data class Savings(val recovered:Long, val pending:Long, val limited:Boolean)
internal data class Trashed(val key:String,val bytes:Long){
    val uri get()=android.net.Uri.parse(key.substringBefore('#'))
}

internal class History(private val context: Context) {
    private val prefs=context.getSharedPreferences("storageHistory",Context.MODE_PRIVATE)
    private val volume=MediaStore.VOLUME_EXTERNAL_PRIMARY

    fun record(keys: List<String>, sizes: LongArray, version:String?) {
        if(version==null || keys.size!=sizes.size) return
        val edit=prefs.edit()
        if(prefs.getString("version",null)!=version) {
            // Media IDs can change after a rescan. Keep the historical aggregates.
            prefs.all.keys.filter { it.startsWith("content:") }.forEach { edit.remove(it) }
        }
        edit.putString("version",version)
        keys.forEachIndexed { index,key -> edit.putLong(key,-sizes[index].coerceAtLeast(0L)) }
        edit.apply()
    }

    private fun full(video:Boolean):Boolean {
        val name=when {
            Build.VERSION.SDK_INT<33 -> "READ_EXTERNAL_STORAGE"
            video -> "READ_MEDIA_VIDEO"
            else -> "READ_MEDIA_IMAGES"
        }
        return context.checkSelfPermission("android.permission.$name")==0
    }

    fun current(limited:Boolean=false):Savings {
        val pending=prefs.all.entries.sumOf { (k,v) ->
            if(k.startsWith("content:") && v is Long) kotlin.math.abs(v) else 0L
        }
        return Savings(prefs.getLong("total",0),pending,limited)
    }

    suspend fun verifiedTrash():List<Trashed> = withContext(Dispatchers.IO) {
        val snapshot=prefs.all
        val version=snapshot["version"] as? String ?: return@withContext emptyList()
        check(MediaStore.getVersion(context)==version)
        val result=mutableListOf<Trashed>()
        for(video in listOf(false,true)){
            val base=if(video) MediaStore.Video.Media.getContentUri(volume)
                else MediaStore.Images.Media.getContentUri(volume)
            if(snapshot.keys.none { it.startsWith("$base/") }) continue
            val args=Bundle().apply {
                putInt(MediaStore.QUERY_ARG_MATCH_TRASHED,MediaStore.MATCH_ONLY)
            }
            val cursor=context.contentResolver.query(base,arrayOf("_id",GENERATION_ADDED,IS_TRASHED,SIZE),args,null)
                ?: error("MediaStore unavailable")
            cursor.use {
                while(it.moveToNext()){
                    val key="$base/${it.getLong(0)}#${it.getLong(1)}"
                    if(it.getInt(2)==1 && snapshot.containsKey(key))
                        result.add(Trashed(key,it.getLong(3)))
                }
            }
        }
        check(MediaStore.getVersion(context)==version)
        result.sortedBy { it.key }
    }

    suspend fun refresh():Savings {
        val snapshot=prefs.all
        val version=snapshot["version"] as? String ?: return current()
        val changes=mutableMapOf<String,Long?>()
        var added=0L
        var removed=0L
        var limited=false
        val checked=mutableSetOf<Boolean>()
        withContext(Dispatchers.IO) {
            if(MediaStore.getVersion(context)!=version) { limited=true; return@withContext }
            for(video in listOf(false,true)){
                val base=if(video) MediaStore.Video.Media.getContentUri(volume)
                    else MediaStore.Images.Media.getContentUri(volume)
                val keys=snapshot.keys.filter { it.startsWith("$base/") }
                if(keys.isEmpty()) continue
                if(!full(video)){limited=true; continue}
                checked.add(video)
                for(chunk in keys.chunked(300)){
                    val ids=chunk.map { it.substringBefore('#').substringAfterLast('/').toLong() }
                    val args=Bundle().apply {
                        putInt(MediaStore.QUERY_ARG_MATCH_TRASHED,MediaStore.MATCH_INCLUDE)
                        putInt(MediaStore.QUERY_ARG_MATCH_PENDING,MediaStore.MATCH_INCLUDE)
                        putString(ContentResolver.QUERY_ARG_SQL_SELECTION,"_id IN (${ids.joinToString()})")
                    }
                    val rows=mutableMapOf<String,Boolean>()
                    val cursor=context.contentResolver.query(base,arrayOf("_id",GENERATION_ADDED,IS_TRASHED),args,null)
                        ?: error("MediaStore unavailable")
                    cursor.use {
                        while(it.moveToNext()){
                            rows["$base/${it.getLong(0)}#${it.getLong(1)}"]=it.getInt(2)==1
                        }
                    }
                    for(key in chunk){
                        val size=snapshot[key] as Long
                        when(rows[key]){
                            true -> changes[key]=kotlin.math.abs(size)
                            false -> changes[key]=null // restored
                            null -> if(size>0L){
                                added+=size
                                removed++
                                changes[key]=null
                            } else limited=true
                        }
                    }
                }
            }
        }
        if(checked.any { !full(it) } || MediaStore.getVersion(context)!=version || snapshot!=prefs.all)
            return current(true)
        val edit=prefs.edit()
        changes.forEach { (key,value)-> if(value==null) edit.remove(key) else edit.putLong(key,value) }
        if(removed>0){
            val key="freed:${YearMonth.now()}"
            edit.putLong(key,prefs.getLong(key,0L)+added)
            edit.putLong("removed",prefs.getLong("removed",0L)+removed)
        }
        edit.putLong("total",prefs.getLong("total",0)+added).apply()
        return current(limited)
    }

    suspend fun statistics():ReviewStats = withContext(Dispatchers.Default){
        val decisions=context.getSharedPreferences("decisions",Context.MODE_PRIVATE)
        summarize(decisions.all,prefs.all)
    }
}

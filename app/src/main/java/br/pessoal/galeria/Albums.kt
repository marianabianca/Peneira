package br.pessoal.galeria

import java.time.LocalDate
import kotlin.random.Random

internal interface AlbumMedia {
    val key:String
    val folder:String
    val date:Long
    val day:LocalDate
    val video:Boolean
}

internal data class AlbumFilter(val first:LocalDate?,val last:LocalDate?,val kind:Int) {
    val count get()=(if(first==null) 0 else 1)+(if(kind==0) 0 else 1)
    fun accepts(item:AlbumMedia):Boolean =
        (first==null || item.day in first..(last ?: first)) &&
            (kind==0 || item.video==(kind==2))
}

internal fun inFolder(path:String, selected:String, exact:Boolean):Boolean =
    selected.isEmpty() || if(exact) path==selected else path.startsWith(selected)

internal data class Album<T:AlbumMedia>(val cover:T,val total:Int,val reviewed:Int) {
    val path get()=cover.folder
    val title get()=path.trimEnd('/').substringAfterLast('/')
}

internal data class Albums<T:AlbumMedia>(val rows:List<Album<T>>,val pending:List<String>,val total:Int) {
    fun sample(random:Random=Random.Default):ArrayList<String> {
        val pool=pending.toMutableList()
        val sample=arrayListOf<String>()
        repeat(minOf(pool.size,30)){
            val i=random.nextInt(pool.size)
            sample.add(pool[i])
            pool[i]=pool.last()
            pool.removeAt(pool.lastIndex)
        }
        return sample
    }
}

internal fun <T:AlbumMedia> indexAlbums(
    all:List<T>, filter:AlbumFilter, decisions:Map<String,Boolean>
):Albums<T> {
    val pending=mutableListOf<String>()
    val groups=mutableMapOf<String,Album<T>>()
    var total=0
    for(item in all){
        if(!filter.accepts(item)) continue
        total++
        val reviewed=item.key in decisions
        if(!reviewed) pending.add(item.key)
        if(item.folder.isBlank()) continue
        val previous=groups[item.folder]
        val cover=if(previous==null || previous.cover.date<item.date) item else previous.cover
        groups[item.folder]=Album(cover,(previous?.total ?: 0)+1,
            (previous?.reviewed ?: 0)+(if(reviewed) 1 else 0))
    }
    val rows=groups.values.sortedWith(compareByDescending<Album<T>> { it.cover.date }.thenBy { it.path })
    return Albums(rows,pending,total)
}

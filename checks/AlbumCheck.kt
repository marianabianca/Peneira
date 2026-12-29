package br.pessoal.galeria

import java.time.LocalDate
import kotlin.random.Random

private data class FileStub(override val key:String,override val folder:String,
    override val date:Long,override val video:Boolean=false):AlbumMedia {
    override val day=LocalDate.ofEpochDay(date)
}

fun main(){
    val files=listOf(FileStub("1","DCIM/Camera/",3), FileStub("2","DCIM/Camera/",8,true),
        FileStub("3","DCIM/Camera/Raw/",8), FileStub("4","Pictures/Camera/",9))
    val choices=mapOf("1" to false,"2" to true)
    val all=AlbumFilter(null,null,0)
    val albums=indexAlbums(files,all,choices)
    check(albums.total==4 && albums.pending==listOf("3","4"))
    check(albums.rows.size==3 && albums.rows.first().path=="Pictures/Camera/")
    check(albums.rows.count {it.title=="Camera"}==2)
    val camera=albums.rows.single {it.path=="DCIM/Camera/"}
    check(camera.cover.key=="2" && camera.total==2 && camera.reviewed==2)
    check(files.count {inFolder(it.folder,camera.path,true)}==2)
    check(files.count {inFolder(it.folder,camera.path,false)}==3)
    check(!inFolder("DCIM/Camera2/",camera.path,false))
    val day=LocalDate.ofEpochDay(8)
    val photos=indexAlbums(files,AlbumFilter(day,null,1),choices)
    check(photos.total==1 && photos.pending==listOf("3"))
    val videos=indexAlbums(files,AlbumFilter(day,day,2),choices)
    check(videos.total==1 && videos.sample().isEmpty())
    check(albums.sample().toSet()==setOf("3","4"))
    val big=indexAlbums((1..100).map {FileStub(it.toString(),"A/",1)},all,choices)
    repeat(100){
        val sample=big.sample(Random(it))
        check(sample.size==30 && sample.toSet().size==30 && sample.none {it in choices})
    }
    println("OK: cover, album paths, counts, dates, videos, empty queue, random 30")
}

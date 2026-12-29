package br.pessoal.galeria

import android.graphics.Bitmap
import android.util.Size
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.NumberFormat
import java.util.Locale

private val tile=RoundedCornerShape(20.dp)

@Composable
internal fun AlbumPage(
    all:List<Item>, decisions:Map<String,Boolean>, folder:String, exact:Boolean,
    filter:AlbumFilter, busy:Boolean, version:Int, close:()->Unit, directories:()->Unit,
    choose:(String,Boolean)->Unit, random:(ArrayList<String>)->Unit, filters:@Composable ()->Unit
){
    var showFilters by rememberSaveable { mutableStateOf(false) }
    val palette=MaterialTheme.colorScheme
    val format=remember { NumberFormat.getIntegerInstance(Locale.forLanguageTag("pt-BR")) }
    val albums by key(all,decisions,filter,busy) {
        produceState<Albums<Item>?>(null){
            if(!busy) value=withContext(Dispatchers.Default){ indexAlbums(all,filter,decisions) }
        }
    }
    FullPage(close){
        Row(verticalAlignment=Alignment.CenterVertically){
            IconButton(close){
                Icon(painterResource(R.drawable.forward),"Voltar ao início",Modifier.rotate(180f))
            }
            Text("Escolher pasta",fontSize=24.sp,fontWeight=FontWeight.Bold)
        }
        Row(Modifier.fillMaxWidth().padding(vertical=10.dp),horizontalArrangement=Arrangement.spacedBy(10.dp)){
            FilledTonalButton(directories,Modifier.weight(1f),contentPadding=PaddingValues(8.dp)){
                Icon(painterResource(R.drawable.folder),null,Modifier.size(20.dp))
                Spacer(Modifier.width(7.dp))
                Text("Diretórios")
            }
            FilledTonalButton({showFilters=!showFilters},Modifier.weight(1f),contentPadding=PaddingValues(8.dp)){
                Icon(painterResource(R.drawable.tune),null,Modifier.size(20.dp))
                Spacer(Modifier.width(7.dp))
                Text(if(showFilters) "Fechar filtros" else if(filter.count>0) "Filtros (${filter.count})" else "Filtros")
            }
        }
        val index=albums
        val names=remember(index){index?.rows?.groupingBy { it.title }?.eachCount().orEmpty()}
        key(filter){
            val list=rememberLazyListState()
            LaunchedEffect(showFilters){ if(showFilters) list.scrollToItem(0) }
            LazyColumn(Modifier.fillMaxWidth().weight(1f),state=list,verticalArrangement=Arrangement.spacedBy(10.dp),
                contentPadding=PaddingValues(bottom=16.dp)){
                item {
                    androidx.compose.animation.AnimatedVisibility(showFilters){
                        Column(verticalArrangement=Arrangement.spacedBy(6.dp)){ filters() }
                    }
                }
                if(index==null){
                    item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                } else {
                    val count=minOf(index.pending.size,30)
                    if(count>0) item {
                        Surface(onClick={random(index.sample())},shape=tile,color=neutralCard,
                            contentColor=palette.onSurface,modifier=Modifier.fillMaxWidth()){
                            Row(Modifier.padding(horizontal=16.dp,vertical=12.dp),verticalAlignment=Alignment.CenterVertically){
                                Icon(painterResource(R.drawable.shuffle),null,tint=palette.primary)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)){
                                    Text("Aleatório · $count",style=MaterialTheme.typography.titleMedium)
                                    Text("Pendentes de todos os álbuns",style=MaterialTheme.typography.bodySmall,
                                        color=palette.onSurfaceVariant)
                                }
                                Icon(painterResource(R.drawable.forward),null,tint=palette.primary)
                            }
                        }
                    }
                    item {
                        Text("Toque no álbum para selecionar ou na seta para revisar.",
                            style=MaterialTheme.typography.bodySmall,color=palette.onSurfaceVariant,
                            modifier=Modifier.padding(horizontal=6.dp,vertical=2.dp))
                    }
                    item {
                        AlbumRow("Todas as pastas",null,index.total-index.pending.size,index.total,
                            folder.isEmpty(),format,select={choose("",false)},review={choose("",true)}){
                            Box(Modifier.size(52.dp).background(palette.surfaceContainerHighest,RoundedCornerShape(14.dp)),
                                contentAlignment=Alignment.Center){
                                Icon(painterResource(R.drawable.folder),null,tint=palette.primary)
                            }
                        }
                    }
                    if(index.rows.isEmpty()) item {
                        Text(if(filter.count>0) "Nenhum álbum corresponde aos filtros." else "Nenhum álbum acessível.",
                            modifier=Modifier.padding(12.dp))
                    }
                    items(index.rows,key={it.path}) { album ->
                        val parent=if((names[album.title] ?: 0)>1)
                            album.path.trimEnd('/').substringBeforeLast('/',"Armazenamento interno") else null
                        AlbumRow(album.title,parent,album.reviewed,album.total,exact && folder==album.path,format,
                            select={choose(album.path,false)},review={choose(album.path,true)}){
                            Cover(album.cover,version)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AlbumRow(title:String,parent:String?,reviewed:Int,total:Int,selected:Boolean,
                     format:NumberFormat,select:()->Unit,review:()->Unit,cover:@Composable ()->Unit){
    val colors=MaterialTheme.colorScheme
    val complete=total>0 && reviewed==total
    val description="${format.format(reviewed)} de ${format.format(total)} revisados"
    Row(Modifier.fillMaxWidth().clip(tile).background(neutralCard)
        .then(if(selected) Modifier.border(1.5.dp,colors.primary,tile) else Modifier)
        .semantics { this.selected=selected }
        .clickable(onClickLabel="Selecionar pasta",onClick=select)
        .padding(12.dp),verticalAlignment=Alignment.CenterVertically){
        cover()
        Column(Modifier.weight(1f).padding(horizontal=12.dp),verticalArrangement=Arrangement.spacedBy(3.dp)){
            Text(title,fontSize=17.sp,lineHeight=21.sp,fontWeight=FontWeight.SemiBold,
                maxLines=2,overflow=TextOverflow.Ellipsis)
            if(parent!=null) Text(parent,maxLines=1,overflow=TextOverflow.Ellipsis,
                style=MaterialTheme.typography.bodySmall,color=colors.onSurfaceVariant)
            Text(description,style=MaterialTheme.typography.bodySmall,color=colors.onSurfaceVariant)
        }
        val ring=if(complete) colors.tertiary else colors.primary
        IconButton(review,enabled=reviewed<total){
            CircularProgressIndicator(progress={if(total==0) 0f else reviewed.toFloat()/total},
                modifier=Modifier.size(42.dp).clearAndSetSemantics {},color=ring,
                trackColor=colors.onSurface.copy(alpha=.14f),strokeWidth=3.dp,strokeCap=StrokeCap.Round)
            Icon(painterResource(if(complete) R.drawable.done else R.drawable.forward),
                when {complete->"Revisão concluída";total==0->"Sem arquivos";else->"Revisar $title"},
                modifier=Modifier.size(21.dp),tint=if(total==0) colors.outline else ring)
        }
    }
}

@Composable
private fun Cover(media:Item,version:Int){
    val resolver=LocalContext.current.contentResolver
    val bitmap by produceState<Bitmap?>(null,media.key,version){
        value=withContext(Dispatchers.IO){
            runCatching { resolver.loadThumbnail(media.uri,Size(256,256),null) }.getOrNull()
        }
    }
    Box(Modifier.size(76.dp).clip(RoundedCornerShape(14.dp))
        .background(MaterialTheme.colorScheme.surfaceContainerHighest),contentAlignment=Alignment.Center){
        bitmap?.let { Image(it.asImageBitmap(),null,Modifier.fillMaxSize(),contentScale=ContentScale.Crop) }
            ?: Icon(painterResource(R.drawable.folder),null,tint=MaterialTheme.colorScheme.onSurfaceVariant)
        if(media.video) Text("▶",color=androidx.compose.ui.graphics.Color.White,fontSize=11.sp,
            modifier=Modifier.align(Alignment.BottomEnd).padding(4.dp)
                .background(androidx.compose.ui.graphics.Color.Black.copy(alpha=.6f),RoundedCornerShape(6.dp))
                .padding(horizontal=5.dp))
    }
}

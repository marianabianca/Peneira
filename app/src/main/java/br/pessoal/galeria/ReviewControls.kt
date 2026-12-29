package br.pessoal.galeria

import android.content.Context
import android.graphics.Bitmap
import android.util.Size
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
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
import org.json.JSONArray
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val chip=RoundedCornerShape(14.dp)

@Composable
internal fun ReviewHeader(title:String,back:()->Unit,manage:()->Unit,other:()->Unit,canMove:Boolean){
    var menu by remember { mutableStateOf(false) }
    Row(verticalAlignment=Alignment.CenterVertically){
        IconButton(back){Icon(painterResource(R.drawable.forward),"Voltar ao início",Modifier.rotate(180f))}
        Text(title,Modifier.weight(1f).padding(horizontal=4.dp),fontWeight=FontWeight.SemiBold,
            fontSize=21.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
        Box {
            IconButton({menu=true}){Icon(painterResource(R.drawable.more),"Mais opções")}
            DropdownMenu(menu,{menu=false}){
                DropdownMenuItem(text={Text("Gerenciar atalhos")},onClick={menu=false;manage()})
                DropdownMenuItem(text={Text("Mover para outra pasta")},enabled=canMove,
                    onClick={menu=false;other()})
            }
        }
    }
}

@Composable
internal fun Filmstrip(entries:List<Item>,select:(Item)->Unit){
    val list=rememberLazyListState()
    val colors=MaterialTheme.colorScheme
    LaunchedEffect(entries.firstOrNull()?.key){
        if(list.firstVisibleItemIndex!=0 || list.firstVisibleItemScrollOffset!=0) list.scrollToItem(0)
    }
    LazyRow(Modifier.fillMaxWidth(),state=list,horizontalArrangement=Arrangement.spacedBy(5.dp)){
        itemsIndexed(entries,key={_,entry->entry.key}){index,entry->
            val resolver=LocalContext.current.contentResolver
            val thumb by produceState<Bitmap?>(null,entry.key){
                value=withContext(Dispatchers.IO){
                    runCatching {resolver.loadThumbnail(entry.uri,Size(144,144),null)}.getOrNull()
                }
            }
            val shape=RoundedCornerShape(10.dp)
            Box(Modifier.size(48.dp).clip(shape).background(neutralCard)
                .then(if(index==0) Modifier.border(3.dp,colors.primary,shape).padding(3.dp) else Modifier)
                .semantics {
                    selected=index==0
                    contentDescription=if(index==0) "Item atual" else "Ver item ${index+1} da fila"
                }.clickable {select(entry)},contentAlignment=Alignment.Center){
                thumb?.let {Image(it.asImageBitmap(),null,Modifier.fillMaxSize().clip(RoundedCornerShape(7.dp)),
                    contentScale=ContentScale.Crop)}
                if(entry.video) Text("▶",color=Color.White,fontSize=11.sp,
                    modifier=Modifier.background(Color.Black.copy(alpha=.65f),CircleShape).padding(horizontal=6.dp))
            }
        }
    }
}

@Composable
internal fun FileDetails(item:Item,bytes:String,done:Int,total:Int){
    var open by remember(item.key){mutableStateOf(false)}
    val format=item.filename.substringAfterLast('.', "").takeIf {it.length in 1..6}?.uppercase()
        ?: if(item.video) "Vídeo" else "Foto"
    val stamp=Instant.ofEpochMilli(item.date).atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("dd/MM/yyyy • HH:mm"))
    val colors=MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().heightIn(min=44.dp).clip(chip).background(neutralCard)
        .clickable(onClickLabel="Detalhes do arquivo"){open=true}.padding(horizontal=12.dp,vertical=7.dp),
        horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
        Icon(painterResource(R.drawable.info),"Informações",Modifier.size(21.dp),tint=colors.primary)
        Text(bytes,style=MaterialTheme.typography.labelLarge)
        Text(format,style=MaterialTheme.typography.labelLarge,color=colors.onSurfaceVariant)
        Text("${done+1}/$total",style=MaterialTheme.typography.labelLarge)
    }
    if(open) AlertDialog(onDismissRequest={open=false},title={Text("Sobre o arquivo")},text={
        Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)){
            Text(item.filename.ifBlank {format},fontWeight=FontWeight.Bold)
            Text(item.folder)
            Text("$bytes  ·  $format")
            Text(stamp)
            Text("$done de $total revisados")
        }
    },confirmButton={TextButton({open=false}){Text("Fechar")}})
}

@Composable
internal fun BoxScope.FocusControl(focused:Boolean,toggle:()->Unit){
    IconButton(toggle,modifier=Modifier.align(Alignment.TopEnd).padding(8.dp),
        colors=IconButtonDefaults.iconButtonColors(containerColor=Color.Black.copy(alpha=.63f),contentColor=Color.White)){
        Icon(painterResource(if(focused) R.drawable.collapse else R.drawable.expand),
            if(focused) "Voltar à revisão" else "Ampliar visualização")
    }
}

@Composable
internal fun DecisionBar(enabled:Boolean,canUndo:Boolean,mark:()->Unit,undo:()->Unit,skip:()->Unit,keep:()->Unit){
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.Top,horizontalArrangement=Arrangement.SpaceEvenly){
        Decision(R.drawable.trash,"Marcar",enabled,mark,Color(0xffbb413f))
        Decision(R.drawable.undo,"Desfazer",canUndo,undo)
        Decision(R.drawable.skip,"Pular",enabled,skip)
        Decision(R.drawable.done,"Manter",enabled,keep,Color(0xff36755c))
    }
}

@Composable
private fun Decision(icon:Int,label:String,enabled:Boolean,action:()->Unit,background:Color?=null){
    val colors=MaterialTheme.colorScheme
    val prominent=background!=null
    Column(horizontalAlignment=Alignment.CenterHorizontally,
        modifier=Modifier.clip(chip).clickable(enabled=enabled,role=Role.Button,onClick=action)
            .widthIn(min=62.dp).padding(horizontal=2.dp)){
        Box(Modifier.height(60.dp),contentAlignment=Alignment.Center){
            Box(Modifier.size(if(prominent) 60.dp else 50.dp)
                .background(if(enabled) background ?: neutralCard else colors.surfaceContainer,CircleShape),
                contentAlignment=Alignment.Center){
                Icon(painterResource(icon),null,Modifier.size(if(prominent) 30.dp else 24.dp),
                    tint=when { !enabled->colors.onSurface.copy(alpha=.38f);prominent->Color.White;else->colors.onSurface })
            }
        }
        Text(label,Modifier.padding(top=3.dp),style=MaterialTheme.typography.labelMedium,
            color=if(enabled) colors.onSurface else colors.onSurfaceVariant)
    }
}

internal fun readPins(context:Context):List<String> {
    val raw=context.getSharedPreferences("reviewDestinations",Context.MODE_PRIVATE).getString("paths","[]")
    return runCatching {
        val json=JSONArray(raw ?: "[]")
        List(json.length()){json.getString(it)}.distinct()
    }.getOrDefault(emptyList())
}

internal fun savePins(context:Context,paths:List<String>){
    context.getSharedPreferences("reviewDestinations",Context.MODE_PRIVATE).edit()
        .putString("paths",JSONArray(paths).toString()).apply()
}

@Composable
internal fun DestinationRow(pins:List<String>,folders:List<String>,current:String,enabled:Boolean,
                            manage:()->Unit,other:()->Unit,move:(String)->Unit){
    val colors=MaterialTheme.colorScheme
    val names=remember(pins){pins.groupingBy {it.trimEnd('/').substringAfterLast('/')}.eachCount()}
    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
        FilledTonalButton(manage,shape=chip,contentPadding=PaddingValues(horizontal=12.dp,vertical=8.dp)){
            Icon(painterResource(R.drawable.folder),null,Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Gerenciar")
        }
        LazyRow(Modifier.weight(1f),horizontalArrangement=Arrangement.spacedBy(6.dp)){
            items(pins,key={it}){ path ->
                val title=path.trimEnd('/').substringAfterLast('/')
                val label=if(names[title]==1) title else path.trimEnd('/')
                val available=path in folders
                val canMove=enabled && available && current!=path
                Surface(onClick={move(path)},enabled=canMove,shape=chip,color=neutralCard,
                    contentColor=colors.onSurface,modifier=Modifier.semantics{
                        contentDescription=when { !available->"Pasta indisponível";current==path->"Pasta atual";else->"Mover para $path" }
                    }){
                    Text(label+when{!available->" · indisponível";current==path->" · atual";else->""},
                        Modifier.padding(12.dp,10.dp),style=MaterialTheme.typography.labelLarge,
                        color=if(canMove) colors.onSurface else colors.onSurfaceVariant)
                }
            }
            item { OutlinedButton(other,enabled=enabled,shape=chip,contentPadding=PaddingValues(horizontal=12.dp)){
                Text(if(pins.isEmpty()) "Mover para pasta…" else "Outra pasta…")
            } }
        }
    }
}

@Composable
internal fun PinManager(folders:List<String>,pins:List<String>,close:()->Unit,save:(List<String>)->Unit){
    var draft by rememberSaveable { mutableStateOf(ArrayList(pins)) }
    var query by rememberSaveable {mutableStateOf("")}
    val paths=remember(folders,pins,query){
        (pins+folders).distinct().filter { it.contains(query.trim(),ignoreCase=true) }
    }
    FullPage(close){
        Row(verticalAlignment=Alignment.CenterVertically){
            IconButton(close){Icon(painterResource(R.drawable.forward),"Cancelar",Modifier.rotate(180f))}
            Text("Pastas da revisão",style=MaterialTheme.typography.titleLarge)
        }
        Text("Escolha os atalhos para mover arquivos. Desmarcar uma pasta só remove o atalho.",
            Modifier.padding(8.dp),style=MaterialTheme.typography.bodyMedium)
        OutlinedTextField(query,{query=it},modifier=Modifier.fillMaxWidth(),singleLine=true,
            label={Text("Buscar pasta")},shape=chip)
        LazyColumn(Modifier.weight(1f)){
            if(paths.isEmpty()) item {Text("Nenhuma pasta encontrada.",Modifier.padding(16.dp))}
            items(paths,key={it}){path ->
                val checked=path in draft
                Row(Modifier.fillMaxWidth().toggleable(checked,role=Role.Checkbox){add ->
                    draft=ArrayList(if(add) draft+path else draft-path)
                }.padding(10.dp,12.dp),verticalAlignment=Alignment.CenterVertically){
                    Checkbox(checked,onCheckedChange=null)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)){
                        val clean=path.trimEnd('/')
                        Text(clean.substringAfterLast('/'),fontWeight=FontWeight.SemiBold)
                        Text(if(path in folders) clean.substringBeforeLast('/',"Armazenamento interno") else "Indisponível",
                            style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        Button({save(draft.toList())},Modifier.fillMaxWidth().heightIn(min=50.dp)){
            Text("Salvar atalhos (${draft.size})")
        }
    }
}

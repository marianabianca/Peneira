package br.pessoal.galeria

import android.app.Activity
import android.content.*
import android.net.Uri
import android.os.*
import android.provider.MediaStore
import android.provider.MediaStore.MediaColumns.*
import android.text.format.Formatter
import android.util.Size
import androidx.activity.*
import androidx.activity.compose.*
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import java.time.*
import java.time.format.DateTimeFormatter

private data class Item(val uri: Uri, val folder:String, val bytes:Long, val date:Long,
                        val video:Boolean, val key:String, val addedSeconds:Long) {
    val day = Instant.ofEpochMilli(date).atZone(ZoneId.systemDefault()).toLocalDate()
    val month = day.toString().take(7)
}
private fun ContentResolver.scan():List<Item> = buildList {
    for (video in listOf(false,true)) {
        val volume = MediaStore.VOLUME_EXTERNAL_PRIMARY
        val base = if(video) MediaStore.Video.Media.getContentUri(volume)
                   else MediaStore.Images.Media.getContentUri(volume)
        query(base,arrayOf("_id",RELATIVE_PATH,SIZE,DATE_TAKEN,DATE_ADDED,GENERATION_ADDED),
            "$IS_TRASHED=0 AND $IS_PENDING=0",null,null)?.use { c ->
            while(c.moveToNext()){
                val uri = ContentUris.withAppendedId(base,c.getLong(0))
                val date = c.getLong(3).takeIf { it>0 } ?: c.getLong(4)*1000L
                add(Item(uri,c.getString(1) ?: "",c.getLong(2),date,video,"$uri#${c.getLong(5)}",c.getLong(4)))
            }
        }
    }
}
private val round = RoundedCornerShape(30.dp)
private val lilac @Composable get() = if(LocalDark.current) Color(0xff443558) else Color(0xffeadeff)
private val peach @Composable get() = if(LocalDark.current) Color(0xff693d47) else Color(0xffffded6)
private val mint @Composable get() = if(LocalDark.current) Color(0xff204f46) else Color(0xffc5efdc)
private val ink @Composable get() = if(LocalDark.current) Color(0xfffff4ff) else Color(0xff342842)

private val LocalDark=compositionLocalOf { true }
private val fmt=DateTimeFormatter.ofPattern("dd/MM/yyyy")
private fun Long.dayUTC()=Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()

class MainActivity : ComponentActivity() {
    // Only store screen-sized previews. Large zoom images belong to the active card.
    private val previews=object: android.util.LruCache<String,android.graphics.Bitmap>(24*1024*1024){
        override fun sizeOf(key:String,value:android.graphics.Bitmap)=value.allocationByteCount
    }
    private val locks=Array(8){Any()}
    private suspend fun preview(item:Item):android.graphics.Bitmap?=withContext(Dispatchers.IO){
        val key=item.key
        synchronized(locks[key.hashCode() and 7]){
            previews.get(key) ?: runCatching {
                contentResolver.loadThumbnail(item.uri,Size(1280,1280),null).also {
                    it.prepareToDraw()
                    previews.put(key,it)
                }
            }.getOrNull()
        }
    }

    private val refresh = mutableIntStateOf(0)
    override fun onResume() { super.onResume(); previews.evictAll(); refresh.intValue++ }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val settings=remember {getSharedPreferences("theme",MODE_PRIVATE)}
            var mode by remember {mutableIntStateOf(settings.getInt("mode",1))}
            val dark=mode==1 || (mode==0 && isSystemInDarkTheme())
            LaunchedEffect(dark){
                val style=if(dark) SystemBarStyle.dark(0) else SystemBarStyle.light(0,0)
                enableEdgeToEdge(style,style)
            }
            val palette=when {
                Build.VERSION.SDK_INT>=31 && dark -> dynamicDarkColorScheme(this)
                Build.VERSION.SDK_INT>=31 -> dynamicLightColorScheme(this)
                dark -> darkColorScheme()
                else -> lightColorScheme()
            }
            CompositionLocalProvider(LocalDark provides dark){
                MaterialTheme(colorScheme=palette){
                    Surface(color=palette.surface,contentColor=palette.onSurface,modifier=Modifier.fillMaxSize()){
                        Gallery(mode){ mode=it;settings.edit().putInt("mode",it).apply() }
                    }
                }
            }
        }
    }
    private fun sizeOf(n:Long) = Formatter.formatShortFileSize(this,n)

    @Composable
    private fun Gallery(mode:Int,changeTheme:(Int)->Unit){
        val prefs = remember { getSharedPreferences("decisions",MODE_PRIVATE) }
        val choices = remember { mutableStateMapOf<String,Boolean>().apply {
            prefs.all.forEach { (k,v) -> if(v is Boolean) put(k,v) }
        } }
        val sequence=remember { mutableMapOf<String,Long>().apply {
            prefs.all.forEach { (k,v) -> if(k.startsWith("order:") && v is Long) put(k.removePrefix("order:"),v) }
        } }
        var resetDeck by remember { mutableIntStateOf(0) }
        fun decide(key:String, mark:Boolean?, review:Boolean=false){
            val edit = prefs.edit()
            if(mark==null){ choices.remove(key); edit.remove(key) }
            else { choices[key]=mark; edit.putBoolean(key,mark) }
            if(review && mark!=null){
                val number=prefs.getLong("_lastOrder",0L)+1L
                sequence[key]=number
                edit.putLong("_lastOrder",number).putLong("order:$key",number)
            } else {
                sequence.remove(key)
                edit.remove("order:$key")
                if(!review) resetDeck++
            }
            edit.apply()
        }
        val permissions = buildList {
            if(Build.VERSION.SDK_INT<33) add("android.permission.READ_EXTERNAL_STORAGE")
            else {
                add("android.permission.READ_MEDIA_IMAGES")
                add("android.permission.READ_MEDIA_VIDEO")
                if(Build.VERSION.SDK_INT>=34) add("android.permission.READ_MEDIA_VISUAL_USER_SELECTED")
            }
        }
        val request = rememberLauncherForActivityResult(RequestMultiplePermissions()){refresh.intValue++}
        var all by remember { mutableStateOf(emptyList<Item>()) }
        var busy by remember { mutableStateOf(true) }
        var message by remember { mutableStateOf("") }
        var screen by rememberSaveable { mutableStateOf(0) }
        var shortcut by rememberSaveable { mutableStateOf<Shortcut?>(null) }
        var baseline by rememberSaveable { mutableLongStateOf(0L) }
        var weekStart by rememberSaveable { mutableLongStateOf(0L) }
        var weekEnd by rememberSaveable { mutableLongStateOf(0L) }
        fun home(){ shortcut=null;screen=0 }
        var folder by rememberSaveable { mutableStateOf("") }
        var start by rememberSaveable { mutableStateOf<Long?>(null) }
        var end by rememberSaveable { mutableStateOf<Long?>(null) }
        var menu by rememberSaveable { mutableStateOf("") }
        var feedback by remember { mutableStateOf<Pair<String,Boolean>?>(null) }
        LaunchedEffect(feedback,screen){
            if(screen==1 && feedback!=null) delay(950)
            feedback=null
        }
        var kind by rememberSaveable { mutableIntStateOf(0) }
        var order by rememberSaveable { mutableIntStateOf(0) }
        var moving by rememberSaveable { mutableStateOf<String?>(null) }
        var target by rememberSaveable { mutableStateOf("") }
        var batch by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
        var sizes by rememberSaveable { mutableStateOf(longArrayOf()) }
        var libraryVersion by rememberSaveable { mutableStateOf<String?>(null) }
        val history=remember { History(this) }
        var savings by remember { mutableStateOf(history.current()) }
        val palette=MaterialTheme.colorScheme
        val tone=palette.primaryContainer
        val action=ButtonDefaults.buttonColors(tone,palette.onPrimaryContainer,
            tone,palette.onPrimaryContainer.copy(alpha=.55f))
        val panel=lerp(tone,Color.Black,if(LocalDark.current) .23f else .085f)
        val summaryPager=rememberPagerState(pageCount={4})
        val scope = rememberCoroutineScope()
        val version = refresh.intValue
        val access = permissions.any { checkSelfPermission(it)==0 }
        LaunchedEffect(version){
            busy=true
            all=if(access) try { withContext(Dispatchers.IO){contentResolver.scan()} }
                catch(e:Exception){ message="Não consegui ler a galeria. Confira as permissões."; emptyList() }
                else emptyList()
            savings=try { history.refresh() } catch(e:Exception){history.current(true)}
            busy=false
        }
        val trash = rememberLauncherForActivityResult(StartIntentSenderForResult()){ result ->
            if(result.resultCode==Activity.RESULT_OK){
                history.record(batch,sizes,libraryVersion)
                batch.forEach { decide(it,null) }
                message="Enviado à lixeira. O espaço ainda pode estar ocupado."
                refresh.intValue++
            }
            batch=arrayListOf()
        }
        val write = rememberLauncherForActivityResult(StartIntentSenderForResult()){ result ->
            val key=moving
            val path=target
            if(result.resultCode==Activity.RESULT_OK && key!=null){
                scope.launch {
                    val ok=withContext(Dispatchers.IO){
                        runCatching {
                            contentResolver.update(Uri.parse(key.substringBefore('#')),
                                ContentValues().apply { put(RELATIVE_PATH,path) },null,null)==1
                        }.getOrDefault(false)
                    }
                    if(ok) decide(key,false)
                    message=if(ok) "Movido para $path" else "O Android não permitiu mover para essa pasta."
                    refresh.intValue++
                }
            }
            moving=null
            target=""
        }
        val folders=remember(all){all.map { it.folder }.filter { it.isNotBlank() }.distinct().sorted()}
        val first=start?.dayUTC()
        val last=end?.dayUTC() ?: first
        val active=shortcut.takeIf { screen==1 && access }
        val filtered=remember(all,folder,first,last,kind,order,active,baseline,weekStart,weekEnd){
            val week=weekStart..weekEnd
            all.filter {
                if(active!=null) active.includes(it.addedSeconds,week,it.key in choices,sequence[it.key],baseline)
                else it.folder.startsWith(folder) && (first==null || it.day>=first && it.day<=requireNotNull(last)) &&
                    (kind==0 || it.video==(kind==2))
            }.sortedBy {
                when(order){1 -> -it.bytes; 2 -> it.bytes; 3 -> it.date; else -> -it.date}
            }
        }
        val marked by remember(all){ derivedStateOf { all.filter { choices[it.key]==true } } }

        val deck=remember(filtered,version,busy,resetDeck){
            ReviewDeck(filtered,{choices[it.key]},{sequence[it.key]})
        }
        var remaining by remember(deck){mutableIntStateOf(deck.remaining)}
        var markedCount by remember(deck,all){mutableIntStateOf(marked.size)}
        var undoCycle by remember { mutableIntStateOf(0) }
        fun undoLast(){
            if(busy) return
            val previous=deck.undo() ?: return
            if(choices[previous.key]==true) markedCount--
            decide(previous.key,null,review=true)
            remaining=deck.remaining
            feedback=null
            undoCycle++
            screen=1
        }
        BackHandler(screen!=0){ home() }
        var expanded by remember { mutableStateOf<Item?>(null) }
        expanded?.let { media ->
            FullPage({expanded=null}){
                TextButton({expanded=null}){Text("← Voltar")}
                Preview(media,Modifier.fillMaxSize(),{},false)
            }
        }
        val themes=listOf("Sistema","Escuro","Claro")
        when(menu){
            "lixeira" -> TrashScreen(history,version,{menu=""},{ refresh.intValue++ })
            "tema" -> Picker("Tema",themes,{menu=""}){changeTheme(themes.indexOf(it));menu=""}
            "pasta" -> Folders(folders,folder,false,{menu=""}){folder=it;menu=""}
            "datas" -> CalendarScreen(start,end,{menu=""}){a,b->start=a;end=b;menu=""}
        }
        if(message!="") AlertDialog(onDismissRequest={message=""},text={Text(message)},
            confirmButton={TextButton({message=""}){Text("Entendi")}})
        if(moving!=null && target=="") {
            val source=all.find { it.key==moving }
            val paths=folders.filter { it!=source?.folder }
            Folders(paths,"",true,{moving=null}){ path ->
                try {
                    val intent=MediaStore.createWriteRequest(contentResolver,listOf(requireNotNull(source).uri))
                    target=path
                    write.launch(IntentSenderRequest.Builder(intent.intentSender).build())
                } catch(e:Exception){moving=null;target="";message="Não foi possível solicitar a mudança."}
            }
        }
        Column(Modifier.safeDrawingPadding().padding(horizontal=20.dp,vertical=8.dp),
            verticalArrangement=Arrangement.spacedBy(12.dp)){
            Row(verticalAlignment=Alignment.CenterVertically){
                if(screen==0) Icon(painterResource(R.drawable.peneira),null,
                    Modifier.size(46.dp).background(palette.primaryContainer,round)
                        .graphicsLayer { scaleX=1.25f; scaleY=1.25f },
                    tint=palette.onPrimaryContainer)
                else TextButton({home()}){Text("← Início")}
                val title=when(active){
                    Shortcut.WEEK -> "Esta semana"
                    Shortcut.ALL -> "Sem revisão"
                    null -> listOf("Peneira","Revisão","Marcados")[screen]
                }
                Text(title,Modifier.padding(start=8.dp).weight(1f),
                    fontSize=26.sp,fontWeight=FontWeight.Bold)
                if(screen==0) TextButton({menu="tema"}){Text("Tema · "+themes[mode])}
            }
            if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            if(!access || screen==0){
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)){
                    CompositionLocalProvider(LocalContentColor provides palette.onPrimaryContainer){
                        SummaryCarousel(summaryPager,panel,all,choices,folder,marked,busy,access,{screen=2}){mode,week ->
                            baseline=prefs.getLong("_lastOrder",0L)
                            weekStart=week.first
                            weekEnd=week.last
                            shortcut=mode
                            screen=1
                        }
                        Column(Modifier.fillMaxWidth().background(panel,round).padding(20.dp,16.dp)){
                            Row(verticalAlignment=Alignment.CenterVertically){
                                Text("Espaço recuperado",Modifier.weight(1f),fontWeight=FontWeight.SemiBold)
                                Text(sizeOf(savings.recovered),fontSize=24.sp,fontWeight=FontWeight.Bold)
                            }
                            if(savings.pending>0) Text("Aguardando confirmação · "+sizeOf(savings.pending),
                                style=MaterialTheme.typography.bodyMedium)
                            if(savings.limited && savings.pending>0)
                                Text("Não foi possível verificar todos os itens da lixeira.",style=MaterialTheme.typography.bodySmall)
                            OutlinedButton({menu="lixeira"},colors=ButtonDefaults.outlinedButtonColors(contentColor=palette.onPrimaryContainer)){
                                Text("Abrir lixeira")
                            }
                        }
                    }
                    if(access){
                        Text("Filtros da revisão",fontSize=21.sp,fontWeight=FontWeight.SemiBold)
                        Field("Pasta",folder.ifEmpty{"Todas as pastas"},tone){menu="pasta"}
                        val dates=when {
                            first==null -> "Todas as datas"
                            first==last -> first.format(fmt)
                            else -> first.format(fmt)+" – "+last?.format(fmt)
                        }
                        Field("Período",dates,tone){menu="datas"}
                        val types=listOf("Fotos e vídeos","Fotos","Vídeos")
                        Choice("Tipo",types,types[kind],tone){kind=it}
                        val orders=listOf("Mais recentes","Maiores primeiro","Menores primeiro","Mais antigos")
                        Choice("Ordem",orders,orders[order],tone){order=it}
                        if(filtered.any { choices[it.key]==false }) OutlinedButton({
                            filtered.filter { choices[it.key]==false }.forEach {decide(it.key,null)}
                        },Modifier.fillMaxWidth()){Text("Rever itens mantidos neste filtro")}
                    } else Text("Escolha quais fotos e vídeos quer organizar. Seus arquivos ficam no celular.")
                    Button({
                        if(!access && prefs.getBoolean("_asked",false) && permissions.none { shouldShowRequestPermissionRationale(it) })
                            startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:$packageName")))
                        else {
                            prefs.edit().putBoolean("_asked",true).apply()
                            request.launch(permissions.toTypedArray())
                        }
                    },Modifier.fillMaxWidth(),colors=if(access) action else ButtonDefaults.buttonColors()){
                        Text(if(access) "Selecionar mais fotos e vídeos" else "Permitir acesso à galeria")
                    }
                }
                if(access){
                    if(deck.canUndo && !busy) TextButton({undoLast()},Modifier.fillMaxWidth()){
                        Text("Desfazer última decisão neste filtro")
                    }
                    ReviewAction(remaining,filtered.size,marked.size,busy,
                        onReview={screen=1},onMarked={screen=2})
                }
            } else if(screen==1){
                val item=deck.peek()
                for(i in 1..2){
                    deck.peek(i)?.let { upcoming ->
                        key(upcoming.key){ LaunchedEffect(upcoming){preview(upcoming)} }
                    }
                }
                if(!busy && filtered.isNotEmpty()){
                    val done=filtered.size-remaining
                    LinearProgressIndicator(progress={done.toFloat()/filtered.size},modifier=Modifier.fillMaxWidth())
                    Text("$done de ${filtered.size} revisados",style=MaterialTheme.typography.labelLarge)
                }
                if(item!=null){
                    Text("${item.day.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))}  ·  ${sizeOf(item.bytes)}  ·  ${if(item.video) "Vídeo" else "Foto"}")
                    Text(item.folder,maxLines=1,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    fun commit(mark:Boolean){
                        if(busy || item.key in choices || !deck.accept(item)) return
                        decide(item.key,mark,review=true)
                        remaining=deck.remaining
                        if(mark) markedCount++
                        feedback=item.key to mark
                    }
                    key(undoCycle){
                        Box(Modifier.weight(1f)){
                            AnimatedContent(item,transitionSpec={
                                val direction=if(choices[initialState.key]==true) -1 else 1
                                (fadeIn(tween(155))+scaleIn(initialScale=.94f, animationSpec=tween(190))) togetherWith
                                    (slideOutHorizontally(tween(200,easing=FastOutLinearInEasing)){direction*it} + fadeOut(tween(180,40)))
                            }){photo ->
                                Preview(photo,Modifier.fillMaxSize(),{mark ->
                                    if(photo==item) commit(mark)
                                })
                            }
                        }
                    }
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                        Button({commit(true)},Modifier.weight(1f),
                            colors=ButtonDefaults.buttonColors(peach,ink)){Text("← Marcar")}
                        Button({commit(false)},Modifier.weight(1f),
                            colors=ButtonDefaults.buttonColors(mint,ink)){Text("Manter →")}
                    }
                    OutlinedButton({moving=item.key},Modifier.fillMaxWidth()){Text("Mover para outra pasta")}
                } else if(!busy) Text("Tudo revisado neste filtro!")
                Row(verticalAlignment=Alignment.CenterVertically){
                    TextButton({undoLast()},enabled=deck.canUndo && !busy){Text("Desfazer")}
                    FilledTonalButton({screen=2},enabled=markedCount>0){Text("Marcados ($markedCount)")}
                    feedback?.let { (_,mark)-> BadgeText(mark,true) }
                }
            } else {
                if(marked.isEmpty() && !busy){
                    Text("Nenhum arquivo marcado",style=MaterialTheme.typography.titleLarge)
                    Button({home()},Modifier.fillMaxWidth()){Text("Voltar ao início")}
                    return@Column
                }
                Text("${marked.size} arquivos  ·  ${sizeOf(marked.sumOf { it.bytes })}")
                Text("Toque na imagem para abrir. Use Retirar para manter o arquivo.")
                LazyColumn(Modifier.weight(1f)){
                    items(marked,key={it.key}){ photo ->
                        Row(verticalAlignment=Alignment.CenterVertically,modifier=Modifier.padding(vertical=6.dp)){
                            Preview(photo,Modifier.size(76.dp).clickable {expanded=photo},null)
                            Column(Modifier.weight(1f).padding(8.dp)){
                                Text(photo.day.toString())
                                Text(sizeOf(photo.bytes))
                            }
                            TextButton({decide(photo.key,null)}){Text("Retirar")}
                        }
                    }
                }
                Button({
                    try {
                        val selected=marked.take(100)
                        val intent=MediaStore.createTrashRequest(contentResolver,selected.map { it.uri },true)
                        sizes=selected.map { it.bytes }.toLongArray()
                        libraryVersion=MediaStore.getVersion(this@MainActivity)
                        batch=ArrayList(selected.map { it.key })
                        trash.launch(IntentSenderRequest.Builder(intent.intentSender).build())
                    }catch(e:Exception){message="Não foi possível solicitar a lixeira."}
                },Modifier.fillMaxWidth().heightIn(min=56.dp),enabled=marked.isNotEmpty() && !busy,
                    colors=ButtonDefaults.buttonColors(palette.errorContainer,palette.onErrorContainer)){
                    Text("Enviar ${minOf(100,marked.size)} à lixeira")
                }
            }
        }
    }

    @Composable
    private fun SummaryCarousel(pager:PagerState, panel:Color, all:List<Item>, choices:Map<String,Boolean>,
                                folder:String, marked:List<Item>, busy:Boolean, access:Boolean, openMarked:()->Unit,
                                review:(Shortcut,LongRange)->Unit){
        val scope=rememberCoroutineScope()
        val monday=LocalDate.now().with(DayOfWeek.MONDAY)
        val zone=ZoneId.systemDefault()
        val from=monday.atStartOfDay(zone).toEpochSecond()
        val nextWeek=monday.plusWeeks(1).atStartOfDay(zone).toEpochSecond()
        val range=from until nextWeek
        val pending by remember(all,from,nextWeek){
            derivedStateOf {
                var total=0
                var week=0
                for(media in all) if(media.key !in choices){
                    total++
                    if(media.addedSeconds in range) week++
                }
                week to total
            }
        }
        val bytes=remember(all,folder){all.sumOf { if(it.folder.startsWith(folder)) it.bytes else 0L }}
        val titles=listOf("Espaço que você pode liberar","Novos nesta semana","Total sem revisão",
            if(folder.isEmpty()) "Espaço da galeria" else "Espaço da pasta")
        val numbers=java.text.NumberFormat.getIntegerInstance(java.util.Locale.forLanguageTag("pt-BR"))
        val values=listOf(sizeOf(marked.sumOf {it.bytes}),numbers.format(pending.first),
            numbers.format(pending.second),sizeOf(bytes))
        val details=listOf("Nenhum arquivo marcado",
            "Sem revisão · Desde "+monday.format(DateTimeFormatter.ofPattern("dd/MM")),
            "Fotos e vídeos de toda a galeria",
            if(folder.isEmpty()) "Fotos e vídeos de todas as pastas" else folder.trimEnd('/')+" e subpastas")
        val color=LocalContentColor.current
        Column(Modifier.fillMaxWidth().clip(round).background(panel)){
            HorizontalPager(state=pager,modifier=Modifier.fillMaxWidth(),verticalAlignment=Alignment.Top){index ->
                val mode=when(index){1 -> Shortcut.WEEK; 2 -> Shortcut.ALL; else -> null}
                val empty=when(mode){Shortcut.WEEK -> pending.first==0; Shortcut.ALL -> pending.second==0; null -> false}
                val enabled=access && !busy && !empty
                val tap=if(mode!=null && enabled) Modifier.clickable(
                    role=Role.Button,onClickLabel="Revisar "+titles[index]
                ){ review(mode,range) } else Modifier
                Column(Modifier.fillMaxWidth().then(tap).padding(start=20.dp,end=20.dp,top=16.dp)){
                    Row(verticalAlignment=Alignment.CenterVertically){
                        Text(titles[index],Modifier.weight(1f),style=MaterialTheme.typography.titleMedium)
                        if(mode!=null && enabled) Text("Revisar →",fontWeight=FontWeight.Bold)
                    }
                    Text(if(busy || !access) "—" else values[index],fontSize=34.sp,
                        lineHeight=42.sp,fontWeight=FontWeight.Bold)
                    Box(Modifier.heightIn(min=48.dp),contentAlignment=Alignment.CenterStart){
                        if(index==0 && marked.isNotEmpty() && access && !busy){
                            OutlinedButton(openMarked,colors=ButtonDefaults.outlinedButtonColors(contentColor=color)){
                                Text("Ver marcados (${marked.size})")
                            }
                        } else Text(when {
                            !access -> "Permita o acesso à galeria"
                            busy -> "Atualizando…"
                            empty -> "Nenhum arquivo pendente"
                            else -> details[index]
                        },style=MaterialTheme.typography.bodyMedium,maxLines=2,
                            overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    }
                }
            }
            Row(Modifier.align(Alignment.CenterHorizontally)){
                repeat(pager.pageCount){index ->
                    val active=pager.currentPage==index
                    val width by animateDpAsState(if(active) 24.dp else 8.dp,tween(160))
                    Box(Modifier.size(48.dp).semantics {
                        contentDescription="Página ${index+1} de ${pager.pageCount}, ${titles[index]}"
                    }.selectable(selected=active,role=Role.Tab,onClick={
                        scope.launch { pager.animateScrollToPage(index) }
                    }),contentAlignment=Alignment.Center){
                        Box(Modifier.size(width,8.dp).background(color.copy(alpha=if(active) 1f else .36f),round))
                    }
                }
            }
        }
    }

    @Composable
    private fun TrashScreen(history:History,version:Int,close:()->Unit,reload:()->Unit){
        var entries by remember {mutableStateOf(emptyList<Trashed>())}
        var loading by remember {mutableStateOf(true)}
        var prompt by remember {mutableStateOf(emptyList<Trashed>())}
        var note by remember {mutableStateOf("")}
        var sending by remember {mutableStateOf(false)}
        val scope=rememberCoroutineScope()
        val launcher=rememberLauncherForActivityResult(StartIntentSenderForResult()){ result ->
            sending=false
            note=if(result.resultCode==Activity.RESULT_OK) "Exclusão confirmada pelo Android." else "Exclusão cancelada."
            reload()
        }
        LaunchedEffect(version){
            loading=true
            entries=try { history.verifiedTrash() } catch(e:Exception){
                note="Não foi possível conferir a lixeira. Verifique as permissões da galeria."
                emptyList()
            }
            loading=false
        }
        FullPage(close){
            TextButton(close){Text("← Início")}
            Text("Lixeira do Peneira",style=MaterialTheme.typography.headlineSmall)
            Text("Somente arquivos enviados pelo Peneira e ainda acessíveis no celular.",
                Modifier.padding(vertical=10.dp))
            if(note.isNotBlank()) Text(note,color=MaterialTheme.colorScheme.primary)
            if(loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            else if(entries.isEmpty()) Text("Nenhum item disponível para esvaziar.")
            else {
                Text("${entries.size} arquivos · ${sizeOf(entries.sumOf {it.bytes})}",fontWeight=FontWeight.Bold)
                LazyColumn(Modifier.weight(1f)){
                    items(entries,key={it.key}){ entry ->
                        val thumb by produceState<android.graphics.Bitmap?>(null,entry){
                            value=withContext(Dispatchers.IO){
                                runCatching {contentResolver.loadThumbnail(entry.uri,Size(180,180),null)}.getOrNull()
                            }
                        }
                        Row(Modifier.padding(vertical=6.dp),verticalAlignment=Alignment.CenterVertically){
                            Box(Modifier.size(64.dp).clip(RoundedCornerShape(16.dp)).background(lilac),
                                contentAlignment=Alignment.Center){
                                thumb?.let { Image(it.asImageBitmap(),null,Modifier.fillMaxSize()) }
                                    ?: Text(if(entry.key.contains("/video/")) "Vídeo" else "Foto",color=ink)
                            }
                            Text(sizeOf(entry.bytes),Modifier.padding(start=12.dp))
                        }
                    }
                }
                Button({prompt=entries.take(100)},Modifier.fillMaxWidth().heightIn(min=56.dp),
                    enabled=!sending,colors=ButtonDefaults.buttonColors(containerColor=MaterialTheme.colorScheme.error)){
                    Text(if(entries.size>100) "Excluir os primeiros 100" else "Esvaziar lixeira do Peneira")
                }
            }
            Text("Para outros itens ou para restaurar, consulte a lixeira da Galeria Samsung.",
                Modifier.padding(vertical=10.dp),style=MaterialTheme.typography.bodyMedium)
            if(prompt.isNotEmpty()) AlertDialog(onDismissRequest={prompt=emptyList()},
                title={Text("Excluir definitivamente?")},
                text={Text("${prompt.size} arquivos · ${sizeOf(prompt.sumOf {it.bytes})}. Esta ação não pode ser desfeita.")},
                dismissButton={TextButton({prompt=emptyList()}){Text("Cancelar")}},
                confirmButton={TextButton({
                    val confirmed=prompt
                    prompt=emptyList()
                    sending=true
                    scope.launch {
                        try {
                            val fresh=history.verifiedTrash()
                            if(!fresh.containsAll(confirmed)){
                                entries=fresh
                                sending=false
                                note="A lixeira mudou. Confira os arquivos novamente."
                            } else {
                                val request=MediaStore.createDeleteRequest(contentResolver,confirmed.map {it.uri})
                                launcher.launch(IntentSenderRequest.Builder(request.intentSender).build())
                            }
                        } catch(e:Exception){
                            sending=false
                            note="Não foi possível solicitar a exclusão. Confira a lixeira da Galeria Samsung."
                        }
                    }
                }){Text("Excluir para sempre",color=MaterialTheme.colorScheme.error)}})
        }
    }

    @Composable
    private fun Preview(item:Item,modifier:Modifier,swipe:((Boolean)->Unit)?, allowSwipe:Boolean=true){
        val full=swipe!=null
        var play by remember(item){mutableStateOf(false)}
        var x by remember(item){mutableFloatStateOf(0f)}
        var zoom by remember(item){mutableFloatStateOf(1f)}
        var pan by remember(item){mutableStateOf(Offset.Zero)}
        val scope=rememberCoroutineScope()
        var rebound by remember(item){mutableStateOf<Job?>(null)}
        val direction by remember(item){derivedStateOf { when {x< -40 -> -1;x>40 -> 1;else -> 0} }}
        var unavailable by remember(item){mutableStateOf(false)}
        val small by produceState(if(full) previews.get(item.key) else null,item,full){
            if(value==null) value=if(full) preview(item) else withContext(Dispatchers.IO){
                runCatching {contentResolver.loadThumbnail(item.uri,Size(300,300),null)}.getOrNull()
            }
            unavailable=value==null
        }
        val large by produceState<android.graphics.Bitmap?>(null,item,zoom>1f){
            value=if(zoom<=1f || item.video) null else withContext(Dispatchers.IO){
                runCatching {
                    val source=android.graphics.ImageDecoder.createSource(contentResolver,item.uri)
                    android.graphics.ImageDecoder.decodeBitmap(source){ decoder,info,_ ->
                        val factor=maxOf(info.size.width,info.size.height)/3072f
                        if(factor>1) decoder.setTargetSize((info.size.width/factor).toInt().coerceAtLeast(1),
                            (info.size.height/factor).toInt().coerceAtLeast(1))
                    }.also { it.prepareToDraw() }
                }.getOrNull()
            }
        }
        val bitmap=large ?: small
        val current by rememberUpdatedState(swipe)
        fun transform(factor:Float,anchor:Offset,delta:Offset,bounds:IntSize){
            val previous=zoom
            zoom=(zoom*factor).coerceIn(1f,6f)
            val center=Offset(bounds.width/2f,bounds.height/2f)
            val desired=pan*(zoom/previous)+(anchor-center)*(1f-zoom/previous)+delta
            val image=bitmap
            val fit=if(image==null) 1f else minOf(bounds.width.toFloat()/image.width,bounds.height.toFloat()/image.height)
            val dx=(((image?.width ?: bounds.width)*fit*zoom-bounds.width)/2).coerceAtLeast(0f)
            val dy=(((image?.height ?: bounds.height)*fit*zoom-bounds.height)/2).coerceAtLeast(0f)
            pan=Offset(desired.x.coerceIn(-dx,dx),desired.y.coerceIn(-dy,dy))
        }
        val gesture=if(!full) Modifier else Modifier.pointerInput(item){
            awaitEachGesture {
                val down=awaitFirstDown(false,PointerEventPass.Initial)
                rebound?.cancel()
                val origin=x
                val controls=play && down.position.y>size.height-100.dp.toPx()
                var inspecting=zoom>1f
                var dragging=false
                do {
                    val event=awaitPointerEvent(PointerEventPass.Initial)
                    if(!controls){
                        if(event.changes.size>1){ inspecting=true;x=0f }
                        if(inspecting){
                            if(!item.video && event.changes.any {it.pressed && it.previousPressed}){
                                transform(event.calculateZoom(),event.calculateCentroid(false),event.calculatePan(),size)
                            }
                            if(event.changes.size>1 || event.calculatePan().getDistance()>0)
                                event.changes.forEach { it.consume() }
                        } else if(allowSwipe){
                            val change=event.changes.first()
                            val distance=change.position.x-down.position.x
                            if(kotlin.math.abs(distance)>viewConfiguration.touchSlop) dragging=true
                            if(dragging){x=origin+distance; change.consume()}
                        }
                    }
                } while(event.changes.any {it.pressed})
                if(!inspecting && dragging && kotlin.math.abs(x)>size.width*.26f) current?.invoke(x<0)
                else if(x!=0f) rebound=scope.launch {
                    animate(x,0f,animationSpec=spring(stiffness=900f)){v,_->x=v}
                    x=0f
                }
            }
        }
        // Measure the finger in stationary coordinates, translating only the rendered layer.
        Box(modifier.then(gesture).graphicsLayer {
                translationX=x;rotationZ=x/size.width.coerceAtLeast(1f)*23
            }.clip(round).background(if(direction<0) peach else if(direction>0) mint else lilac),
            contentAlignment=Alignment.Center){
            if(item.video && full && play) InlineVideo(item.uri)
            else {
                val taps=if(full && !item.video) Modifier.pointerInput(item){
                    detectTapGestures(onDoubleTap={point -> transform(if(zoom>1f) 1f/zoom else 2.5f,point,Offset.Zero,size)})
                } else Modifier
                bitmap?.let {
                    Image(it.asImageBitmap(),"Prévia",Modifier.fillMaxSize().then(taps).graphicsLayer {
                        scaleX=zoom;scaleY=zoom;translationX=pan.x;translationY=pan.y
                    })
                } ?: if(unavailable) Text("Prévia indisponível") else CircularProgressIndicator(Modifier.size(28.dp))
                if(item.video && full) FilledTonalButton({play=true}){Text("▶  Reproduzir")}
                else if(item.video) Text("▶",Modifier.background(lilac,round).padding(10.dp),color=ink)
                if(zoom>1f) FilledTonalButton({zoom=1f;pan=Offset.Zero},Modifier.align(Alignment.BottomCenter).padding(8.dp)){
                    Text("Voltar a 1×")
                }
            }
            if(direction!=0) BadgeText(direction<0,false)
        }
    }

    @Composable
    private fun InlineVideo(uri:Uri){
        var failed by remember(uri){mutableStateOf(false)}
        val player=remember(uri){
            androidx.media3.exoplayer.ExoPlayer.Builder(this).build().apply {
                setAudioAttributes(androidx.media3.common.AudioAttributes.DEFAULT,true)
                addListener(object:androidx.media3.common.Player.Listener {
                    override fun onPlayerError(error:androidx.media3.common.PlaybackException){failed=true}
                })
                setMediaItem(androidx.media3.common.MediaItem.fromUri(uri))
                playWhenReady=true
                prepare()
            }
        }
        DisposableEffect(player){
            val observer=androidx.lifecycle.LifecycleEventObserver { _,event ->
                if(event==androidx.lifecycle.Lifecycle.Event.ON_PAUSE) player.pause()
            }
            lifecycle.addObserver(observer)
            onDispose { lifecycle.removeObserver(observer);player.release() }
        }
        if(failed) Text("Não foi possível reproduzir este vídeo.")
        else androidx.compose.ui.viewinterop.AndroidView(
            factory={ context ->
                (android.view.LayoutInflater.from(context).inflate(R.layout.video,null) as androidx.media3.ui.PlayerView)
                    .also { it.player=player;it.showController() }
            },modifier=Modifier.fillMaxSize())
    }
}

@Composable
private fun Choice(title:String,options:List<String>,value:String,color:Color,select:(Int)->Unit){
    var open by remember {mutableStateOf(false)}
    Field(title,value,color){open=true}
    if(open) Picker(title,options,{open=false}){select(options.indexOf(it));open=false}
}

@Composable
private fun Field(title:String,value:String,color:Color,click:()->Unit){
    Row(Modifier.fillMaxWidth().clip(round).background(color).clickable(onClick=click).padding(16.dp),
        verticalAlignment=Alignment.CenterVertically){
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onPrimaryContainer){
        Text(title,Modifier.width(86.dp),fontWeight=FontWeight.Bold)
        Text(value,Modifier.weight(1f))
        Text(" ›",fontSize=22.sp)
        }
    }
}

@Composable
private fun Picker(title:String,options:List<String>,close:()->Unit,select:(String)->Unit){
    AlertDialog(onDismissRequest=close,title={Text(title)},text={
        if(options.isEmpty()) Text("Nenhuma outra pasta com mídia acessível.")
        else LazyColumn(Modifier.heightIn(max=420.dp)){
            items(options){ item -> Text(item,Modifier.fillMaxWidth().clickable {select(item)}.padding(14.dp)) }
        }
    },confirmButton={TextButton(close){Text("Fechar")}})
}



@Composable
private fun BadgeText(mark:Boolean,done:Boolean){
    val label=if(mark) (if(done) "Marcado" else "← Marcar") else (if(done) "Mantido" else "Manter →")
    Text(label,Modifier.background(if(mark) Color(0xff96334c) else Color(0xff09644d),round)
        .padding(horizontal=12.dp,vertical=8.dp),color=Color.White,fontWeight=FontWeight.Bold)
}

@Composable
private fun FullPage(close:()->Unit,body:@Composable ColumnScope.()->Unit){
    androidx.compose.ui.window.Dialog(onDismissRequest=close,
        properties=androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth=false)){
        Surface(Modifier.fillMaxSize()){
            Column(Modifier.safeDrawingPadding().padding(12.dp),content=body)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CalendarScreen(start:Long?,end:Long?,close:()->Unit,apply:(Long?,Long?)->Unit){
    val dates=rememberDateRangePickerState(initialSelectedStartDateMillis=start,initialSelectedEndDateMillis=end,
        initialDisplayedMonthMillis=start ?: System.currentTimeMillis())
    FullPage(close){
        Row(verticalAlignment=Alignment.CenterVertically){
            TextButton(close){Text("Cancelar")}
            Spacer(Modifier.weight(1f))
            TextButton({apply(null,null)}){Text("Todas as datas")}
        }
        DateRangePicker(state=dates,modifier=Modifier.weight(1f),title=null,showModeToggle=false,
            headline={
                val a=dates.selectedStartDateMillis?.dayUTC()?.format(fmt)
                val b=dates.selectedEndDateMillis?.dayUTC()?.format(fmt)
                Text(listOfNotNull(a,b).joinToString(" – ").ifEmpty{"Escolha um dia ou intervalo"},
                    Modifier.padding(12.dp),fontSize=18.sp,fontWeight=FontWeight.Bold)
            })
        Button({apply(dates.selectedStartDateMillis,dates.selectedEndDateMillis)},Modifier.fillMaxWidth(),
            enabled=dates.selectedStartDateMillis!=null){
            Text(if(dates.selectedEndDateMillis==null) "Aplicar dia" else "Aplicar intervalo")
        }
    }
}

@Composable
private fun Folders(paths:List<String>,initial:String,moving:Boolean,close:()->Unit,choose:(String)->Unit){
    var path by rememberSaveable {mutableStateOf(initial)}
    val children=remember(paths,path){
        paths.filter { it.startsWith(path) && it!=path }
            .map { it.removePrefix(path).substringBefore('/') }.distinct().sortedBy { it.lowercase() }
    }
    fun up(){ if(path.isEmpty()) close() else path=path.trimEnd('/').substringBeforeLast('/',"").let { if(it=="") "" else "$it/" } }
    FullPage({up()}){
        Row(verticalAlignment=Alignment.CenterVertically){
            TextButton({up()}){Text("← Voltar")}
            Spacer(Modifier.weight(1f))
            TextButton(close){Text("Cancelar")}
        }
        Text(if(moving) "Mover para" else "Escolher pasta",fontSize=24.sp,fontWeight=FontWeight.Bold)
        TextButton({path=""}){Text("Armazenamento interno")}
        if(path!="") Text(path.trimEnd('/').replace("/","  ›  "),Modifier.padding(8.dp),fontWeight=FontWeight.Bold)
        key(path){
            LazyColumn(Modifier.weight(1f)){
                items(children){name ->
                    Row(Modifier.fillMaxWidth().clickable { path+="$name/" }.padding(16.dp)){
                        Text("📁  ")
                        Text(name,Modifier.weight(1f))
                        Text("›")
                    }
                    HorizontalDivider()
                }
                if(children.isEmpty()) item { Text("Nenhuma subpasta com mídia acessível.",Modifier.padding(16.dp)) }
            }
        }
        if(!moving && path!="") Text("Inclui as subpastas",Modifier.padding(8.dp))
        Button({choose(path)},Modifier.fillMaxWidth(),enabled=!moving || path in paths){
            Text(if(moving) "Mover para cá" else if(path=="") "Todas as pastas" else "Usar esta pasta")
        }
    }
}




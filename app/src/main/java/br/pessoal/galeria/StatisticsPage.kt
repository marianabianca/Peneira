package br.pessoal.galeria

import android.text.format.Formatter
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val brazil=Locale.forLanguageTag("pt-BR")
private val shape=RoundedCornerShape(24.dp)

@Composable
internal fun StatisticsPage(history:History,start:String,version:Int,busy:Boolean,limited:Boolean){
    var data by remember { mutableStateOf<ReviewStats?>(null) }
    LaunchedEffect(version,busy){
        if(!busy) data=history.statistics()
    }
    val stats=data
    if(stats==null){
        if(!busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        return
    }
    val context=LocalContext.current
    val colors=MaterialTheme.colorScheme
    val format=remember { NumberFormat.getIntegerInstance(brazil) }
    val date=LocalDate.parse(start).format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
    val large=LocalDensity.current.fontScale>1.3f
    val discarded=Color(0xffe87565)
    val recovery=Formatter.formatShortFileSize(context,stats.recovered)
    val speed=stats.perHour
    val best=stats.best
    var details by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom=16.dp),
        verticalArrangement=Arrangement.spacedBy(12.dp)){
        Surface(onClick={details=!details},shape=RoundedCornerShape(18.dp),
            color=neutralCard,contentColor=colors.onSurface){
            Column(Modifier.fillMaxWidth().animateContentSize().padding(14.dp)){
                Row(verticalAlignment=Alignment.CenterVertically){
                    Icon(painterResource(R.drawable.stats),null,Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    val count=when(stats.sessions){
                        0L -> "Histórico desde $date"
                        1L -> "1 sessão desde $date"
                        else -> "${format.format(stats.sessions)} sessões desde $date"
                    }
                    Text(count,Modifier.weight(1f),style=MaterialTheme.typography.labelLarge)
                    Text(if(details) "Fechar" else "Detalhes",fontWeight=FontWeight.SemiBold,
                        style=MaterialTheme.typography.labelLarge)
                }
                if(details){
                    val paragraphs=listOf(
                        "A revisão conta como sessão após a primeira decisão. O ritmo usa o tempo entre decisões, sem pausas acima de um minuto ou tempo em segundo plano.",
                        "Os totais incluem decisões anteriores salvas. Movimentações antigas aparecem em Mantidos. Exclusões antigas sem registro individual não entram na contagem.",
                        "Descartados inclui envios à lixeira ainda pendentes e exclusões estimadas. Marcar, por si só, não libera espaço.",
                        "O espaço recuperado inclui o histórico anterior. O recorde mensal considera o mês em que o Peneira identificou a liberação."
                    )
                    paragraphs.forEach { Text(it,Modifier.padding(top=10.dp),style=MaterialTheme.typography.bodySmall) }
                }
            }
        }
        @Composable fun recoveredCard(modifier:Modifier)=Metric(modifier,R.drawable.storage,recovery,
            "Espaço recuperado","Estimativa local")
        @Composable fun speedCard(modifier:Modifier)=Metric(modifier,R.drawable.speed,
            speed?.let { format.format(it) } ?: "—","Ritmo de revisão",
            if(speed==null) "${stats.samples} de 5 decisões" else "Itens por hora")
        if(large){
            recoveredCard(Modifier.fillMaxWidth())
            speedCard(Modifier.fillMaxWidth())
        } else Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min),horizontalArrangement=Arrangement.spacedBy(12.dp)){
            recoveredCard(Modifier.weight(1f).fillMaxHeight())
            speedCard(Modifier.weight(1f).fillMaxHeight())
        }
        Panel {
            Row(verticalAlignment=Alignment.CenterVertically){
                Text("Itens revisados",Modifier.weight(1f),style=MaterialTheme.typography.titleMedium)
                Text(format.format(stats.total),fontSize=24.sp,fontWeight=FontWeight.Bold)
            }
            val parts=listOf(
                Segment("Mantidos",stats.kept,Color(0xff5eac8c)),
                Segment("Movidos",stats.moved,Color(0xffefa05f)),
                Segment("Marcados",stats.marked,Color(0xff9986d9)),
                Segment("Descartados",stats.discarded,discarded))
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth().height(12.dp).clip(CircleShape).background(colors.surfaceContainerHighest)){
                parts.filter { it.value>0 }.forEach {
                    Box(Modifier.fillMaxHeight().weight(it.value.toFloat()).background(it.color))
                }
            }
            Spacer(Modifier.height(8.dp))
            parts.chunked(if(large) 1 else 2).forEach { pair ->
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)){
                    pair.forEach { part ->
                        Row(Modifier.weight(1f).padding(top=9.dp).semantics(mergeDescendants=true){},
                            verticalAlignment=Alignment.CenterVertically){
                            Box(Modifier.size(10.dp).background(part.color,CircleShape))
                            Spacer(Modifier.width(6.dp))
                            Text(part.name,Modifier.weight(1f),style=MaterialTheme.typography.bodySmall)
                            Text(format.format(part.value),style=MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
            if(stats.discarded>0){
                HorizontalDivider(Modifier.padding(vertical=12.dp))
                Text("Dos descartados, ${format.format(stats.awaiting)} ainda aguardam confirmação.",
                    style=MaterialTheme.typography.bodySmall,color=colors.onSurfaceVariant)
            }
            if(limited) Text("O Android limitou a verificação da lixeira.",style=MaterialTheme.typography.bodySmall)
        }
        Panel {
            Text("Seu estilo de limpeza",style=MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            val profile=when {
                stats.total==0L -> "Vamos descobrir?"
                stats.percent<25 -> "Guardiã de memórias"
                stats.percent<60 -> "Olhar seletivo"
                else -> "Essencialista"
            }
            val hint=when {
                stats.total==0L -> "Revise suas primeiras fotos para ver seu perfil."
                stats.discarded==0L -> "Você ainda não descartou nenhum dos itens registrados."
                else -> "Você descartou ${format.format(stats.discarded)} de ${format.format(stats.total)} itens revisados."
            }
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
                Column(Modifier.weight(1f)){
                    Text(profile,color=colors.primary,fontSize=19.sp,lineHeight=23.sp,fontWeight=FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text(hint,style=MaterialTheme.typography.bodyMedium,color=colors.onSurfaceVariant)
                }
                if(stats.total>0){
                    var ready by remember { mutableStateOf(false) }
                    LaunchedEffect(Unit){ready=true}
                    val fraction by animateFloatAsState(if(ready) stats.discarded.toFloat()/stats.total else 0f,tween(480))
                    Box(Modifier.size(if(large) 92.dp else 76.dp),contentAlignment=Alignment.Center){
                        Canvas(Modifier.fillMaxSize().padding(4.dp)){
                            val stroke=Stroke(7.dp.toPx(),cap=StrokeCap.Round)
                            drawCircle(colors.surfaceContainerHighest,style=stroke)
                            if(fraction>0) drawArc(discarded,-90f,360f*fraction,false,style=stroke)
                        }
                        Text("${stats.percent}%",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
                    }
                }
            }
        }
        Panel {
            Text("Melhor mês",style=MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            if(best==null){
                Text("Seu primeiro mês aparecerá após uma nova sessão de revisão.",
                    style=MaterialTheme.typography.bodyMedium,color=colors.onSurfaceVariant)
            } else {
                val month=best.month.format(DateTimeFormatter.ofPattern("MMMM 'de' uuuu",brazil))
                Text(month.replaceFirstChar { it.titlecase(brazil) },fontSize=21.sp,
                    fontWeight=FontWeight.Bold,color=colors.primary)
                Spacer(Modifier.height(5.dp))
                val sessions=if(best.sessions==1L) "1 sessão" else "${format.format(best.sessions)} sessões"
                Text("$sessions  ·  ${Formatter.formatShortFileSize(context,best.bytes)} recuperados",
                    style=MaterialTheme.typography.bodyMedium)
                if(best.bytes==0L) Text("Por sessões, até a primeira liberação de espaço.",
                    style=MaterialTheme.typography.bodySmall,color=colors.onSurfaceVariant)
            }
        }
    }
}

private data class Segment(val name:String, val value:Long, val color:Color)

@Composable
private fun Panel(content:@Composable ColumnScope.()->Unit){
    Surface(Modifier.fillMaxWidth(),shape=shape,color=neutralCard,contentColor=MaterialTheme.colorScheme.onSurface){
        Column(Modifier.padding(18.dp),content=content)
    }
}

@Composable
private fun Metric(modifier:Modifier,icon:Int,value:String,label:String,caption:String){
    val colors=MaterialTheme.colorScheme
    Surface(modifier,shape=shape,color=neutralCard,contentColor=colors.onSurface){
        Column(Modifier.padding(16.dp)){
            Box(Modifier.size(38.dp).background(colors.primaryContainer,RoundedCornerShape(13.dp)),
                contentAlignment=Alignment.Center){
                Icon(painterResource(icon),null,tint=colors.onPrimaryContainer,modifier=Modifier.size(22.dp))
            }
            Spacer(Modifier.height(12.dp))
            Text(value,fontSize=if(value.length>7) 21.sp else 25.sp,lineHeight=30.sp,fontWeight=FontWeight.Bold)
            Text(label,style=MaterialTheme.typography.labelLarge)
            Text(caption,style=MaterialTheme.typography.bodySmall,color=colors.onSurfaceVariant)
        }
    }
}

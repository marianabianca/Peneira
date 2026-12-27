package br.pessoal.galeria

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
internal fun ReviewAction(
    remaining:Int, total:Int, marked:Int, busy:Boolean,
    onReview:()->Unit, onMarked:()->Unit
){
    val colors=MaterialTheme.colorScheme
    val finished=remaining==0 && !busy
    val label=when {
        busy -> "Carregando galeria…"
        finished && marked>0 -> "Ver marcados ($marked)"
        total==0 -> "Nenhum resultado"
        finished -> "Revisão concluída"
        remaining<total -> "Continuar revisão"
        else -> "Revisar agora"
    }
    val detail=when {
        busy -> null
        total==0 -> "Experimente outros filtros"
        finished -> "Tudo revisado neste filtro"
        remaining==1 -> "1 arquivo para revisar"
        else -> "$remaining arquivos para revisar"
    }
    val active=!busy && (remaining>0 || marked>0)
    Button(
        onClick=if(finished) onMarked else onReview,
        enabled=active,
        modifier=Modifier.fillMaxWidth().heightIn(min=72.dp),
        shape=RoundedCornerShape(24.dp),
        colors=ButtonDefaults.buttonColors(colors.primary,colors.onPrimary,
            colors.surfaceContainerHigh,colors.onSurfaceVariant),
        elevation=ButtonDefaults.buttonElevation(defaultElevation=4.dp,pressedElevation=1.dp),
        contentPadding=PaddingValues(start=22.dp,end=16.dp,top=12.dp,bottom=12.dp)
    ){
        Column(Modifier.weight(1f)){
            Text(label,style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
            if(detail!=null) Text(detail,style=MaterialTheme.typography.bodyMedium)
        }
        if(active) Box(Modifier.size(40.dp).background(colors.onPrimary,CircleShape),
            contentAlignment=Alignment.Center){
            Icon(painterResource(R.drawable.forward),null,tint=colors.primary)
        }
    }
}

package br.pessoal.galeria

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import java.text.NumberFormat
import java.util.Locale

@Composable
internal fun rememberCounts(): NumberFormat = remember {
    NumberFormat.getIntegerInstance(Locale.forLanguageTag("pt-BR"))
}

@Composable
internal fun ReviewAction(
    remaining:Int, total:Int, marked:Int, busy:Boolean,
    onReview:()->Unit, onMarked:()->Unit
){
    val numbers = rememberCounts()
    val finished=remaining==0 && !busy
    val label=when {
        busy -> "Carregando galeria…"
        finished && marked>0 -> "Ver marcados (${numbers.format(marked)})"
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
        else -> "${numbers.format(remaining)} arquivos para revisar"
    }
    val active=!busy && (remaining>0 || marked>0)
    HomeButton(label,detail,active,if(finished) onMarked else onReview)
}

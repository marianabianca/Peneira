package br.pessoal.galeria

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
internal fun HomePage(
    dark: Boolean, theme: String, busy: Boolean, access: Boolean,
    folder: String, filters: String, recovered: String, pending: String?, limited: Boolean,
    onTheme: () -> Unit, onTrash: () -> Unit, onStats: () -> Unit, onOptions: () -> Unit,
    onFolder: () -> Unit, onFilters: () -> Unit, onAccess: () -> Unit,
    summary: @Composable () -> Unit, review: @Composable () -> Unit
) {
    val c = homeColors(dark)
    CompositionLocalProvider(LocalHome provides c, LocalContentColor provides c.ink) {
        Box(Modifier.fillMaxSize().background(c.canvas).safeDrawingPadding(), Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 560.dp).fillMaxSize().padding(horizontal = 20.dp)) {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 8.dp)) {
                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Icon(painterResource(R.drawable.peneira), null,
                            Modifier.size(36.dp).graphicsLayer { scaleX = 1.65f; scaleY = 1.65f },
                            tint = c.accent)
                        Text("Peneira", Modifier.padding(start = 8.dp).weight(1f).semantics { heading() },
                            style = HomeType.brand)
                        HomeIcon(R.drawable.trash, "Lixeira", onTrash)
                        HomeIcon(if (dark) R.drawable.moon else R.drawable.sun, "Tema · " + theme, onTheme)
                    }
                    Spacer(Modifier.height(12.dp))
                    if (access) summary()
                    else {
                        Column(Modifier.fillMaxWidth().background(c.panel, HomeShape).padding(24.dp)) {
                            Text("Sua galeria, no seu ritmo", style = HomeType.brand)
                            Spacer(Modifier.height(12.dp))
                            Text("Escolha as fotos e os vídeos que quer organizar. Seus arquivos ficam no celular.",
                                color = c.muted, style = HomeType.body)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth().homeClick(label = "Abrir estatísticas", action = onStats)
                        .padding(horizontal = 4.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Icon(painterResource(R.drawable.stats), null, Modifier.size(24.dp), tint = c.accent)
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text("Espaço recuperado", style = HomeType.note, color = c.muted)
                            Text(recovered, Modifier.fillMaxWidth().loadingLine(busy, 80.dp), style = HomeType.title)
                        }
                        Text("Estatísticas", Modifier.widthIn(max = 120.dp), style = HomeType.label, color = c.accent)
                        Chevron()
                    }
                    if (pending != null) {
                        Text("Aguardando confirmação · " + pending +
                            if (limited) "\nAlguns itens da lixeira ainda não puderam ser verificados." else "",
                            Modifier.padding(start = 40.dp, bottom = 8.dp), style = HomeType.note, color = c.muted)
                    }
                    if (access) {
                        Spacer(Modifier.height(20.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Sua revisão", Modifier.weight(1f).semantics { heading() }, style = HomeType.title)
                            HomeIcon(R.drawable.more, "Mais opções de revisão", onOptions)
                        }
                        Spacer(Modifier.height(8.dp))
                        Column(Modifier.fillMaxWidth().background(c.panel, HomeShape).padding(vertical = 4.dp)) {
                            SettingRow(R.drawable.folder, "Pasta", folder, onFolder, enabled = !busy)
                            SettingRow(R.drawable.tune, "Filtros", filters, onFilters)
                        }
                    }
                }
                Box(Modifier.padding(top = 12.dp, bottom = 16.dp)) {
                    if (access) review()
                    else HomeButton("Permitir acesso à galeria", null, true, onAccess)
                }
            }
        }
    }
}

@Composable
private fun HomeIcon(icon: Int, description: String, action: () -> Unit) {
    Box(Modifier.size(48.dp).homeClick(CircleShape, action = action), Alignment.Center) {
        Icon(painterResource(icon), description, Modifier.size(24.dp))
    }
}

@Composable
private fun Chevron() {
    Icon(painterResource(R.drawable.chevron), null, Modifier.padding(start = 4.dp).size(20.dp),
        tint = LocalHome.current.muted)
}

@Composable
private fun SettingRow(icon: Int, title: String, value: String, action: () -> Unit, enabled: Boolean = true) {
    val c = LocalHome.current
    Row(Modifier.fillMaxWidth().homeClick(enabled = enabled, action = action)
        .padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(icon), null, Modifier.size(24.dp), tint = if (enabled) c.accent else c.muted)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(title, style = HomeType.note, color = c.muted)
            Text(value, style = HomeType.label, color = if (enabled) c.ink else c.muted,
                maxLines = if (icon == R.drawable.folder) 2 else Int.MAX_VALUE, overflow = TextOverflow.Ellipsis)
        }
        Chevron()
    }
}

@Composable
internal fun HomeButton(label: String, detail: String?, enabled: Boolean, action: () -> Unit) {
    val c = LocalHome.current
    val color = if (enabled) c.onAccent else c.muted
    Row(Modifier.fillMaxWidth().heightIn(min = 72.dp)
        .homeClick(HomeShape, enabled, filled = true, action = action)
        .padding(start = 24.dp, end = 20.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 8.dp)) {
            Text(label, style = HomeType.title, color = color)
            if (detail != null) Text(detail, style = HomeType.note, color = color)
        }
        Icon(painterResource(R.drawable.forward), null, Modifier.size(28.dp), tint = color)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HomeSheet(dark: Boolean, title: String, close: () -> Unit, body: @Composable ColumnScope.() -> Unit) {
    val c = homeColors(dark)
    CompositionLocalProvider(LocalHome provides c) {
        ModalBottomSheet(onDismissRequest = close, sheetState = rememberModalBottomSheetState(
            skipPartiallyExpanded = true), containerColor = c.canvas, contentColor = c.ink) {
            Column(Modifier.widthIn(max = 560.dp).fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 16.dp)) {
                Text(title, Modifier.semantics { heading() }, style = HomeType.brand)
                Spacer(Modifier.height(16.dp))
                body()
                Spacer(Modifier.height(16.dp))
                Box(Modifier.fillMaxWidth().heightIn(min = 52.dp).homeClick(HomeShape, filled = true, action = close),
                    contentAlignment = Alignment.Center) {
                    Text("Concluir", color = c.onAccent, style = HomeType.label)
                }
            }
        }
    }
}

@Composable
internal fun SheetAction(title: String, enabled: Boolean = true, action: () -> Unit) {
    val c = LocalHome.current
    Text(title, Modifier.fillMaxWidth().homeClick(enabled = enabled, action = action).padding(12.dp),
        color = if (enabled) c.accent else c.muted, style = HomeType.label)
}

@Composable
internal fun SheetChoices(title: String, items: List<String>, active: Int, choose: (Int) -> Unit) {
    val c = LocalHome.current
    if (title.isNotEmpty()) Text(title, Modifier.padding(start = 12.dp, top = 16.dp, bottom = 4.dp)
        .semantics { heading() }, style = HomeType.note, color = c.muted)
    items.forEachIndexed { index, item ->
        val current = index == active
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics { selected = current }
            .homeClick(role = Role.RadioButton) { choose(index) }.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text(item, Modifier.weight(1f), style = HomeType.label, color = if (current) c.accent else c.ink)
            if (current) Icon(painterResource(R.drawable.done), null, Modifier.size(24.dp), tint = c.accent)
        }
    }
}

@Composable
internal fun FilterSheet(dark: Boolean, dates: String, types: List<String>, kind: Int,
                         orders: List<String>, order: Int, calendar: () -> Unit,
                         setKind: (Int) -> Unit, setOrder: (Int) -> Unit, reset: () -> Unit, close: () -> Unit) {
    HomeSheet(dark, "Filtros da revisão", close) {
        Box(Modifier.background(LocalHome.current.panel, HomeShape)) {
            SettingRow(R.drawable.calendar, "Período", dates, calendar)
        }
        SheetChoices("Tipo de arquivo", types, kind, setKind)
        SheetChoices("Ordem", orders, order, setOrder)
        SheetAction("Limpar filtros", action = reset)
    }
}

package br.pessoal.galeria

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

internal data class HomeMetric(val title: String, val value: String, val detail: String,
                               val action: (() -> Unit)? = null)

@Composable
internal fun HomeSummary(pager: PagerState, pages: List<HomeMetric>, loading: Boolean) {
    val c = LocalHome.current
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxWidth().clip(HomeShape).background(c.panel)) {
        HorizontalPager(state = pager, modifier = Modifier.fillMaxWidth()) { index ->
            val page = pages[index]
            val action = page.action
            val target = if (action == null) Modifier else Modifier.homeClick(
                HomeShape, enabled = !loading, label = page.detail, action = action)
            BoxWithConstraints(Modifier.fillMaxWidth().then(target).padding(start = 20.dp,
                end = 20.dp, top = 20.dp).semantics(mergeDescendants = true) {}) {
                val showArt = maxWidth >= 272.dp && androidx.compose.ui.platform.LocalDensity.current.fontScale <= 1.2f
                if (showArt) PhotoStack(Modifier.size(88.dp).align(Alignment.TopEnd))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    val besideArt = Modifier.fillMaxWidth().padding(end = if (showArt) 92.dp else 0.dp)
                    Text(page.title, besideArt, color = c.muted, style = HomeType.overline)
                    Text(page.value, besideArt.loadingLine(loading, 136.dp),
                        color = c.ink, style = HomeType.metric)
                    Row(Modifier.fillMaxWidth().heightIn(min = 32.dp).padding(top = 8.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text(page.detail, Modifier.weight(1f, fill = false).loadingLine(loading, 176.dp),
                            color = if (action != null) c.accent else c.muted,
                            style = if (action != null) HomeType.label else HomeType.body,
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                        if (!loading && action != null) Icon(painterResource(R.drawable.forward), null,
                            Modifier.padding(start = 8.dp).size(20.dp), tint = c.accent)
                    }
                }
            }
        }
        Row(Modifier.align(Alignment.CenterHorizontally)) {
            pages.forEachIndexed { index, page ->
                val current = pager.currentPage == index
                val width by animateDpAsState(if (current) 20.dp else 8.dp, tween(180), label = "Página")
                Box(Modifier.size(24.dp, 48.dp).semantics {
                    contentDescription = "Página " + (index + 1) + " de " + pages.size + ", " + page.title
                    selected = current
                }.homeClick(role = Role.Tab) { scope.launch { pager.animateScrollToPage(index) } },
                    contentAlignment = Alignment.Center) {
                    Box(Modifier.size(width, 8.dp).background(if (current) c.accent else c.muted, HomeShape))
                }
            }
        }
    }
}

// A tiny landscape print, drawn with the user's Material palette. No media access required.
@Composable
private fun PhotoStack(modifier: Modifier) {
    val c = LocalHome.current
    val paper = c.accent
    val sky = lerp(c.panel, paper, .22f)
    val hill = lerp(c.panel, paper, .52f)
    Canvas(modifier) {
        scale(size.width / 88f, pivot = Offset.Zero) {
            rotate(13f, Offset(52f, 44f)) {
                drawRoundRect(hill, Offset(26f, 12f), Size(52f, 64f), CornerRadius(10f))
            }
            rotate(-10f, Offset(36f, 48f)) {
                drawRoundRect(c.panel, Offset(7f, 15f), Size(58f, 66f), CornerRadius(12f))
                drawRoundRect(paper, Offset(9f, 17f), Size(54f, 62f), CornerRadius(10f))
                val frame = RoundRect(Rect(14f, 22f, 58f, 66f), CornerRadius(6f))
                clipPath(Path().apply { addRoundRect(frame) }) {
                    drawRect(sky)
                    drawCircle(paper, 6f, Offset(27f, 35f))
                    drawCircle(hill, 26f, Offset(55f, 65f))
                    drawCircle(c.panel, 24f, Offset(25f, 72f))
                }
            }
            translate(66f, 14f) {
                drawPath(Path().apply {
                    moveTo(0f, -14f)
                    quadraticTo(2f, -2f, 14f, 0f)
                    quadraticTo(2f, 2f, 0f, 14f)
                    quadraticTo(-2f, 2f, -14f, 0f)
                    quadraticTo(-2f, -2f, 0f, -14f)
                    close()
                }, paper)
            }
        }
    }
}

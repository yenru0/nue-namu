package yenru0.yrkaier.nue.namu.graph

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import kotlin.math.ln
import kotlin.math.min
import kotlin.math.sqrt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import yenru0.yrkaier.nue.namu.R
import yenru0.yrkaier.nue.namu.Strings
import yenru0.yrkaier.nue.namu.ui.EmptyState
import yenru0.yrkaier.nue.namu.ui.FullScreen

private class Positions(val x: FloatArray, val y: FloatArray)

@Composable
fun GraphScreen(current: String?, visits: Map<String, Int>, load: suspend () -> Map<String, Set<String>>, onOpen: (String) -> Unit, onClose: () -> Unit) {
    var links by remember { mutableStateOf<Map<String, Set<String>>?>(null) }
    var focused by remember { mutableStateOf(false) }
    var unread by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) { links = load() }
    FullScreen(Strings.graph, onClose) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            val data = links
            Row(Modifier.padding(horizontal = 16.dp), Arrangement.spacedBy(8.dp)) {
                FilterChip(!focused, { focused = false }, { Text(Strings.all) })
                FilterChip(focused, { focused = true }, { Text(Strings.currentArticle) }, enabled = data != null && current != null && current in data)
                FilterChip(unread, { unread = !unread }, { Text(Strings.unreadArticles) })
            }
            when {
                data == null -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
                data.isEmpty() -> EmptyState(R.drawable.ic_hub, Strings.graphEmpty)
                else -> {
                    val graph = remember(data, focused, unread) { buildGraph(data, current.takeIf { focused }, unread) }
                    key(graph) { GraphCanvas(graph, current, visits, onOpen) }
                }
            }
        }
    }
}

@Composable
private fun GraphCanvas(graph: Graph, current: String?, visits: Map<String, Int>, onOpen: (String) -> Unit) {
    val layout = remember { ForceLayout(graph) }
    var positions by remember { mutableStateOf(Positions(layout.x.copyOf(), layout.y.copyOf())) }
    var selected by remember { mutableStateOf<Int?>(null) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    var touched by remember { mutableStateOf(false) }
    var scale by remember { mutableFloatStateOf(1f) }
    var center by remember { mutableStateOf(Offset.Zero) }
    val near = remember(selected) {
        selected?.let { s -> graph.edges.mapNotNull { (a, b) -> if (a == s) b else if (b == s) a else null }.toSet() + s }
    }
    val order = remember {
        graph.nodes.indices.sortedWith(compareBy({ graph.nodes[it].title != current }, { !graph.nodes[it].read }, { -graph.nodes[it].degree }))
    }

    LaunchedEffect(size) {
        if (size == IntSize.Zero) return@LaunchedEffect
        do {
            positions = withContext(Dispatchers.Default) {
                repeat(3) { layout.step() }
                Positions(layout.x.copyOf(), layout.y.copyOf())
            }
            if (!touched) {
                val (x, y) = positions.x to positions.y
                val width = x.max() - x.min() + 160
                val height = y.max() - y.min() + 160
                scale = min(size.width / width, size.height / height).coerceIn(.1f, 4f)
                center = Offset((x.max() + x.min()) / 2, (y.max() + y.min()) / 2)
            }
            withFrameNanos { }
        } while (!layout.settled)
    }

    val colors = MaterialTheme.colorScheme
    val shown = remember { backbone(graph) }
    val most = remember(visits) { graph.nodes.maxOf { visits[it.title] ?: 0 } }
    val measurer = rememberTextMeasurer(0)
    val labelStyle = MaterialTheme.typography.labelSmall
    val density = LocalDensity.current
    val labels = remember(density, labelStyle) { arrayOfNulls<TextLayoutResult>(graph.nodes.size) }
    Box(Modifier.fillMaxSize().clipToBounds().onSizeChanged { size = it }) {
        Canvas(
            Modifier.fillMaxSize()
                .pointerInput(Unit) {
                    detectTransformGestures { at, pan, zoom, _ ->
                        touched = true
                        val middle = Offset(this.size.width / 2f, this.size.height / 2f)
                        val under = center + (at - middle) / scale
                        scale = (scale * zoom).coerceIn(.1f, 8f)
                        center = under - (at + pan - middle) / scale
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures { at ->
                        val point = center + (at - Offset(this.size.width / 2f, this.size.height / 2f)) / scale
                        val reach = 28.dp.toPx() / scale
                        selected = graph.nodes.indices.minByOrNull { (Offset(positions.x[it], positions.y[it]) - point).getDistanceSquared() }
                            ?.takeIf { (Offset(positions.x[it], positions.y[it]) - point).getDistance() < reach }
                    }
                },
        ) {
            val middle = Offset(this.size.width / 2, this.size.height / 2)
            fun at(i: Int) = middle + (Offset(positions.x[i], positions.y[i]) - center) * scale
            fun lines(edges: List<Pair<Int, Int>>, color: Color, width: Float, include: (Int, Int) -> Boolean) {
                val points = ArrayList<Offset>(edges.size * 2)
                for ((a, b) in edges) if (include(a, b)) { points += at(a); points += at(b) }
                drawPoints(points, PointMode.Lines, color, width)
            }
            val chosen = selected
            lines(shown, colors.outlineVariant.copy(alpha = if (chosen == null) .7f else .25f), 1.dp.toPx()) { a, b -> a != chosen && b != chosen }
            if (chosen != null) lines(graph.edges, colors.primary, 2.dp.toPx()) { a, b -> a == chosen || b == chosen }
            fun radius(i: Int) = (4 + 1.6f * sqrt(graph.nodes[i].degree.toFloat())).dp.toPx() * scale.coerceIn(.35f, 1.6f)
            graph.nodes.forEachIndexed { i, node ->
                val alpha = if (near == null || i in near) 1f else .25f
                val color = if (node.read) visitColor(visits[node.title] ?: 0, most) else colors.outline
                if (node.title == current) drawCircle(colors.onSurface, radius(i) + 4.dp.toPx(), at(i), alpha, Stroke(2.dp.toPx()))
                if (node.read) drawCircle(color, radius(i), at(i), alpha)
                else {
                    drawCircle(colors.surface, radius(i), at(i))
                    drawCircle(color, radius(i), at(i), alpha, Stroke(1.5.dp.toPx()))
                }
            }
            val screen = Rect(Offset.Zero, this.size)
            val taken = mutableListOf<Rect>()
            for (i in if (selected == null) order else listOf(selected!!) + order) {
                val node = graph.nodes[i]
                val top = at(i) + Offset(0f, radius(i) + 2.dp.toPx())
                if (near != null && i !in near || !screen.contains(top) || taken.size >= 80) continue
                val text = labels[i] ?: measurer.measure(
                    node.title, labelStyle, TextOverflow.Ellipsis, maxLines = 1, constraints = Constraints(maxWidth = 120.dp.roundToPx()),
                ).also { labels[i] = it }
                val box = Rect(top - Offset(text.size.width / 2f, 0f), text.size.toSize())
                if (taken.any { it.overlaps(box) }) continue
                taken += box
                drawText(text, if (node.read) colors.onSurface else colors.onSurfaceVariant, box.topLeft)
            }
        }
        selected?.let { i ->
            val node = graph.nodes[i]
            ElevatedCard(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(16.dp)) {
                Row(Modifier.padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(node.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(
                            Strings.nodeInfo(node.read, node.degree, visits[node.title]),
                            style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant,
                        )
                    }
                    Button({ onOpen(node.title) }) { Text(Strings.open) }
                }
            }
        } ?: Row(
            Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(16.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically,
        ) {
            val style = MaterialTheme.typography.labelMedium
            Text(
                Strings.graphTotal(graph.nodes.count { it.read }, graph.edges.size, shown.size),
                Modifier.weight(1f), style = style, color = colors.onSurfaceVariant,
            )
            if (most > 1) {
                Text(Strings.once, style = style, color = colors.onSurfaceVariant)
                Box(Modifier.size(64.dp, 8.dp).background(Brush.horizontalGradient(visitRamp), CircleShape))
                Text(Strings.visits(most), style = style, color = colors.onSurfaceVariant)
            }
        }
    }
}

private val visitRamp = listOf(Color(0xFF5B8DEF), Color(0xFFF2A33A), Color(0xFFE5484D))

private fun visitColor(count: Int, most: Int): Color {
    if (count <= 1 || most <= 1) return visitRamp[0]
    val t = ln(count.toFloat()) / ln(most.toFloat())
    return if (t < .5f) lerp(visitRamp[0], visitRamp[1], t * 2) else lerp(visitRamp[1], visitRamp[2], t * 2 - 1)
}

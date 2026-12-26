package yenru0.yrkaier.nue.namu.graph

import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

data class GraphNode(val title: String, val read: Boolean, val degree: Int)

class Graph(val nodes: List<GraphNode>, val edges: List<Pair<Int, Int>>)

fun buildGraph(links: Map<String, Set<String>>, focus: String?, unread: Boolean): Graph {
    val read: List<String>
    val extra: List<String>
    if (focus == null) {
        read = links.keys.take(300)
        extra = if (!unread) emptyList() else read.flatMap { links.getValue(it) }.filter { it !in links }
            .groupingBy { it }.eachCount().filterValues { it >= 2 }.entries.sortedByDescending { it.value }.take(150).map { it.key }
    } else {
        val out = links[focus].orEmpty()
        read = listOf(focus) + links.keys.filter { it != focus && (it in out || focus in links.getValue(it)) }.take(150)
        extra = if (unread) out.filter { it !in links && it != focus }.take(60) else emptyList()
    }
    val titles = (read + extra).distinct()
    val index = titles.withIndex().associate { it.value to it.index }
    val edges = LinkedHashSet<Pair<Int, Int>>()
    for ((i, title) in titles.withIndex()) for (target in links[title].orEmpty()) {
        val j = index[target] ?: continue
        if (i != j) edges += min(i, j) to max(i, j)
    }
    val degree = IntArray(titles.size)
    for ((a, b) in edges) { degree[a]++; degree[b]++ }
    return Graph(titles.mapIndexed { i, t -> GraphNode(t, t in links, degree[i]) }, edges.toList())
}

fun backbone(graph: Graph, limit: Int = 1500): List<Pair<Int, Int>> {
    if (graph.edges.size <= limit) return graph.edges
    val partners = Array(graph.nodes.size) { ArrayList<Int>() }
    for ((a, b) in graph.edges) { partners[a] += b; partners[b] += a }
    val each = max(1, limit / graph.nodes.size)
    return partners.flatMapIndexed { i, list ->
        list.sortedBy { graph.nodes[it].degree }.take(each).map { min(i, it) to max(i, it) }
    }.distinct()
}

class ForceLayout(private val graph: Graph) {
    private val n = graph.nodes.size
    val x = FloatArray(n) { SPACING * sqrt(it + .5f) * cos(it * 2.39996f) }
    val y = FloatArray(n) { SPACING * sqrt(it + .5f) * sin(it * 2.39996f) }
    private val vx = FloatArray(n)
    private val vy = FloatArray(n)
    private var heat = 1f
    val settled get() = heat < .01f

    fun step() {
        for (i in 0 until n) {
            for (j in i + 1 until n) {
                val dx = x[i] - x[j]
                val dy = y[i] - y[j]
                val push = heat * REPULSION / max(dx * dx + dy * dy, 100f)
                vx[i] += dx * push; vy[i] += dy * push
                vx[j] -= dx * push; vy[j] -= dy * push
            }
            vx[i] -= x[i] * GRAVITY * heat
            vy[i] -= y[i] * GRAVITY * heat
        }
        for ((a, b) in graph.edges) {
            val dx = x[b] - x[a]
            val dy = y[b] - y[a]
            val length = max(sqrt(dx * dx + dy * dy), 1f)
            // 연결이 많은 점은 덜 움직이게 나눠야 힘이 한 점에 쌓여 발산하지 않는다.
            val da = graph.nodes[a].degree.toFloat()
            val db = graph.nodes[b].degree.toFloat()
            val pull = heat * .8f * (length - SPACING * 1.5f) / length / min(da, db)
            vx[a] += dx * pull * db / (da + db); vy[a] += dy * pull * db / (da + db)
            vx[b] -= dx * pull * da / (da + db); vy[b] -= dy * pull * da / (da + db)
        }
        for (i in 0 until n) {
            vx[i] *= .6f; vy[i] *= .6f
            x[i] += vx[i]; y[i] += vy[i]
        }
        heat *= .985f
    }

    private companion object {
        const val SPACING = 60f
        const val REPULSION = 2500f
        const val GRAVITY = .03f
    }
}

package yenru0.yrkaier.nue.namu.graph

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GraphTest {
    private val links = mapOf("A" to setOf("B", "X", "Y"), "B" to setOf("A", "X"), "C" to setOf("Z"))
    private fun titles(g: Graph) = g.nodes.map { it.title }

    @Test fun wholeGraph() {
        assertEquals(listOf("A", "B", "C"), titles(buildGraph(links, null, false)))
        val g = buildGraph(links, null, true)
        assertEquals(listOf("A", "B", "C", "X"), titles(g))
        assertEquals(listOf(0 to 1, 0 to 3, 1 to 3), g.edges)
        assertEquals(listOf(2, 2, 0, 2), g.nodes.map { it.degree })
    }

    @Test fun focusedGraph() {
        assertEquals(listOf("A", "B", "X", "Y"), titles(buildGraph(links, "A", true)))
        assertEquals(listOf("C"), titles(buildGraph(links, "C", false)))
    }

    @Test fun layoutSettles() {
        val many = (0 until 300).associate { i -> "$i" to setOf("${i / 2}", "${(i * 7) % 300}") }
        val layout = ForceLayout(buildGraph(many, null, true))
        var steps = 0
        while (!layout.settled) { layout.step(); steps++ }
        assertTrue(steps < 400 && layout.x.all { it.isFinite() } && layout.y.all { it.isFinite() })
        for (i in layout.x.indices) for (j in 0 until i) assertFalse(layout.x[i] == layout.x[j] && layout.y[i] == layout.y[j])
    }

    @Test fun hubsDoNotExplode() {
        val targets = (0 until 200).map { "t$it" }.toSet()
        for (graph in listOf(buildGraph((0 until 6).associate { "$it" to targets }, null, true), buildGraph(mapOf("0" to targets), "0", true))) {
            val layout = ForceLayout(graph)
            while (!layout.settled) layout.step()
            assertTrue(layout.x.all { it.isFinite() && kotlin.math.abs(it) < 5000 })
        }
    }

    @Test fun backboneKeepsEveryNodeConnected() {
        val graph = buildGraph((0 until 200).associate { i -> "$i" to (0 until 200 step 4).map { "$it" }.toSet() }, null, false)
        val kept = backbone(graph, 600)
        assertTrue(kept.size <= 600 && graph.edges.containsAll(kept))
        assertEquals(graph.nodes.indices.toSet(), kept.flatMap { listOf(it.first, it.second) }.toSet())
        assertEquals(graph.edges, backbone(graph, 100_000))
    }
}

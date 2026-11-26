/*
 * This file is part of the uc-odrl project.
 */
package de.fraunhofer.aisec.ucodrl.checks

import de.fraunhofer.aisec.cpg.TranslationResult
import de.fraunhofer.aisec.cpg.graph.*
import de.fraunhofer.aisec.cpg.graph.concepts.GenericLLMConcept
import de.fraunhofer.aisec.cpg.graph.concepts.GenericLLMOperation
import de.fraunhofer.aisec.cpg.graph.expressions.Call
import de.fraunhofer.aisec.cpg.graph.expressions.MemberCall
import de.fraunhofer.aisec.ucodrl.Finding
import de.fraunhofer.aisec.ucodrl.Verdict
import de.fraunhofer.aisec.ucodrl.hasAssetSource
import java.util.IdentityHashMap

fun dataArgument(call: Call): Node? =
    call.argumentEdges.firstOrNull { it.name == "data" }?.end
        ?: call.arguments.getOrNull(1)
        ?: call.arguments.firstOrNull()

fun dataArguments(call: Call, asset: String?): List<Node> {
    if (asset != null) {
        val candidates = call.arguments + listOfNotNull((call as? MemberCall)?.base)
        val carrying = candidates.filter { carriesAsset(it, asset) }
        if (carrying.isNotEmpty()) return carrying
    }
    return listOfNotNull(dataArgument(call))
}

fun carriesAsset(node: Node, asset: String): Boolean =
    node
        .followDFGEdgesUntilHit(
            direction = Backward(GraphToFollow.DFG),
            sensitivities = FieldSensitive + ContextSensitive,
            findAllPossiblePaths = false,
        ) {
            it.hasAssetSource(asset)
        }
        .fulfilled
        .isNotEmpty()

fun bindToAsset(
    result: TranslationResult,
    policyId: String,
    check: String,
    calls: List<Call>,
    asset: String?,
): Pair<List<Call>, List<Finding>> {
    if (asset == null) return calls to emptyList()
    if (result.nodes.none { it.hasAssetSource(asset) }) {
        val unbound =
            Finding(
                policyId,
                check,
                null,
                Verdict.UNDECIDABLE,
                "policy could not be bound: no source in the code is labelled with the asset $asset",
            )
        return emptyList<Call>() to listOf(unbound)
    }

    val relevant = mutableListOf<Call>()

    val skipped = mutableListOf<Finding>()
    calls.forEach { c ->
        // a handover is relevant if ANY of its arguments carries the asset,
        // not only the argument we would guess as "the data"
        val base = (c as? MemberCall)?.base
        if (
            c.arguments.isEmpty() ||
                c.arguments.any { carriesAsset(it, asset) } ||
                (base != null && carriesAsset(base, asset))
        )
            relevant += c
        else
            skipped +=
                Finding(
                    policyId,
                    check,
                    c.location,
                    Verdict.NOT_APPLICABLE,
                    "does not carry the protected asset $asset",
                )
    }
    return relevant to skipped
}

data class EogReach(val blockReached: Boolean, val unblockedEnd: Boolean, val complete: Boolean)

fun eogReach(
    start: Node,
    forward: Boolean,
    blocks: (Node) -> Boolean,
    limit: Int = 100_000,
): EogReach {
    val visited = IdentityHashMap<Node, Boolean>()
    val queue = ArrayDeque<Node>()
    var blockReached = false
    var unblockedEnd = false
    var steps = 0

    fun neighbours(n: Node): List<Node> = if (forward) n.nextEOG else n.prevEOG

    visited[start] = true
    neighbours(start).forEach { if (visited.put(it, true) == null) queue.addLast(it) }
    if (neighbours(start).isEmpty()) unblockedEnd = true

    while (queue.isNotEmpty()) {
        if (++steps > limit) return EogReach(blockReached, unblockedEnd, complete = false)
        val n = queue.removeFirst()

        // overlay nodes (labels) are only passed through, they are never a block themselves
        val overlay = n is GenericLLMOperation || n is GenericLLMConcept
        if (!overlay && blocks(n)) {
            blockReached = true
            continue
        }
        val next = neighbours(n)
        if (next.isEmpty()) unblockedEnd = true
        next.forEach { if (visited.put(it, true) == null) queue.addLast(it) }
    }
    return EogReach(blockReached, unblockedEnd, complete = true)
}

object Trace {
    var enabled = false

    fun log(msg: () -> String) {
        if (enabled) println("    [trace] ${msg()}")
    }
}

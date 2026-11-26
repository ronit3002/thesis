/*
 * This file is part of the uc-odrl project.
 */
package de.fraunhofer.aisec.ucodrl.checks

import de.fraunhofer.aisec.cpg.TranslationResult
import de.fraunhofer.aisec.cpg.graph.*
import de.fraunhofer.aisec.cpg.graph.concepts.GenericLLMConcept
import de.fraunhofer.aisec.cpg.graph.concepts.GenericLLMOperation
import de.fraunhofer.aisec.cpg.graph.expressions.BinaryOperator
import de.fraunhofer.aisec.cpg.graph.expressions.Call
import de.fraunhofer.aisec.cpg.graph.expressions.Expression
import de.fraunhofer.aisec.cpg.graph.expressions.InitializerList
import de.fraunhofer.aisec.cpg.query.*
import de.fraunhofer.aisec.ucodrl.Finding
import de.fraunhofer.aisec.ucodrl.Verdict
import de.fraunhofer.aisec.ucodrl.hasOp
import kotlin.collections.all
import kotlin.collections.contains

data class CodeBound(
    val operator: String,
    val value: Any?,
    val resolved: Boolean,
    val elapsed: Boolean = false,
)

private val mirror =
    mapOf("<" to ">", "<=" to ">=", ">" to "<", ">=" to "<=", "==" to "==", "!=" to "!=")

private fun reaches(node: Node, guard: Node): Boolean =
    node === guard ||
        node
            .followDFGEdgesUntilHit(
                direction = Backward(GraphToFollow.DFG),
                findAllPossiblePaths = false,
            ) {
                it === guard
            }
            .fulfilled
            .isNotEmpty()

private fun isResolved(v: Any?): Boolean =
    v != null && !(v is String && v.startsWith("{") && v.endsWith("}"))

private fun viaSubtraction(node: Node, guard: Node): Boolean {
    fun isMinus(n: Node) = n is BinaryOperator && n.operatorCode == "-"
    if (isMinus(node)) return true
    if (node === guard) return false
    return node
        .followDFGEdgesUntilHit(
            direction = Backward(GraphToFollow.DFG),
            findAllPossiblePaths = false,
        ) {
            isMinus(it)
        }
        .fulfilled
        .isNotEmpty()
}

fun collectionElements(node: Node): List<Any?>? {
    val lists = mutableListOf<InitializerList>()
    if (node is InitializerList) lists += node
    else
        node.followDFGEdgesUntilHit(
            direction = Backward(GraphToFollow.DFG),
            findAllPossiblePaths = false,
        ) { n ->
            if (n is InitializerList) {
                lists += n
                true
            } else false
        }
    val list = lists.singleOrNull() ?: return null
    val elements = list.astChildren.filterIsInstance<Expression>().map { it.evaluate() }
    return if (elements.all { isResolved(it) }) elements else null
}

fun codeBounds(result: TranslationResult, guard: Node): List<CodeBound> =
    result.nodes.filterIsInstance<BinaryOperator>().mapNotNull { cmp ->
        val code = cmp.operatorCode ?: return@mapNotNull null
        val isIn = code == "in"
        if (!isIn && code !in mirror) return@mapNotNull null
        val guardOnLeft = reaches(cmp.lhs, guard)
        if (!guardOnLeft && (isIn || !reaches(cmp.rhs, guard))) return@mapNotNull null
        val other = if (guardOnLeft) cmp.rhs else cmp.lhs
        val op = if (guardOnLeft) code else mirror.getValue(code)
        if (isIn) {
            val elements = collectionElements(other)
            CodeBound(op, elements, elements != null)
        } else {
            val value = other.evaluate()
            val guardSide = if (guardOnLeft) cmp.lhs else cmp.rhs
            CodeBound(op, value, isResolved(value), viaSubtraction(guardSide, guard))
        }
    }

private val ABORT_CALLS = setOf("abort", "exit", "_exit", "quit")
private val RAISE_NODES = setOf("Throw", "ThrowExpression", "Raise")

private val STATEMENT_PARENTS =
    setOf("Block", "Namespace", "TranslationUnit", "Component", "Function", "Method")

private fun calleeAborts(call: Call): Boolean? {
    val callees = call.invokes.filter { !it.isInferred }
    if (callees.isEmpty()) return null
    return callees.any { f ->
        val body = f.body ?: return@any false
        body.allChildren<Node>().any { it::class.simpleName in RAISE_NODES } ||
            body.allChildren<Call>().any { it.name.localName in ABORT_CALLS }
    }
}

fun guardIgnored(guard: Call): Boolean {
    val standsAlone = guard.astParent?.let { it::class.simpleName } in STATEMENT_PARENTS
    val consumers = guard.nextDFG.filter { it !is GenericLLMOperation && it !is GenericLLMConcept }
    return standsAlone && consumers.isEmpty() && calleeAborts(guard) == false
}

private fun unitOf(guard: Node, guardOps: Set<String>): String =
    guard.overlays
        .filterIsInstance<GenericLLMOperation>()
        .firstOrNull { op -> guardOps.any { it.equals(op.operationName, ignoreCase = true) } }
        ?.properties
        ?.properties
        ?.get("unit")
        ?.rawValue
        ?.toString() ?: "s"

fun valueFinding(
    result: TranslationResult,
    policyId: String,
    check: String,
    sink: Call,
    guardOps: Set<String>,
    policy: PolicyValue,
): Finding {
    // the labelled guard nodes that execute before this sink
    val guards =
        result.calls.filter { g ->
            g.hasOp(guardOps) &&
                g.followEOGEdgesUntilHit(
                        direction = Forward(GraphToFollow.EOG),
                        findAllPossiblePaths = false,
                    ) {
                        it === sink
                    }
                    .fulfilled
                    .isNotEmpty()
        }
    if (guards.isEmpty())
        return Finding(
            policyId,
            check,
            sink.location,
            Verdict.UNDECIDABLE,
            "guard present, but could not be located for the value check",
        )

    val results =
        guards.map { g ->
            val bounds = codeBounds(result, g)
            when {
                bounds.isEmpty() ->
                    Verdict.UNDECIDABLE to "guard present, but no comparison uses its result"
                bounds.any { !it.resolved } ->
                    Verdict.UNDECIDABLE to "a bound in the code is not statically resolvable"
                policy.valueKind == "duration" && bounds.any { !it.elapsed } ->
                    Verdict.UNDECIDABLE to
                        "the limit in the code is an absolute time; the start of the period is not known"
                policy.valueKind == "datetime" && bounds.any { it.elapsed } ->
                    Verdict.UNDECIDABLE to
                        "the code compares an elapsed time, the policy an absolute time"
                policy.valueKind == "string" ->
                    compareSets(policy, bounds.map { it.operator to it.value })
                else ->
                    compareToPolicyAll(
                        policy,
                        bounds.map { it.operator to it.value },
                        unitOf(g, guardOps),
                    )
            }
        }

    val verdict =
        when {
            results.any { it.first == Verdict.VIOLATED } -> Verdict.VIOLATED
            results.any { it.first == Verdict.UNDECIDABLE } -> Verdict.UNDECIDABLE
            else -> Verdict.SATISFIED
        }
    return Finding(
        policyId,
        check,
        sink.location,
        verdict,
        results.joinToString("; ") { it.second },
    )
}

fun dominatingGuardCheck(
    result: TranslationResult,
    policyId: String,
    sinkOps: Set<String>,
    guardOps: Set<String>,
    asset: String? = null,
    policyValue: PolicyValue? = null,
): List<Finding> {
    val check = "dominating_guard($guardOps -> $sinkOps)"
    val allSinks = result.calls.filter { it.hasOp(sinkOps) }

    if (allSinks.isEmpty())
        return listOf(
            Finding(
                policyId,
                check,
                null,
                Verdict.UNDECIDABLE,
                "no handover operation found in the code, nothing was checked",
            )
        )

    val (sinks, skipped) = bindToAsset(result, policyId, check, allSinks, asset)
    Trace.log {
        "sinks labelled $sinkOps at lines ${allSinks.map { it.location?.region?.startLine }}; bound: ${sinks.size}, skipped: ${skipped.size}"
    }

    return skipped +
        sinks.map { sink ->
            val r = eogReach(sink, forward = false, blocks = { it.hasOp(guardOps) })
            val deco = decoratorGuard(result, sink, guardOps, policyValue)
            Trace.log {
                "sink at line ${sink.location?.region?.startLine}: blockReached=${r.blockReached} (a $guardOps node is reached), unblockedEnd=${r.unblockedEnd}, complete=${r.complete}"
            }
            if (deco.reason.isNotEmpty()) Trace.log { "decorator: ${deco.verdict} ${deco.reason}" }

            if (deco.verdict == Verdict.SATISFIED)
                return@map Finding(policyId, check, sink.location, Verdict.SATISFIED, deco.reason)

            val guarded = r.blockReached
            val unguarded = r.unblockedEnd

            if (deco.verdict == Verdict.UNDECIDABLE && !(guarded && !unguarded))
                return@map Finding(policyId, check, sink.location, Verdict.UNDECIDABLE, deco.reason)

            when {
                !r.complete ->
                    Finding(
                        policyId,
                        check,
                        sink.location,
                        Verdict.UNDECIDABLE,
                        "search for guard $guardOps before the handover was cut off (graph too large)",
                    )

                guarded && !unguarded ->
                    if (policyValue == null) {
                        // the labelled guard calls that run before this handover
                        val reaching =
                            result.calls.filter { g ->
                                g.hasOp(guardOps) &&
                                    eogReach(g, forward = true, blocks = { it === sink })
                                        .blockReached
                            }
                        Trace.log {
                            "guard calls before the sink: ${reaching.map { "${it.name}@${it.location?.region?.startLine} ignored=${guardIgnored(it)}" }}"
                        }
                        if (reaching.isNotEmpty() && reaching.all { guardIgnored(it) })
                            Finding(
                                policyId,
                                check,
                                sink.location,
                                Verdict.VIOLATED,
                                "guard $guardOps is called before the handover, but its result is ignored and it does not stop the request",
                            )
                        else
                            Finding(
                                policyId,
                                check,
                                sink.location,
                                Verdict.SATISFIED,
                                "guard $guardOps precedes handover on all paths",
                            )
                    } else valueFinding(result, policyId, check, sink, guardOps, policyValue)

                guarded && unguarded ->
                    Finding(
                        policyId,
                        check,
                        sink.location,
                        Verdict.VIOLATED,
                        "guard $guardOps present on some paths only",
                    )
                else ->
                    Finding(
                        policyId,
                        check,
                        sink.location,
                        Verdict.VIOLATED,
                        "no guard $guardOps before handover",
                    )
            }
        }
}

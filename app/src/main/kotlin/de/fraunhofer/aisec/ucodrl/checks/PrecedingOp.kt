/*
 * This file is part of the uc-odrl project.
 */
package de.fraunhofer.aisec.ucodrl.checks

import de.fraunhofer.aisec.cpg.TranslationResult
import de.fraunhofer.aisec.cpg.graph.*
import de.fraunhofer.aisec.cpg.graph.concepts.GenericLLMOperation
import de.fraunhofer.aisec.cpg.graph.expressions.Call
import de.fraunhofer.aisec.cpg.query.*
import de.fraunhofer.aisec.ucodrl.Finding
import de.fraunhofer.aisec.ucodrl.Verdict
import de.fraunhofer.aisec.ucodrl.hasAssetSource
import de.fraunhofer.aisec.ucodrl.hasOp

fun precedingOpCheck(
    result: TranslationResult,
    policyId: String,
    sinkOps: Set<String>,
    requiredOps: Set<String>,
    asset: String? = null,
    inverseOps: Set<String> = emptySet(),
): List<Finding> {
    val check = "preceding_op($requiredOps -> $sinkOps)"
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

    return skipped +
        sinks.map { sink ->
            // the arguments that carry the asset (or the usual data argument if there is no asset)
            val dataArgs = dataArguments(sink, asset)
            if (dataArgs.isEmpty())
                return@map Finding(
                    policyId,
                    check,
                    sink.location,
                    Verdict.UNDECIDABLE,
                    "could not find the data argument of the handover call",
                )

            val reverting = inverseOps - requiredOps
            fun walk(start: Node) =
                start.followDFGEdgesUntilHit(
                    direction = Backward(GraphToFollow.DFG),
                    sensitivities = FieldSensitive + ContextSensitive,
                    findAllPossiblePaths = true,
                ) {
                    it.hasOp(requiredOps) || it.hasOp(reverting)
                }
            fun revertedOf(p: FulfilledAndFailedPaths) =
                p.fulfilled.filter { path ->
                    !path.nodes.last().hasOp(requiredOps) && path.nodes.last().hasOp(reverting)
                }

            val paths = dataArgs.map { walk(it) }.reduce { a, b -> a + b }

            // A path without the required operation only counts if it carries the protected
            // asset: other data written to the same sink is not covered by the policy.
            // Paths that were cut off (step limit, early stop) always count, because it is not
            // known where they would have led.
            val (missing, unrelated) =
                if (asset == null) paths.failed to emptyList()
                else
                    paths.failed.partition { (reason, p) ->
                        reason != FailureReason.PATH_ENDED ||
                            p.nodes.any { it.hasAssetSource(asset) }
                    }

            Trace.log {
                "sink at line ${sink.location?.region?.startLine}: data argument ${dataArgs.map { "'${it.code?.take(20)}'" }}, paths that reach $requiredOps: ${paths.fulfilled.size}, paths that do not: ${missing.size}" +
                    if (unrelated.isNotEmpty())
                        " (${unrelated.size} more ignored: they do not come from the asset)"
                    else ""
            }

            // the nearest operation to the handover decides: a path whose nearest hit is an inverse
            // op is reverted
            val reverted = revertedOf(paths)
            val good = paths.fulfilled.size - reverted.size
            val dataOk = good > 0 && reverted.isEmpty() && missing.isEmpty()

            // The data may also be protected by the channel it is written into (e.g. an
            // encrypting OutputStream). The sink label names that argument ("channel"); the
            // channel counts only if ALL its paths reach the required operation.
            val channel = channelArgument(sink, sinkOps)
            val channelPaths = channel?.let { walk(it) }
            val channelOk =
                channelPaths != null &&
                    channelPaths.fulfilled.isNotEmpty() &&
                    channelPaths.failed.isEmpty() &&
                    revertedOf(channelPaths).isEmpty()
            if (channelPaths != null)
                Trace.log {
                    "  channel paths without $requiredOps: " +
                        channelPaths.failed.map { (reason, p) ->
                            "$reason: " +
                                p.nodes.joinToString(" <- ") { n ->
                                    "${n::class.simpleName}@${n.location?.region?.startLine}"
                                }
                        }
                }

            val ok = dataOk || channelOk
            Finding(
                policyId,
                check,
                sink.location,
                if (ok) Verdict.SATISFIED else Verdict.VIOLATED,
                when {
                    dataOk -> "$requiredOps applied before handover on all paths of the asset"
                    channelOk ->
                        "$requiredOps applied to the channel '${channel?.code?.take(30)}' the data is written into"
                    reverted.isNotEmpty() -> "$requiredOps is undone by $reverting before handover"
                    channelPaths != null ->
                        "path of the asset to handover without $requiredOps, and the channel is not protected on all paths"
                    else -> "path of the asset to handover without $requiredOps"
                },
            )
        }
}

/** The argument of [sink] that its label names as the channel the data is written into. */
private fun channelArgument(sink: Call, sinkOps: Set<String>): Node? {
    val index =
        sink.overlays
            .filterIsInstance<GenericLLMOperation>()
            .firstOrNull { op -> sinkOps.any { it.equals(op.operationName, ignoreCase = true) } }
            ?.properties
            ?.properties
            ?.get("channel")
            ?.rawValue
            ?.toString()
            ?.toIntOrNull() ?: return null
    return sink.arguments.getOrNull(index)
}

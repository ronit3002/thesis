/*
 * This file is part of the uc-odrl project.
 */
package de.fraunhofer.aisec.ucodrl.checks

import de.fraunhofer.aisec.cpg.TranslationResult
import de.fraunhofer.aisec.cpg.graph.*
import de.fraunhofer.aisec.cpg.query.*
import de.fraunhofer.aisec.ucodrl.Finding
import de.fraunhofer.aisec.ucodrl.Verdict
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
            val dataArg =
                dataArgument(sink)
                    ?: return@map Finding(
                        policyId,
                        check,
                        sink.location,
                        Verdict.UNDECIDABLE,
                        "could not find the data argument of the handover call",
                    )

            val reverting = inverseOps - requiredOps
            val paths =
                dataArg.followDFGEdgesUntilHit(
                    direction = Backward(GraphToFollow.DFG),
                    sensitivities = FieldSensitive + ContextSensitive,
                    findAllPossiblePaths = true,
                ) {
                    it.hasOp(requiredOps) || it.hasOp(reverting)
                }
            Trace.log {
                "sink at line ${sink.location?.region?.startLine}: data argument '${dataArg.code?.take(20)}', paths that reach $requiredOps: ${paths.fulfilled.size}, paths that do not: ${paths.failed.size}"
            }

            // the nearest operation to the handover decides: a path whose nearest hit is an inverse
            // op is reverted
            val reverted =
                paths.fulfilled.filter { p ->
                    !p.nodes.last().hasOp(requiredOps) && p.nodes.last().hasOp(reverting)
                }
            val good = paths.fulfilled.size - reverted.size

            val ok = good > 0 && reverted.isEmpty() && paths.failed.isEmpty()
            Finding(
                policyId,
                check,
                sink.location,
                if (ok) Verdict.SATISFIED else Verdict.VIOLATED,
                when {
                    ok -> "$requiredOps applied before handover on all paths"
                    reverted.isNotEmpty() -> "$requiredOps is undone by $reverting before handover"
                    else -> "path to handover without $requiredOps"
                },
            )
        }
}

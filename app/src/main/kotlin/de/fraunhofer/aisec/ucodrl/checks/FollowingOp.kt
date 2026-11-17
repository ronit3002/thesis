/*
 * This file is part of the uc-odrl project.
 */
package de.fraunhofer.aisec.ucodrl.checks

import de.fraunhofer.aisec.cpg.TranslationResult
import de.fraunhofer.aisec.cpg.graph.*
import de.fraunhofer.aisec.ucodrl.Finding
import de.fraunhofer.aisec.ucodrl.Verdict
import de.fraunhofer.aisec.ucodrl.hasOp

fun followingOpCheck(
    result: TranslationResult,
    policyId: String,
    useOps: Set<String>,
    requiredOps: Set<String>,
    asset: String? = null,
): List<Finding> {
    val check = "following_op($requiredOps after $useOps)"
    val allUses = result.calls.filter { it.hasOp(useOps) }

    if (allUses.isEmpty())
        return listOf(
            Finding(
                policyId,
                check,
                null,
                Verdict.UNDECIDABLE,
                "no use operation found in the code, nothing was checked",
            )
        )

    val (uses, skipped) = bindToAsset(result, policyId, check, allUses, asset)
    Trace.log {
        "uses labelled $useOps at lines ${allUses.map { it.location?.region?.startLine }}; bound to the asset: ${uses.size}, skipped: ${skipped.size}"
    }
    return skipped +
        uses.map { use ->
            val r = eogReach(use, forward = true, blocks = { it.hasOp(requiredOps) })
            Trace.log {
                "use at line ${use.location?.region?.startLine}: blockReached=${r.blockReached} (a $requiredOps node is reached), unblockedEnd=${r.unblockedEnd} (the end is reached without it), complete=${r.complete}"
            }
            val reached = r.blockReached
            val missed = r.unblockedEnd

            when {
                !r.complete ->
                    Finding(
                        policyId,
                        check,
                        use.location,
                        Verdict.UNDECIDABLE,
                        "search for $requiredOps after the use was cut off (graph too large)",
                    )

                reached && !missed ->
                    Finding(
                        policyId,
                        check,
                        use.location,
                        Verdict.SATISFIED,
                        "$requiredOps follows the use on all paths",
                    )
                reached && missed ->
                    Finding(
                        policyId,
                        check,
                        use.location,
                        Verdict.VIOLATED,
                        "$requiredOps follows the use on some paths only",
                    )
                else ->
                    Finding(
                        policyId,
                        check,
                        use.location,
                        Verdict.VIOLATED,
                        "no $requiredOps after the use",
                    )
            }
        }
}

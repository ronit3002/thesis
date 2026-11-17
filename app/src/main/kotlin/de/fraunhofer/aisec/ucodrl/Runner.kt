/*
 * This file is part of the uc-odrl project.
 */
package de.fraunhofer.aisec.ucodrl

import de.fraunhofer.aisec.cpg.TranslationResult
import de.fraunhofer.aisec.ucodrl.checks.dominatingGuardCheck
import de.fraunhofer.aisec.ucodrl.checks.followingOpCheck
import de.fraunhofer.aisec.ucodrl.checks.precedingOpCheck
import de.fraunhofer.aisec.ucodrl.registry.v2.Pattern
import de.fraunhofer.aisec.ucodrl.registry.v2.RegistryV2

fun runPlan(
    result: TranslationResult,
    registry: RegistryV2,
    policyId: String,
    plan: List<PlannedCheck>,
): List<Finding> =
    plan.flatMap { p ->
        val chk = p.check
        if (chk == null)
            return@flatMap listOf(
                Finding(
                    policyId,
                    p.partId,
                    null,
                    p.presetVerdict ?: Verdict.UNSUPPORTED,
                    p.reason ?: "",
                )
            )

        val sinkOps = p.sinkGroups.flatMap { registry.sinkOps(it) }.toSet()
        val findings =
            when (chk.pattern) {
                Pattern.DOMINATING_GUARD ->
                    dominatingGuardCheck(
                        result,
                        policyId,
                        sinkOps,
                        setOf(chk.guard!!),
                        p.asset,
                        p.policyValue,
                    )
                Pattern.PRECEDING_OP ->
                    precedingOpCheck(
                        result,
                        policyId,
                        sinkOps,
                        chk.required!!.toSet(),
                        p.asset,
                        inverseOps =
                            chk.required.flatMap { registry.inverseOps[it] ?: emptyList() }.toSet(),
                    )
                Pattern.FOLLOWING_OP ->
                    followingOpCheck(result, policyId, sinkOps, chk.required!!.toSet(), p.asset)
                Pattern.NOT_APPLICABLE ->
                    listOf(
                        Finding(
                            policyId,
                            "not_applicable",
                            null,
                            Verdict.NOT_APPLICABLE,
                            chk.reason ?: "",
                        )
                    )
            }
        findings.map { it.copy(check = "${p.partId}: ${it.check}") }
    }

fun combine(findings: List<Finding>): Verdict =
    when {
        findings.isEmpty() ->
            Verdict.UNDECIDABLE // nothing checkable: never report this as satisfied
        findings.any { it.verdict == Verdict.VIOLATED } -> Verdict.VIOLATED
        findings.any { it.verdict == Verdict.UNDECIDABLE || it.verdict == Verdict.UNSUPPORTED } ->
            Verdict.UNDECIDABLE
        findings.any { it.verdict == Verdict.SATISFIED } -> Verdict.SATISFIED
        else -> Verdict.NOT_APPLICABLE
    }

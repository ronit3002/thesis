/*
 * This file is part of the uc-odrl project.
 */
package de.fraunhofer.aisec.ucodrl

import de.fraunhofer.aisec.ucodrl.checks.PolicyValue
import de.fraunhofer.aisec.ucodrl.registry.v2.Check
import de.fraunhofer.aisec.ucodrl.registry.v2.RegistryV2
import parser.Action
import parser.Constraint
import parser.Policy
import parser.Rule

data class PlannedCheck(
    val partId: String,
    val description: String,
    val check: Check? = null,
    val sinkGroups: Set<String> = emptySet(),
    val presetVerdict: Verdict? = null,
    val reason: String? = null,
    val asset: String? = null,
    val policyValue: PolicyValue? = null,
) {
    fun summary(): String =
        if (presetVerdict != null) "$partId -> $presetVerdict ($reason)"
        else "$partId -> ${check?.pattern} ${check?.guard ?: check?.required} on sinks $sinkGroups"
}

fun decompose(policy: Policy, registry: RegistryV2): List<PlannedCheck> {
    val out = mutableListOf<PlannedCheck>()
    policy.permissions.forEachIndexed { i, r ->
        out += decomposeRule(r, "permission[$i]", registry)
    }
    policy.obligations.forEachIndexed { i, r ->
        out += decomposeRule(r, "obligation[$i]", registry)
    }
    return out
}

private fun unsupported(partId: String, reason: String) =
    PlannedCheck(partId, "unsupported", presetVerdict = Verdict.UNSUPPORTED, reason = reason)

private fun decomposeRule(rule: Rule, id: String, reg: RegistryV2): List<PlannedCheck> {
    val out = mutableListOf<PlannedCheck>()
    val isObligation = rule.ruleType.equals("obligation", ignoreCase = true)
    val sinkGroups = mutableSetOf<String>()
    if (!isObligation) {
        rule.actions.forEachIndexed { i, a ->
            val name = a.value
            val canon = name?.let { reg.normalizeAction(it) }
            val spec = canon?.let { reg.actions[it] }
            when {
                spec == null ->
                    out += unsupported("$id.action[$i]", "action '$name' not in registry")
                spec.sinkGroup != null -> sinkGroups += spec.sinkGroup
                else -> out += unsupported("$id.action[$i]", "'$canon' cannot be a permitted usage")
            }
        }
    }
    if (sinkGroups.isEmpty()) sinkGroups += "use"

    fun addConstraints(cs: List<Constraint>, position: String, label: String) =
        cs.forEachIndexed { i, c ->
            out += fromConstraint(c, position, "$id.$label[$i]", sinkGroups, reg)
        }

    addConstraints(rule.constraints, "rule_constraint", "constraint")
    addConstraints(rule.target?.refinements.orEmpty(), "target_refinement", "target.refinement")
    addConstraints(
        rule.assignee?.refinements.orEmpty(),
        "assignee_refinement",
        "assignee.refinement",
    )
    if (!isObligation)
        rule.actions.forEachIndexed { i, a ->
            addConstraints(a.refinements, "action_refinement", "action[$i].refinement")
        }

    // 4. Duties.
    if (isObligation) out += dutyChecks(rule.actions, emptyList(), "$id.action", sinkGroups, reg)
    rule.duties.forEachIndexed { i, d ->
        out += dutyChecks(d.actions, d.constraints, "$id.duty[$i]", sinkGroups, reg)
    }

    val assigneePart = reg.ruleParts["assignee"]
    val assigneeValue = rule.assignee?.value
    if (assigneePart != null && rule.assignee != null && (assigneePart.enabled || out.isEmpty())) {
        assigneePart.checks.forEach { chk ->
            out +=
                PlannedCheck(
                    "$id.assignee",
                    "assignee restriction",
                    chk,
                    sinkGroups,
                    policyValue =
                        if (chk.compare && assigneeValue != null)
                            PolicyValue("odrl:eq", "string", listOf(assigneeValue), true)
                        else null,
                )
        }
    }

    return out.map { it.copy(asset = rule.target?.value) }
}

private fun fromConstraint(
    c: Constraint,
    position: String,
    partId: String,
    sinkGroups: Set<String>,
    reg: RegistryV2,
): List<PlannedCheck> {
    val raw = c.leftOperand ?: return listOf(unsupported(partId, "constraint without leftOperand"))
    val canon =
        reg.normalizeLeftOperand(raw)
            ?: return listOf(unsupported(partId, "left operand '$raw' not in registry"))
    val spec = reg.leftOperands.getValue(canon).at(position)

    return when (spec.kind) {
        "guard" ->
            spec.checks.flatMap { chk ->
                if (chk.requiredFromValue == "artifact_state")
                    artifactChecks(c, chk, partId, sinkGroups, reg)
                else
                    listOf(
                        PlannedCheck(
                            partId,
                            "$canon at $position",
                            chk,
                            sinkGroups,
                            policyValue = if (chk.compare) policyValueOf(c, canon, reg) else null,
                        )
                    )
            }
        "parameter",
        "timing" -> emptyList() // configure another part; no check of their own
        else -> listOf(unsupported(partId, "$canon at $position is '${spec.kind}'"))
    }
}

private fun policyValueOf(c: Constraint, canon: String, reg: RegistryV2): PolicyValue? {
    val op = c.operator?.let { reg.normalizeOperator(it) } ?: return null
    return PolicyValue(
        op,
        reg.leftOperands.getValue(canon).valueKind,
        c.rightOperand.mapNotNull { it.value },
        c.rightOperand.isNotEmpty() && c.rightOperandReference.isEmpty(),
    )
}

private fun artifactChecks(
    c: Constraint,
    template: Check,
    partId: String,
    sinkGroups: Set<String>,
    reg: RegistryV2,
): List<PlannedCheck> =
    c.rightOperand
        .mapNotNull { it.value }
        .map { raw ->
            val state =
                reg.normalizeArtifactState(raw)
                    ?: return@map unsupported(partId, "artifact state '$raw' not in registry")
            val op =
                reg.artifactStates.getValue(state).op
                    ?: return@map unsupported(
                        partId,
                        "artifact state $state has no single operation",
                    )
            PlannedCheck(
                partId,
                "artifact state $state",
                template.copy(requiredFromValue = null, required = listOf(op)),
                sinkGroups,
            )
        }

private fun dutyTiming(cs: List<Constraint>, reg: RegistryV2): String? {
    for (c in cs) {
        val canon = c.leftOperand?.let { reg.normalizeLeftOperand(it) } ?: continue
        val spec = reg.leftOperands.getValue(canon).at("duty_constraint")
        if (spec.kind != "timing") continue
        for (v in c.rightOperand) {
            val value = v.value ?: continue
            spec.timingValues[value]?.let {
                return it
            }
            spec.timingValues.entries
                .firstOrNull { it.key.substringAfterLast(':') == value.substringAfterLast(':') }
                ?.let {
                    return it.value
                }
        }
    }
    return null
}

private fun dutyChecks(
    actions: List<Action>,
    dutyConstraints: List<Constraint>,
    partId: String,
    sinkGroups: Set<String>,
    reg: RegistryV2,
): List<PlannedCheck> {
    val out = mutableListOf<PlannedCheck>()
    val timing = dutyTiming(dutyConstraints, reg)

    actions.forEachIndexed { i, a ->
        val id = if (actions.size == 1) partId else "$partId[$i]"
        val name = a.value
        val canon = name?.let { reg.normalizeAction(it) }
        if (canon == null) {
            out += unsupported(id, "duty action '$name' not in registry")
            return@forEachIndexed
        }
        val spec = reg.actions.getValue(canon)
        val duty = spec.duty
        if (duty == null) {
            out += unsupported(id, "'$canon' cannot be used as a duty")
            return@forEachIndexed
        }

        val chk = duty.forTiming(timing)
        if (chk == null) {
            out +=
                unsupported(
                    id,
                    "no check defined for duty $canon with timing ${timing ?: duty.defaultTiming}",
                )
        } else {
            out +=
                PlannedCheck(id, "duty $canon (${timing ?: duty.defaultTiming})", chk, sinkGroups)
        }
        a.refinements.forEachIndexed { j, r ->
            out +=
                fromConstraint(r, "duty_action_refinement", "$id.refinement[$j]", sinkGroups, reg)
        }
    }
    return out
}
